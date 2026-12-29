package com.example.data

import android.Manifest
import android.content.Context
import android.os.Build
import android.util.Base64
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.UUID

private const val NEARBY_TAG = "TidyPayNearby"

enum class NearbySessionMode {
    IDLE,
    PARENT_ADVERTISING,
    CHILD_DISCOVERING
}

data class DiscoveredParentEndpoint(
    val endpointId: String,
    val endpointName: String
)

data class PendingPeerAuth(
    val endpointId: String,
    val endpointName: String,
    val authDigits: String
)

data class NearbyUiState(
    val mode: NearbySessionMode = NearbySessionMode.IDLE,
    val targetChildId: String = "",
    val targetChildName: String = "",
    val discoveredParents: List<DiscoveredParentEndpoint> = emptyList(),
    val pendingAuth: PendingPeerAuth? = null,
    val connectedEndpointId: String? = null,
    val connectedEndpointName: String = "",
    val connectedPeerRecordId: String? = null,
    val isSyncing: Boolean = false,
    val syncedPhotosCount: Int = 0,
    val statusMessage: String = "Ready to link a family device offline.",
    val errorMessage: String? = null
)

sealed interface NearbySyncEnvelope {
    data class PairHandshake(
        val peerId: String,
        val deviceName: String,
        val pairingToken: String,
        val childId: String,
        val childName: String,
        val senderRole: DeviceRole
    ) : NearbySyncEnvelope

    data class SyncSnapshot(
        val pairingToken: String,
        val senderRole: DeviceRole,
        val senderName: String,
        val snapshotJson: String
    ) : NearbySyncEnvelope

    data class ProofPhoto(
        val pairingToken: String,
        val proofKey: String,
        val jpegBase64: String
    ) : NearbySyncEnvelope

    data class RemoteReset(
        val pairingToken: String,
        val issuedAtEpochMs: Long,
        val reason: String
    ) : NearbySyncEnvelope
}

/**
 * Pure, dependency-free protocol codec for TidyPay's local P2P Nearby Connections channel.
 */
object NearbySyncProtocol {

    const val SERVICE_ID = "com.aistudio.tidypay.p2p.v1"
    const val MAX_ENVELOPE_BYTES = 4 * 1024 * 1024 // 4 MB strict ceiling
    private const val TYPE_PAIR_HANDSHAKE = "PAIR_HANDSHAKE"
    private const val TYPE_SYNC_SNAPSHOT = "SYNC_SNAPSHOT"
    private const val TYPE_PROOF_PHOTO = "PROOF_PHOTO"
    private const val TYPE_REMOTE_RESET = "REMOTE_RESET"

    fun generatePairingToken(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun encode(envelope: NearbySyncEnvelope): ByteArray {
        val obj = JSONObject()
        when (envelope) {
            is NearbySyncEnvelope.PairHandshake -> {
                obj.put("type", TYPE_PAIR_HANDSHAKE)
                obj.put("peerId", envelope.peerId)
                obj.put("deviceName", envelope.deviceName)
                obj.put("pairingToken", envelope.pairingToken)
                obj.put("childId", envelope.childId)
                obj.put("childName", envelope.childName)
                obj.put("senderRole", envelope.senderRole.name)
            }
            is NearbySyncEnvelope.SyncSnapshot -> {
                obj.put("type", TYPE_SYNC_SNAPSHOT)
                obj.put("pairingToken", envelope.pairingToken)
                obj.put("senderRole", envelope.senderRole.name)
                obj.put("senderName", envelope.senderName)
                obj.put("snapshotJson", envelope.snapshotJson)
            }
            is NearbySyncEnvelope.ProofPhoto -> {
                obj.put("type", TYPE_PROOF_PHOTO)
                obj.put("pairingToken", envelope.pairingToken)
                obj.put("proofKey", envelope.proofKey)
                obj.put("jpegBase64", envelope.jpegBase64)
            }
            is NearbySyncEnvelope.RemoteReset -> {
                obj.put("type", TYPE_REMOTE_RESET)
                obj.put("pairingToken", envelope.pairingToken)
                obj.put("issuedAtEpochMs", envelope.issuedAtEpochMs)
                obj.put("reason", envelope.reason)
            }
        }
        return obj.toString().toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray): Result<NearbySyncEnvelope> = runCatching {
        require(bytes.isNotEmpty() && bytes.size <= MAX_ENVELOPE_BYTES) {
            "Peer sync payload is empty or exceeds size limit."
        }
        val obj = JSONObject(String(bytes, Charsets.UTF_8))
        when (val type = obj.optString("type")) {
            TYPE_PAIR_HANDSHAKE -> NearbySyncEnvelope.PairHandshake(
                peerId = obj.optString("peerId"),
                deviceName = obj.optString("deviceName"),
                pairingToken = obj.optString("pairingToken"),
                childId = obj.optString("childId"),
                childName = obj.optString("childName"),
                senderRole = DeviceRole.fromRaw(obj.optString("senderRole", DeviceRole.PARENT_HUB.name))
            )
            TYPE_SYNC_SNAPSHOT -> NearbySyncEnvelope.SyncSnapshot(
                pairingToken = obj.optString("pairingToken"),
                senderRole = DeviceRole.fromRaw(obj.optString("senderRole", DeviceRole.PARENT_HUB.name)),
                senderName = obj.optString("senderName"),
                snapshotJson = obj.optString("snapshotJson")
            )
            TYPE_PROOF_PHOTO -> NearbySyncEnvelope.ProofPhoto(
                pairingToken = obj.optString("pairingToken"),
                proofKey = obj.optString("proofKey"),
                jpegBase64 = obj.optString("jpegBase64")
            )
            TYPE_REMOTE_RESET -> NearbySyncEnvelope.RemoteReset(
                pairingToken = obj.optString("pairingToken"),
                issuedAtEpochMs = obj.optLong("issuedAtEpochMs", 0L),
                reason = obj.optString("reason", "Parent triggered a remote device reset.")
            )
            else -> throw IllegalArgumentException("Unknown sync envelope type: $type")
        }
    }
}

/**
 * Play-Policy-compliant Nearby Connections runtime permission helper.
 * Never requests ACCESS_FINE_LOCATION on Android 13+ (API 33+) where NEARBY_WIFI_DEVICES
 * + BLUETOOTH_* with neverForLocation replace location permissions.
 */
object NearbyPermissionHelper {
    fun requiredPermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> = when {
        sdkInt >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.NEARBY_WIFI_DEVICES
        )
        sdkInt >= Build.VERSION_CODES.S -> arrayOf(
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        else -> arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    }
}

/**
 * Peer-to-peer local sync manager using Android Nearby Connections (Strategy.P2P_STAR).
 * Enables parent and child devices to pair offline, exchange full ledgers & verification photos,
 * and execute token-authenticated remote device resets without signing the child into Google.
 */
class NearbySyncManager(
    context: Context,
    private val repository: TidyPayRepository,
    private val proofStore: LocalProofStore,
    private val scope: CoroutineScope,
    private val onRemoteResetExecuted: () -> Unit,
    private val onStatusToast: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val connectionsClient by lazy { Nearby.getConnectionsClient(appContext) }

    private val _state = MutableStateFlow(NearbyUiState())
    val state: StateFlow<NearbyUiState> = _state.asStateFlow()

    @Volatile
    private var activePairingToken: String = ""

    @Volatile
    private var activePeerRecordId: String = ""

    @Volatile
    private var localDeviceLabel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "TidyPay Device" }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            _state.update { current ->
                val deduped = current.discoveredParents.filterNot { it.endpointId == endpointId } +
                    DiscoveredParentEndpoint(endpointId, info.endpointName)
                current.copy(
                    discoveredParents = deduped,
                    statusMessage = "Found nearby Parent Hub. Tap to connect.",
                    errorMessage = null
                )
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _state.update { current ->
                current.copy(discoveredParents = current.discoveredParents.filterNot { it.endpointId == endpointId })
            }
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            scope.launch(Dispatchers.IO) {
                val bytes = readPayloadBytes(payload) ?: return@launch
                NearbySyncProtocol.decode(bytes).onSuccess { envelope ->
                    handleIncomingEnvelope(endpointId, envelope)
                }.onFailure { err ->
                    Log.w(NEARBY_TAG, "Rejected malformed peer payload", err)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            if (update.status == PayloadTransferUpdate.Status.FAILURE) {
                _state.update { it.copy(isSyncing = false, errorMessage = "Peer transfer interrupted.") }
            }
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            _state.update {
                it.copy(
                    pendingAuth = PendingPeerAuth(
                        endpointId = endpointId,
                        endpointName = info.endpointName,
                        authDigits = info.authenticationDigits
                    ),
                    statusMessage = "Confirm 4-digit pairing code on both devices.",
                    errorMessage = null
                )
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    val peerName = _state.value.pendingAuth?.endpointName
                        ?: _state.value.connectedEndpointName.ifBlank { "Family Device" }
                    _state.update {
                        it.copy(
                            pendingAuth = null,
                            connectedEndpointId = endpointId,
                            connectedEndpointName = peerName,
                            statusMessage = "Connected to $peerName. Starting two-way sync…",
                            errorMessage = null
                        )
                    }
                    onConnectedStartExchange(endpointId, peerName)
                }
                ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED -> {
                    _state.update {
                        it.copy(
                            pendingAuth = null,
                            statusMessage = "Pairing was declined on one of the devices."
                        )
                    }
                }
                else -> {
                    _state.update {
                        it.copy(
                            pendingAuth = null,
                            errorMessage = "Could not complete local connection (code ${result.status.statusCode})."
                        )
                    }
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            _state.update { current ->
                if (current.connectedEndpointId == endpointId) {
                    current.copy(
                        connectedEndpointId = null,
                        connectedEndpointName = "",
                        connectedPeerRecordId = null,
                        isSyncing = false,
                        statusMessage = "Device disconnected."
                    )
                } else {
                    current
                }
            }
        }
    }

    fun startParentAdvertising(
        familyName: String,
        targetChild: ChildProfile?,
        existingPeer: PairedDevice? = null
    ) {
        stopAll()
        val advertiseName = "${familyName.ifBlank { "TidyPay" }} Hub"
        localDeviceLabel = advertiseName
        activePairingToken = existingPeer?.pairingToken?.ifBlank { null }
            ?: NearbySyncProtocol.generatePairingToken()
        activePeerRecordId = existingPeer?.peerId?.ifBlank { null }
            ?: "peer_${UUID.randomUUID().toString().replace("-", "").take(10)}"

        _state.value = NearbyUiState(
            mode = NearbySessionMode.PARENT_ADVERTISING,
            targetChildId = targetChild?.id ?: existingPeer?.linkedChildId.orEmpty(),
            targetChildName = targetChild?.name ?: existingPeer?.linkedChildName.orEmpty(),
            statusMessage = "Listening for nearby child devices…",
            errorMessage = null
        )

        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()

        connectionsClient.startAdvertising(
            advertiseName,
            NearbySyncProtocol.SERVICE_ID,
            connectionLifecycleCallback,
            options
        ).addOnFailureListener { err ->
            _state.update {
                it.copy(
                    mode = NearbySessionMode.IDLE,
                    errorMessage = err.localizedMessage ?: "Nearby pairing requires Bluetooth & Wi-Fi enabled."
                )
            }
        }
    }

    fun startChildDiscovery(childDeviceLabel: String = localDeviceLabel) {
        stopAll()
        localDeviceLabel = childDeviceLabel.ifBlank { "Child Device" }
        _state.value = NearbyUiState(
            mode = NearbySessionMode.CHILD_DISCOVERING,
            statusMessage = "Scanning for nearby Parent Hub…",
            errorMessage = null
        )

        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()

        connectionsClient.startDiscovery(
            NearbySyncProtocol.SERVICE_ID,
            endpointDiscoveryCallback,
            options
        ).addOnFailureListener { err ->
            _state.update {
                it.copy(
                    mode = NearbySessionMode.IDLE,
                    errorMessage = err.localizedMessage ?: "Nearby discovery requires Bluetooth & Wi-Fi enabled."
                )
            }
        }
    }

    fun requestConnectionToParent(endpointId: String) {
        _state.update {
            it.copy(
                statusMessage = "Requesting secure local link…",
                errorMessage = null
            )
        }
        connectionsClient.requestConnection(
            localDeviceLabel,
            endpointId,
            connectionLifecycleCallback
        ).addOnFailureListener { err ->
            _state.update {
                it.copy(errorMessage = err.localizedMessage ?: "Failed to connect to Parent Hub.")
            }
        }
    }

    fun acceptPendingConnection() {
        val pending = _state.value.pendingAuth ?: return
        connectionsClient.acceptConnection(pending.endpointId, payloadCallback)
            .addOnFailureListener { err ->
                _state.update {
                    it.copy(
                        pendingAuth = null,
                        errorMessage = err.localizedMessage ?: "Could not accept connection."
                    )
                }
            }
    }

    fun rejectPendingConnection() {
        val pending = _state.value.pendingAuth ?: return
        connectionsClient.rejectConnection(pending.endpointId)
        _state.update {
            it.copy(
                pendingAuth = null,
                statusMessage = "Connection rejected."
            )
        }
    }

    fun syncNow() {
        val endpointId = _state.value.connectedEndpointId ?: return
        val current = _state.value
        val isParent = current.mode == NearbySessionMode.PARENT_ADVERTISING
        scope.launch(Dispatchers.IO) {
            if (isParent) {
                // Trigger deterministic 2-phase sync: ask child for its latest updates first,
                // then Parent Hub merges and pushes the reconciled child-scoped vault back.
                _state.update {
                    it.copy(
                        isSyncing = true,
                        statusMessage = "Requesting latest updates from ${current.connectedEndpointName.ifBlank { "child device" }}…"
                    )
                }
                sendEnvelope(
                    endpointId,
                    NearbySyncEnvelope.PairHandshake(
                        peerId = activePeerRecordId,
                        deviceName = localDeviceLabel,
                        pairingToken = activePairingToken,
                        childId = current.targetChildId,
                        childName = current.targetChildName,
                        senderRole = DeviceRole.PARENT_HUB
                    )
                )
            } else {
                sendSnapshotAndPhotos(endpointId, isParent = false)
            }
        }
    }

    fun sendImmediateRemoteReset(peer: PairedDevice) {
        val endpointId = _state.value.connectedEndpointId
        if (endpointId == null) {
            // If offline, arm remote reset for next sync automatically
            scope.launch(Dispatchers.IO) {
                repository.setPairedDeviceRemoteResetArmed(peer.peerId, true)
                onStatusToast("Device is offline — Remote Reset armed for ${peer.deviceName}'s next sync.")
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            val envelope = NearbySyncEnvelope.RemoteReset(
                pairingToken = peer.pairingToken,
                issuedAtEpochMs = System.currentTimeMillis(),
                reason = "Parent triggered a remote device reset from Admin HQ."
            )
            sendEnvelope(endpointId, envelope)
            repository.markPairedDeviceResetExecuted(peer.peerId)
            _state.update {
                it.copy(statusMessage = "Remote Reset dispatched to ${peer.deviceName}.")
            }
            onStatusToast("Remote Reset sent to ${peer.deviceName}.")
        }
    }

    fun stopAll() {
        runCatching { connectionsClient.stopAdvertising() }
        runCatching { connectionsClient.stopDiscovery() }
        runCatching { connectionsClient.stopAllEndpoints() }
        _state.value = NearbyUiState()
    }

    private fun onConnectedStartExchange(endpointId: String, peerName: String) {
        val current = _state.value
        scope.launch(Dispatchers.IO) {
            if (current.mode == NearbySessionMode.PARENT_ADVERTISING) {
                // Check if this device matches a previously paired device with armed remote reset
                val snapshot = repository.createVaultSnapshot().getOrNull()
                val existingByChild = snapshot?.pairedDevices?.firstOrNull {
                    (current.targetChildId.isNotBlank() && it.linkedChildId == current.targetChildId) ||
                        it.deviceName.equals(peerName, ignoreCase = true)
                }

                val peerId = existingByChild?.peerId ?: activePeerRecordId
                val token = existingByChild?.pairingToken?.ifBlank { activePairingToken } ?: activePairingToken
                activePeerRecordId = peerId
                activePairingToken = token

                val linkedChildId = current.targetChildId.ifBlank { existingByChild?.linkedChildId.orEmpty() }
                val linkedChildName = current.targetChildName.ifBlank { existingByChild?.linkedChildName.orEmpty() }

                val record = PairedDevice(
                    peerId = peerId,
                    deviceName = peerName,
                    linkedChildId = linkedChildId,
                    linkedChildName = linkedChildName,
                    pairingToken = token,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                    remoteResetArmed = existingByChild?.remoteResetArmed ?: false,
                    lastRemoteResetEpochMs = existingByChild?.lastRemoteResetEpochMs ?: 0L
                )
                repository.upsertPairedDevice(record)
                _state.update {
                    it.copy(
                        connectedPeerRecordId = peerId,
                        targetChildId = linkedChildId,
                        targetChildName = linkedChildName
                    )
                }

                // If remote reset was armed in Admin HQ, execute it immediately upon connection!
                if (existingByChild?.remoteResetArmed == true) {
                    sendEnvelope(
                        endpointId,
                        NearbySyncEnvelope.RemoteReset(
                            pairingToken = token,
                            issuedAtEpochMs = System.currentTimeMillis(),
                            reason = "Armed Remote Reset triggered by Admin HQ."
                        )
                    )
                    repository.markPairedDeviceResetExecuted(peerId)
                    _state.update {
                        it.copy(statusMessage = "Armed Remote Reset sent to $peerName.")
                    }
                    onStatusToast("Armed Remote Reset executed on $peerName.")
                    return@launch
                }

                // Phase 1: Send handshake and wait for Child's local snapshot before pushing Parent's reconciled snapshot.
                // This prevents simultaneous two-way sends from overwriting un-merged child activity.
                _state.update {
                    it.copy(
                        isSyncing = true,
                        statusMessage = "Paired with $peerName. Waiting for child device updates…"
                    )
                }
                sendEnvelope(
                    endpointId,
                    NearbySyncEnvelope.PairHandshake(
                        peerId = peerId,
                        deviceName = localDeviceLabel,
                        pairingToken = token,
                        childId = linkedChildId,
                        childName = linkedChildName,
                        senderRole = DeviceRole.PARENT_HUB
                    )
                )
            } else {
                // Child device waits for PairHandshake from Parent Hub before sending its local snapshot,
                // guaranteeing deterministic Phase 1 -> Phase 2 ordering.
                _state.update {
                    it.copy(
                        isSyncing = true,
                        statusMessage = "Connected to $peerName. Starting two-way sync…"
                    )
                }
            }
        }
    }

    private suspend fun sendSnapshotAndPhotos(endpointId: String, isParent: Boolean) {
        _state.update { it.copy(isSyncing = true, statusMessage = "Syncing ledger & verification photos…") }
        val linkedChildId = _state.value.targetChildId
        val snapResult = if (isParent) {
            repository.createChildScopedVaultSnapshot(linkedChildId)
        } else {
            repository.createVaultSnapshot()
        }
        snapResult.onSuccess { snapshot ->
            val json = VaultSnapshotSerializer.toJson(snapshot)
            sendEnvelope(
                endpointId,
                NearbySyncEnvelope.SyncSnapshot(
                    pairingToken = activePairingToken,
                    senderRole = if (isParent) DeviceRole.PARENT_HUB else DeviceRole.LINKED_CHILD,
                    senderName = localDeviceLabel,
                    snapshotJson = json
                )
            )

            // Transfer relevant proof photos (on Parent Hub, scope strictly to linked child's records)
            val allowedChoreIds = snapshot.chores.map { it.id }.toSet()
            val allowedSpotIds = snapshot.spotChecks.map { it.id }.toSet()
            val allowedWishIds = snapshot.wishItems.map { it.id }.toSet()
            val allowedChildIds = snapshot.children.map { it.id }.toSet()

            var sentPhotos = 0
            val proofs = proofStore.listProofKeysAndFiles()
            for ((key, file) in proofs) {
                if (isParent && linkedChildId.isNotBlank()) {
                    val belongsToScope = allowedChildIds.any { key.contains(it) } ||
                        allowedChoreIds.any { key.contains(it) } ||
                        allowedSpotIds.any { key.contains(it) } ||
                        allowedWishIds.any { key.contains(it) }
                    if (!belongsToScope) continue
                }
                if (file.length() in 1L..(400L * 1024L)) {
                    val b64 = runCatching {
                        Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    }.getOrNull() ?: continue
                    sendEnvelope(
                        endpointId,
                        NearbySyncEnvelope.ProofPhoto(
                            pairingToken = activePairingToken,
                            proofKey = key,
                            jpegBase64 = b64
                        )
                    )
                    sentPhotos++
                }
            }

            if (isParent && activePeerRecordId.isNotBlank()) {
                repository.markPairedDeviceSynced(activePeerRecordId)
            }
            _state.update {
                it.copy(
                    isSyncing = !isParent, // Child stays syncing until Parent's authoritative reply arrives
                    syncedPhotosCount = sentPhotos,
                    statusMessage = if (isParent) {
                        "Two-way sync complete ($sentPhotos proof photo${if (sentPhotos == 1) "" else "s"} transferred)."
                    } else {
                        "Sent local progress to Parent Hub. Receiving updated vault…"
                    }
                )
            }
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isSyncing = false,
                    errorMessage = err.localizedMessage ?: "Failed to prepare vault sync."
                )
            }
        }
    }

    private suspend fun handleIncomingEnvelope(endpointId: String, envelope: NearbySyncEnvelope) {
        val currentMode = _state.value.mode
        val localSnapshot = repository.createVaultSnapshot().getOrNull()
        val persistedRole = localSnapshot?.settings?.deviceRoleEnum ?: DeviceRole.PARENT_HUB
        val knownPairedTokens = localSnapshot?.pairedDevices
            ?.map { it.pairingToken }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()
        val persistedParentToken = localSnapshot?.settings?.pairedParentToken.orEmpty()

        when (envelope) {
            is NearbySyncEnvelope.PairHandshake -> {
                if (currentMode != NearbySessionMode.CHILD_DISCOVERING || envelope.senderRole != DeviceRole.PARENT_HUB || envelope.pairingToken.isBlank()) {
                    Log.w(NEARBY_TAG, "Rejected unauthorized PAIR_HANDSHAKE in mode=$currentMode from role=${envelope.senderRole}")
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            errorMessage = "Rejected unexpected pairing handshake from peer."
                        )
                    }
                    return
                }
                activePairingToken = envelope.pairingToken
                if (envelope.childId.isNotBlank()) {
                    proofStore.setDeviceOwnerChildId(envelope.childId)
                }
                _state.update {
                    it.copy(
                        targetChildId = envelope.childId,
                        targetChildName = envelope.childName,
                        statusMessage = "Paired with ${envelope.deviceName}. Sending local progress…"
                    )
                }
                // Phase 1 reply: Child immediately sends its local snapshot (empty if first-time pair)
                // so Parent Hub can merge & reconcile BEFORE sending back the authoritative child-scoped vault.
                sendSnapshotAndPhotos(endpointId, isParent = false)
            }

            is NearbySyncEnvelope.SyncSnapshot -> {
                val validation = validateIncomingSyncEnvelope(
                    localMode = currentMode,
                    persistedDeviceRole = persistedRole,
                    activePairingToken = activePairingToken,
                    knownPairedTokens = knownPairedTokens,
                    persistedParentToken = persistedParentToken,
                    envelope = envelope
                )
                if (!validation.accepted) {
                    Log.w(NEARBY_TAG, "Rejected incoming SYNC_SNAPSHOT: ${validation.rejectReason}")
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            errorMessage = validation.rejectReason ?: "Rejected unauthorized sync snapshot."
                        )
                    }
                    return
                }

                val parsed = VaultSnapshotSerializer.fromJson(envelope.snapshotJson)
                parsed.onSuccess { incomingSnap ->
                    if (!validation.applyAsChildDevice) {
                        // Parent Hub received Child's snapshot:
                        // Merge first if child device is already onboarded, then immediately push the
                        // reconciled, child-scoped authoritative snapshot back to the child device!
                        if (incomingSnap.settings.onboarded) {
                            repository.mergePeerSyncSnapshot(
                                incoming = incomingSnap,
                                asChildDevice = false,
                                parentDeviceName = envelope.senderName,
                                pairingToken = envelope.pairingToken
                            ).onFailure { err ->
                                _state.update {
                                    it.copy(
                                        isSyncing = false,
                                        errorMessage = err.localizedMessage ?: "Failed to merge child updates."
                                    )
                                }
                                return
                            }
                        }
                        if (activePeerRecordId.isNotBlank()) {
                            repository.markPairedDeviceSynced(activePeerRecordId)
                        }
                        sendSnapshotAndPhotos(endpointId, isParent = true)
                        onStatusToast("Synced & reconciled ledger with ${envelope.senderName}.")
                    } else {
                        // Child device received Parent Hub's freshly reconciled, child-scoped snapshot
                        repository.mergePeerSyncSnapshot(
                            incoming = incomingSnap,
                            asChildDevice = true,
                            parentDeviceName = envelope.senderName,
                            pairingToken = envelope.pairingToken
                        ).onSuccess {
                            if (_state.value.targetChildId.isNotBlank()) {
                                proofStore.setDeviceOwnerChildId(_state.value.targetChildId)
                            }
                            _state.update {
                                it.copy(
                                    isSyncing = false,
                                    statusMessage = "Synced with ${envelope.senderName}! Ready offline."
                                )
                            }
                            onStatusToast("Device linked & synced with ${envelope.senderName}!")
                        }.onFailure { err ->
                            _state.update {
                                it.copy(
                                    isSyncing = false,
                                    errorMessage = err.localizedMessage ?: "Failed to apply Parent Hub sync."
                                )
                            }
                        }
                    }
                }
            }

            is NearbySyncEnvelope.ProofPhoto -> {
                val allowedTokens = buildSet {
                    if (activePairingToken.isNotBlank()) add(activePairingToken)
                    if (persistedParentToken.isNotBlank()) add(persistedParentToken)
                    addAll(knownPairedTokens)
                }
                if (envelope.pairingToken.isBlank() || envelope.pairingToken !in allowedTokens) {
                    Log.w(NEARBY_TAG, "Ignored PROOF_PHOTO with invalid pairing token.")
                    return
                }
                val bytes = runCatching {
                    Base64.decode(envelope.jpegBase64, Base64.DEFAULT)
                }.getOrNull() ?: return
                proofStore.saveRawJpegBytes(envelope.proofKey, bytes)
                _state.update {
                    it.copy(syncedPhotosCount = it.syncedPhotosCount + 1)
                }
            }

            is NearbySyncEnvelope.RemoteReset -> {
                // Strictly verify pairing token before wiping local device state
                val authorized = repository.verifyRemoteResetToken(envelope.pairingToken)
                if (!authorized) {
                    Log.w(NEARBY_TAG, "Ignored unauthorized REMOTE_RESET command.")
                    return
                }
                repository.resetAllFamilyData()
                proofStore.clearAllProofs()
                proofStore.setDeviceOwnerChildId("")
                onRemoteResetExecuted()
                _state.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = "Device reset remotely by Admin HQ."
                    )
                }
                onStatusToast("This device was reset remotely by Admin HQ.")
                runCatching { connectionsClient.disconnectFromEndpoint(endpointId) }
            }
        }
    }

    private fun sendEnvelope(endpointId: String, envelope: NearbySyncEnvelope) {
        val bytes = NearbySyncProtocol.encode(envelope)
        val payload = Payload.fromStream(ByteArrayInputStream(bytes))
        connectionsClient.sendPayload(endpointId, payload)
    }

    private fun readPayloadBytes(payload: Payload): ByteArray? {
        return when (payload.type) {
            Payload.Type.BYTES -> payload.asBytes()
            Payload.Type.STREAM -> {
                val input = payload.asStream()?.asInputStream() ?: return null
                input.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > NearbySyncProtocol.MAX_ENVELOPE_BYTES) return null
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
            }
            else -> null
        }
    }
}

internal data class NearbySyncValidation(
    val accepted: Boolean,
    val applyAsChildDevice: Boolean,
    val rejectReason: String? = null
)

internal fun validateIncomingSyncEnvelope(
    localMode: NearbySessionMode,
    persistedDeviceRole: DeviceRole,
    activePairingToken: String,
    knownPairedTokens: Set<String>,
    persistedParentToken: String = "",
    envelope: NearbySyncEnvelope.SyncSnapshot
): NearbySyncValidation {
    val localRole = when (localMode) {
        NearbySessionMode.PARENT_ADVERTISING -> DeviceRole.PARENT_HUB
        NearbySessionMode.CHILD_DISCOVERING -> DeviceRole.LINKED_CHILD
        NearbySessionMode.IDLE -> persistedDeviceRole
    }
    val applyAsChild = localRole == DeviceRole.LINKED_CHILD

    if (localRole == DeviceRole.PARENT_HUB && envelope.senderRole != DeviceRole.LINKED_CHILD) {
        return NearbySyncValidation(
            accepted = false,
            applyAsChildDevice = false,
            rejectReason = "Parent Hub rejected a snapshot claiming Parent Hub privileges."
        )
    }
    if (localRole == DeviceRole.LINKED_CHILD && envelope.senderRole != DeviceRole.PARENT_HUB) {
        return NearbySyncValidation(
            accepted = false,
            applyAsChildDevice = true,
            rejectReason = "Child device only accepts sync snapshots from its Parent Hub."
        )
    }

    val token = envelope.pairingToken.trim()
    if (token.isBlank()) {
        return NearbySyncValidation(
            accepted = false,
            applyAsChildDevice = applyAsChild,
            rejectReason = "Rejected sync snapshot with missing pairing token."
        )
    }

    val allowedTokens = if (localRole == DeviceRole.PARENT_HUB) {
        buildSet {
            if (activePairingToken.isNotBlank()) add(activePairingToken)
            addAll(knownPairedTokens.filter { it.isNotBlank() })
        }
    } else {
        buildSet {
            if (activePairingToken.isNotBlank()) add(activePairingToken)
            if (persistedParentToken.isNotBlank()) add(persistedParentToken)
        }
    }

    if (allowedTokens.isEmpty() || token !in allowedTokens) {
        return NearbySyncValidation(
            accepted = false,
            applyAsChildDevice = applyAsChild,
            rejectReason = "Rejected sync snapshot with unrecognized pairing token."
        )
    }

    return NearbySyncValidation(
        accepted = true,
        applyAsChildDevice = applyAsChild
    )
}

