package com.example.data.cloud

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.R
import com.example.data.AppealStatus
import com.example.data.AuditStatus
import com.example.data.BehaviorNotice
import com.example.data.BehaviorPreset
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.IssueLogItem
import com.example.data.LocalProofStore
import com.example.data.PerkProposal
import com.example.data.RewardItem
import com.example.data.RolloverCalculator
import com.example.data.SpotCheckItem
import com.example.data.SpotCheckStatus
import com.example.data.SyncEntityType
import com.example.data.SyncTombstone
import com.example.data.TidyPayDatabase
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.WalletTransaction
import com.example.data.WishListItem
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.widget.TidyPayWidgetDeepLink
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.security.SecureRandom
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Cloud Firestore household sync engine backed by Room as the fast local cache.
 * Uses the provisioned named database ID (R.string.firestore_database_id) and
 * enables persistent offline caching so reads/writes work seamlessly offline.
 * Never calls signInAnonymously() — relies on Google Sign-In via Credential Manager.
 */
class CloudHouseholdSyncEngine(
    private val appContext: Context,
    private val database: TidyPayDatabase,
    private val db: FirebaseFirestore = buildConfiguredFirestore(appContext)
) {
    private val dao = database.dao()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val proofStore = LocalProofStore(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secureRandom = SecureRandom()

    private val _sessionState = MutableStateFlow(CloudSessionState())
    val sessionState: StateFlow<CloudSessionState> = _sessionState.asStateFlow()

    private val listeners = mutableListOf<ListenerRegistration>()
    private val remoteChildIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteStandardIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteChoreIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteRewardIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteSpotCheckIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteIssueIds = ConcurrentHashMap.newKeySet<String>()
    private val remotePresetIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteNoticeIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteWishItemIds = ConcurrentHashMap.newKeySet<String>()
    private val remotePerkProposalIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteDocUpdatedAt = ConcurrentHashMap<String, Long>()
    private val remoteChoreSnapshotState = ConcurrentHashMap<String, Pair<String, String>>()
    private val remoteStandardCompletedById = ConcurrentHashMap<String, Boolean>()
    private val notifiedRemoteCompletionKeys = ConcurrentHashMap.newKeySet<String>()
    private data class RemoteStandardChildSnapshot(
        val auditStatus: String,
        val flaggedNote: String,
        val requiresPhotoProof: Boolean,
        val verifiedByParent: Boolean
    )
    private data class RemoteChoreChildSnapshot(
        val auditStatus: String,
        val rejectedReason: String,
        val requiresPhotoProof: Boolean,
        val status: String
    )
    private val remoteStandardChildState = ConcurrentHashMap<String, RemoteStandardChildSnapshot>()
    private val remoteChoreChildState = ConcurrentHashMap<String, RemoteChoreChildSnapshot>()
    private val remoteTxStatusById = ConcurrentHashMap<String, String>()
    private val notifiedRemoteChildActionKeys = ConcurrentHashMap.newKeySet<String>()
    private val remoteAuditPhotoIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteMemberRolesByUid = ConcurrentHashMap<String, Pair<String, String>>()
    private val remoteSettledChildTxIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteTransactionsById = ConcurrentHashMap<String, FsTransaction>()
    private val inFlightSettlementTxIds = ConcurrentHashMap.newKeySet<String>()
    private val loadedCollections = ConcurrentHashMap.newKeySet<String>()
    private val serverLoadedCollections = ConcurrentHashMap.newKeySet<String>()
    private val remoteChildHasActiveScreenSession = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    var onRemoteCompletionDetected: ((RemoteCompletionEvent) -> Unit)? = null
    @Volatile
    var onRemoteChildActionDetected: ((RemoteChildActionEvent) -> Unit)? = null
    @Volatile
    var onAuditPhotoSynced: ((String) -> Unit)? = null
    @Volatile
    private var lastPushErrorMessage: String? = null
    @Volatile
    private var latestRemoteLinkedChild: ChildProfile? = null
    @Volatile
    private var membersSnapshotLoaded: Boolean = false
    @Volatile
    private var settlementsSnapshotLoaded: Boolean = false
    @Volatile
    private var transactionsSnapshotLoaded: Boolean = false
    @Volatile
    private var householdDocLoaded: Boolean = false
    @Volatile
    private var remoteHouseholdUpdatedAtEpochMs: Long = 0L
    @Volatile
    private var parentPrivateLoaded: Boolean = false
    @Volatile
    private var remoteParentPrivateSignature: String = ""
    private var activeHouseholdId: String = ""
    private var activeRole: String = ""
    private var activeLinkedChildId: String = ""
    private val remoteApplyDepth = AtomicInteger(0)
    private val pushMutex = Mutex()
    @Volatile
    private var tearingDownHousehold: Boolean = false

    init {
        _sessionState.value = buildSignedOutSessionState()
    }

    private fun buildSignedOutSessionState(): CloudSessionState {
        val hasPrev = prefs.getString(KEY_EVER_LINKED_HOUSEHOLD_ID, "").orEmpty().isNotBlank() ||
            prefs.getString(KEY_HOUSEHOLD_ID, "").orEmpty().isNotBlank() ||
            prefs.getString(KEY_PENDING_DELETE_HOUSEHOLD_ID, "").orEmpty().isNotBlank()
        val wasOwner = hasPrev && prefs.getBoolean(KEY_OWNER_FLAG, false)
        return CloudSessionState(
            syncStatus = CloudSyncStatus.LOCAL_ONLY,
            hasPreviousCloudLink = hasPrev,
            wasHouseholdOwnerBeforeSignOut = wasOwner
        )
    }

    fun isApplyingRemoteSnapshot(): Boolean = remoteApplyDepth.get() > 0

    private suspend fun <T> withRemoteApply(block: suspend () -> T): T {
        remoteApplyDepth.incrementAndGet()
        return try {
            block()
        } finally {
            remoteApplyDepth.decrementAndGet()
        }
    }

    private val _initialCoreSyncReady = MutableStateFlow(false)

    private fun refreshInitialCoreSyncReady() {
        if (householdDocLoaded && "children" in loadedCollections && "standards" in loadedCollections) {
            _initialCoreSyncReady.value = true
        }
    }

    /**
     * Suspends briefly during cold startup until initial core Firestore collections
     * (household, children, standards) have settled into Room, or [timeoutMs] elapses.
     * Returns immediately when running in local-only/unlinked mode.
     */
    suspend fun awaitInitialCoreSync(timeoutMs: Long = 1_200L): Boolean {
        val state = _sessionState.value
        if (!state.isSignedIn || state.householdId.isBlank()) return true
        if (_initialCoreSyncReady.value) return true
        return withTimeoutOrNull(timeoutMs) {
            _initialCoreSyncReady.first { it }
        } ?: false
    }

    fun isPersistedChildRole(): Boolean =
        activeRole == "child" || prefs.getString(KEY_ROLE, "") == "child"

    fun hasCachedHousehold(): Boolean =
        activeHouseholdId.isNotBlank() || !prefs.getString(KEY_HOUSEHOLD_ID, "").isNullOrBlank()

    companion object {
        private const val TAG = "CloudHouseholdSync"
        internal const val PREFS_NAME = "tidypay_cloud_sync"
        private const val KEY_HOUSEHOLD_ID = "household_id"
        internal const val KEY_EVER_LINKED_HOUSEHOLD_ID = "ever_linked_household_id"
        internal const val KEY_ROLE = "role"
        private const val KEY_LINKED_CHILD_ID = "linked_child_id"
        private const val KEY_OWNER_FLAG = "is_household_owner"
        internal const val KEY_PENDING_DELETE_HOUSEHOLD_ID = "pending_delete_household_id"
        internal const val KEY_PENDING_MIGRATION_HOUSEHOLD_ID = "pending_migration_household_id"
        internal const val KEY_PENDING_MIGRATION_UID = "pending_migration_uid"
        internal const val KEY_CLOUD_SYNCED_TOMBSTONES = "cloud_synced_tombstones"
        internal const val KEY_LAST_SYNCED_EPOCH_MS = "last_cloud_sync_epoch_ms"
        internal const val KEY_LOCAL_UNSETTLED_CHILD_TX_IDS = "local_unsettled_child_tx_ids"
        private const val INVITE_TTL_MS = InviteTokenPolicy.INVITE_TTL_MS // 15 minutes
        internal const val BATCH_CHUNK_SIZE = 350
        internal const val COMMIT_TIMEOUT_MS = 18_000L
        internal val MIGRATION_SUBCOLLECTIONS = listOf(
            "children",
            "standards",
            "chores",
            "rewards",
            "transactions",
            "spotChecks",
            "issues",
            "behaviorPresets",
            "notices",
            "wishItems",
            "perkProposals"
        )

        fun createIfConfigured(
            context: Context,
            database: TidyPayDatabase
        ): CloudHouseholdSyncEngine? {
            return try {
                if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
                    null
                } else {
                    CloudHouseholdSyncEngine(
                        appContext = context.applicationContext,
                        database = database,
                        db = buildConfiguredFirestore(context.applicationContext)
                    )
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Cloud sync unavailable in this runtime: ${e.message}")
                null
            }
        }

        fun buildConfiguredFirestore(context: Context): FirebaseFirestore {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(databaseId)
            try {
                firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
            } catch (e: Exception) {
                Log.w(TAG, "Firestore settings already initialized: ${e.message}")
            }
            return firestore
        }
    }

    private fun currentUid(): String? = try {
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    private fun requireUid(): String =
        currentUid() ?: throw IllegalStateException("Please sign in with Google before using Cloud Sync.")

    fun onAuthStateChanged() {
        val user = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        }
        if (user == null) {
            stopListeners()
            _sessionState.value = buildSignedOutSessionState()
            return
        }
        _sessionState.update {
            it.copy(
                isSignedIn = true,
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty().ifBlank { user.email?.substringBefore("@").orEmpty() },
                syncStatus = if (it.householdId.isNotBlank()) it.syncStatus else CloudSyncStatus.SYNCING,
                statusMessage = null
            )
        }
        scope.launch {
            resolveAndAttachHousehold(user.uid)
        }
    }

    suspend fun resolveAndAttachHousehold(uid: String) {
        val userPath = "users/$uid"
        val cachedRole = prefs.getString(KEY_ROLE, "parent").orEmpty()
        try {
            val linkSnap = try {
                db.collection("users").document(uid).get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                db.collection("users").document(uid).get().await()
            }
            val link = linkSnap.toObject(FsUserLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val hid = link?.householdId?.takeIf { it.isNotBlank() }
                ?: prefs.getString(KEY_HOUSEHOLD_ID, "").orEmpty()
            val pendingDeleteHid = prefs.getString(KEY_PENDING_DELETE_HOUSEHOLD_ID, "").orEmpty()
            if (hid.isNotBlank() && pendingDeleteHid == hid) {
                stopListeners()
                _sessionState.update {
                    it.copy(
                        householdId = hid,
                        role = cachedRole.ifBlank { "parent" },
                        isHouseholdOwner = prefs.getBoolean(KEY_OWNER_FLAG, false),
                        syncStatus = CloudSyncStatus.ERROR,
                        statusMessage = "Cloud Sync household reset was interrupted. Open Household Settings and retry Reset to finish."
                    )
                }
                return
            }
            if (hid.isBlank()) {
                if (activeHouseholdId.isNotBlank()) return
                _sessionState.update {
                    it.copy(
                        householdId = "",
                        isHouseholdOwner = false,
                        syncStatus = CloudSyncStatus.LOCAL_ONLY,
                        statusMessage = null
                    )
                }
                return
            }
            val memberRef = db.collection("households").document(hid).collection("members").document(uid)
            val memberSnap = try {
                memberRef.get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (serverErr: Exception) {
                if (isPermissionDeniedError(serverErr)) {
                    handleRemoteRevocation(uid = uid, wasChild = (cachedRole == "child"))
                    return
                }
                memberRef.get().await()
            }
            if (!memberSnap.exists()) {
                handleRemoteRevocation(uid = uid, wasChild = (cachedRole == "child"))
                return
            }
            val hhSnap = try {
                db.collection("households").document(hid).get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (serverErr: Exception) {
                if (isPermissionDeniedError(serverErr)) {
                    handleRemoteRevocation(uid = uid, wasChild = (cachedRole == "child"))
                    return
                }
                null
            }
            if (hhSnap != null && !hhSnap.exists()) {
                handleRemoteRevocation(uid = uid, wasChild = (cachedRole == "child"))
                return
            }
            val role = memberSnap.getString("role") ?: "parent"
            val linkedChildId = memberSnap.getString("linkedChildId").orEmpty()
            val isOwner = hhSnap?.getString("ownerUid")?.let { it == uid }
                ?: prefs.getBoolean(KEY_OWNER_FLAG, false)
            saveCachedHousehold(hid, role, linkedChildId, isOwner)
            if (role == "child" && linkedChildId.isNotBlank()) {
                proofStore.setDeviceOwnerChildId(linkedChildId)
            }
            _sessionState.update {
                it.copy(
                    householdId = hid,
                    role = role,
                    linkedChildId = linkedChildId,
                    isHouseholdOwner = isOwner,
                    syncStatus = CloudSyncStatus.SYNCING,
                    statusMessage = null
                )
            }
            startListeners(hid, role, linkedChildId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, userPath)
            val cachedHid = prefs.getString(KEY_HOUSEHOLD_ID, "").orEmpty()
            val cachedChild = prefs.getString(KEY_LINKED_CHILD_ID, "").orEmpty()
            val cachedOwner = prefs.getBoolean(KEY_OWNER_FLAG, false)
            if (isPermissionDeniedError(e) && cachedHid.isNotBlank()) {
                handleRemoteRevocation(uid = uid, wasChild = (cachedRole == "child"))
                return
            }
            if (cachedHid.isNotBlank()) {
                if (prefs.getString(KEY_PENDING_DELETE_HOUSEHOLD_ID, "") == cachedHid) {
                    stopListeners()
                    _sessionState.update {
                        it.copy(
                            householdId = cachedHid,
                            role = cachedRole.ifBlank { "parent" },
                            linkedChildId = cachedChild,
                            isHouseholdOwner = cachedOwner,
                            syncStatus = CloudSyncStatus.ERROR,
                            statusMessage = "Cloud Sync household reset was interrupted. Open Household Settings and retry Reset to finish."
                        )
                    }
                    return
                }
                val resolvedCachedRole = cachedRole.ifBlank { "parent" }
                if (resolvedCachedRole == "child" && cachedChild.isNotBlank()) {
                    proofStore.setDeviceOwnerChildId(cachedChild)
                }
                _sessionState.update {
                    it.copy(
                        householdId = cachedHid,
                        role = resolvedCachedRole,
                        linkedChildId = cachedChild,
                        isHouseholdOwner = cachedOwner,
                        syncStatus = CloudSyncStatus.OFFLINE_QUEUED,
                        statusMessage = "Offline — using cached household data."
                    )
                }
                startListeners(cachedHid, resolvedCachedRole, cachedChild)
            } else {
                _sessionState.update {
                    it.copy(
                        syncStatus = CloudSyncStatus.ERROR,
                        statusMessage = mapFriendlyCloudSyncError(e, "Could not connect to Cloud Sync.")
                    )
                }
            }
        }
    }

    /**
     * One-time migration uploading the current on-device Room VaultSnapshot into a
     * new Cloud Firestore household owned by the signed-in parent.
     */
    suspend fun createHouseholdAndMigrateLocal(snapshot: VaultSnapshot): Result<String> {
        val uid = try {
            requireUid()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val displayName = Firebase.auth.currentUser?.displayName.orEmpty().ifBlank { "Parent" }
        _sessionState.update {
            it.copy(
                isBusy = true,
                syncStatus = CloudSyncStatus.SYNCING,
                migrationProgress = "Creating Cloud Sync household…",
                statusMessage = null
            )
        }

        var attemptedHid = prefs.getString(KEY_PENDING_MIGRATION_HOUSEHOLD_ID, "").orEmpty()
        return try {
            val householdId = executePendingSafeMigration(
                prefs = prefs,
                uid = uid,
                snapshot = snapshot,
                commitTimeoutMs = COMMIT_TIMEOUT_MS,
                chunkSize = BATCH_CHUNK_SIZE,
                onProgress = { msg ->
                    _sessionState.update { it.copy(migrationProgress = msg) }
                },
                checkRootExists = { hid ->
                    attemptedHid = hid
                    db.collection("households").document(hid)
                        .collection("members").document(uid)
                        .get(Source.SERVER)
                        .await()
                        .exists()
                },
                createRootHouseholdAndMember = { hid ->
                    attemptedHid = hid
                    val hhRef = db.collection("households").document(hid)
                    val createBatch = db.batch()
                    createBatch.set(hhRef, snapshot.settings.toHouseholdMap(ownerUid = uid, includeCreatedAt = true))
                    createBatch.set(
                        hhRef.collection("members").document(uid),
                        mapOf(
                            "uid" to uid,
                            "role" to "parent",
                            "linkedChildId" to "",
                            "displayName" to displayName.take(80),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    createBatch.commit().await()
                },
                mergeExistingHouseholdSettings = { hid ->
                    attemptedHid = hid
                    db.collection("households").document(hid)
                        .set(
                            snapshot.settings.toHouseholdMap(ownerUid = uid, includeCreatedAt = false) - "ownerUid",
                            SetOptions.merge()
                        )
                        .await()
                },
                writeParentPrivateIfNeeded = { hid ->
                    db.collection("households").document(hid)
                        .collection("parentPrivate").document("security")
                        .set(snapshot.settings.toParentPrivateMap(), SetOptions.merge())
                        .await()
                },
                fetchExistingDocIds = { hid, collection ->
                    db.collection("households").document(hid)
                        .collection(collection)
                        .get(Source.SERVER)
                        .await()
                        .documents
                        .map { it.id }
                        .toSet()
                },
                commitChunk = { hid, chunk ->
                    val hhRef = db.collection("households").document(hid)
                    val batch = db.batch()
                    chunk.forEach { write ->
                        val ref = hhRef.collection(write.collection).document(write.docId)
                        if (write.merge) {
                            batch.set(ref, write.payload, SetOptions.merge())
                        } else {
                            batch.set(ref, write.payload)
                        }
                    }
                    batch.commit().await()
                },
                writeUserPointer = { hid ->
                    db.collection("users").document(uid).set(
                        mapOf(
                            "householdId" to hid,
                            "role" to "parent",
                            "linkedChildId" to "",
                            "displayName" to displayName.take(80),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            )
            saveCachedHousehold(householdId, "parent", "", isOwner = true)
            _sessionState.update {
                it.copy(
                    householdId = householdId,
                    householdName = snapshot.settings.familyName,
                    role = "parent",
                    linkedChildId = "",
                    isHouseholdOwner = true,
                    isBusy = false,
                    migrationProgress = null,
                    syncStatus = CloudSyncStatus.SYNCED,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                    statusMessage = "Household migrated to Cloud Sync!"
                )
            }
            startListeners(householdId, "parent", "")
            seedRemoteTrackingFromSnapshot(snapshot)
            setLastCloudSyncEpochMs(System.currentTimeMillis())
            Result.success(householdId)
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.WRITE, "households/$attemptedHid")
            val msg = "Cloud Sync migration timed out. Your local data is untouched—check your connection and tap Retry to resume."
            _sessionState.update {
                it.copy(
                    isBusy = false,
                    migrationProgress = null,
                    syncStatus = CloudSyncStatus.ERROR,
                    statusMessage = msg
                )
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "households/$attemptedHid")
            val msg = mapFriendlyCloudSyncError(e, "Cloud Sync setup was interrupted. Tap Retry to resume safely.")
            _sessionState.update {
                it.copy(
                    isBusy = false,
                    migrationProgress = null,
                    syncStatus = CloudSyncStatus.ERROR,
                    statusMessage = msg
                )
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Issues a single-use, 15-minute high-entropy invite token (~140.6 bits via [InviteTokenPolicy])
     * embedded in both QR payloads and share links.
     *
     * Note on remaining backend hardening (when Cloud Functions + App Check are provisioned):
     * - Client-side high-entropy tokens prevent blind enumeration of `/invites/{code}`, while final
     *   production defense-in-depth requires a rate-limited `redeemHouseholdInvite` Cloud Function
     *   and Play Integrity App Check enforcement before disabling direct client `allow get` on `/invites`.
     */
    suspend fun createInviteCode(
        role: String,
        linkedChildId: String,
        linkedChildName: String,
        householdName: String
    ): Result<CloudInvite> {
        val uid = try { requireUid() } catch (e: Exception) { return Result.failure(e) }
        val hid = activeHouseholdId.ifBlank { return Result.failure(IllegalStateException("Connect Cloud Sync first.")) }
        val safeRole = if (role == "child") "child" else "parent"
        val safeChildId = if (safeRole == "child") linkedChildId.trim() else ""
        if (safeRole == "child" && safeChildId.isBlank()) {
            return Result.failure(IllegalArgumentException("Select a child profile to link."))
        }
        val code = InviteTokenPolicy.generateToken(secureRandom)
        val nowMs = System.currentTimeMillis()
        val expiresAtMs = nowMs + INVITE_TTL_MS
        require(InviteTokenPolicy.validateCreationExpiryBounds(nowMs, expiresAtMs)) {
            "Invite expiry must stay within the 15-minute limit."
        }
        val expiresAt = Timestamp(Date(expiresAtMs))
        val path = "invites/$code"
        return try {
            db.collection("invites").document(code).set(
                mapOf(
                    "householdId" to hid,
                    "householdName" to householdName.ifBlank { "TidyPay Family" }.take(60),
                    "role" to safeRole,
                    "linkedChildId" to safeChildId,
                    "createdByUid" to uid,
                    "redeemed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "expiresAt" to expiresAt
                )
            ).await()
            val invite = CloudInvite(
                code = code,
                householdId = hid,
                householdName = householdName,
                role = safeRole,
                linkedChildId = safeChildId,
                linkedChildName = linkedChildName,
                expiresAtEpochMs = expiresAtMs,
                redeemed = false
            )
            _sessionState.update { it.copy(activeInvite = invite, statusMessage = null) }
            Result.success(invite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(
                IllegalStateException(
                    mapFriendlyCloudSyncError(e, "Could not create a Cloud Sync invite."),
                    e
                )
            )
        }
    }

    suspend fun revokeHouseholdMember(targetUid: String): Result<Unit> {
        val state = _sessionState.value
        val hid = state.householdId
        if (!state.isSignedIn || hid.isBlank()) {
            return Result.failure(IllegalStateException("Not linked to a Cloud Sync household."))
        }
        if (!state.isHouseholdOwner) {
            return Result.failure(IllegalStateException("Only the household owner can remove devices."))
        }
        if (targetUid.isBlank() || targetUid == state.uid) {
            return Result.failure(IllegalStateException("You cannot remove your own owner device here."))
        }
        return try {
            db.collection("households").document(hid).collection("members").document(targetUid).delete().await()
            _sessionState.update { it.copy(statusMessage = "Device removed from household.") }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "households/$hid/members/$targetUid")
            Result.failure(
                IllegalStateException(
                    mapFriendlyCloudSyncError(e, "Could not remove that device."),
                    e
                )
            )
        }
    }

    suspend fun revokeInviteCode(code: String): Result<Unit> {
        val normalized = InviteTokenPolicy.normalizeInviteInput(code)
        if (!InviteTokenPolicy.isAcceptableRedeemToken(normalized)) return Result.success(Unit)
        return try {
            db.collection("invites").document(normalized).delete().await()
            _sessionState.update { it.copy(activeInvite = null) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "invites/$normalized")
            Result.failure(
                IllegalStateException(
                    mapFriendlyCloudSyncError(e, "Could not revoke the invite."),
                    e
                )
            )
        }
    }

    /**
     * Redeems a single-use invite token (high-entropy QR/share token, or legacy pre-existing 6-digit
     * invite still within its 15-minute window) against server truth (`Source.SERVER`) and checks
     * replay + expiry bounds before atomically creating membership and marking the invite redeemed.
     */
    suspend fun redeemInviteCodeAndJoin(rawCode: String): Result<CloudInvite> {
        val uid = try { requireUid() } catch (e: Exception) { return Result.failure(e) }
        val code = InviteTokenPolicy.normalizeInviteInput(rawCode)
        if (!InviteTokenPolicy.isAcceptableRedeemToken(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid invite link or token from your parent's Admin HQ."))
        }
        val path = "invites/$code"
        _sessionState.update { it.copy(isBusy = true, syncStatus = CloudSyncStatus.SYNCING, statusMessage = null) }
        return try {
            val inviteSnap = db.collection("invites").document(code).get(Source.SERVER).await()
            val nowMs = System.currentTimeMillis()
            val snapshotData = InviteDocumentSnapshotData(
                exists = inviteSnap.exists(),
                token = code,
                householdId = inviteSnap.getString("householdId").orEmpty(),
                householdName = inviteSnap.getString("householdName").orEmpty(),
                role = inviteSnap.getString("role") ?: "parent",
                linkedChildId = inviteSnap.getString("linkedChildId").orEmpty(),
                redeemed = inviteSnap.getBoolean("redeemed") == true,
                redeemedByUid = inviteSnap.getString("redeemedByUid").orEmpty(),
                createdAtEpochMs = inviteSnap.getTimestamp("createdAt")?.toDate()?.time,
                expiresAtEpochMs = inviteSnap.getTimestamp("expiresAt")?.toDate()?.time,
                redeemedAtEpochMs = inviteSnap.getTimestamp("redeemedAt")?.toDate()?.time
            )
            when (val validation = validateInviteDocumentForRedemption(snapshotData, nowMs)) {
                is InviteValidationOutcome.Invalid -> throw IllegalStateException(validation.reason)
                is InviteValidationOutcome.Valid -> Unit
            }
            val expiresAt = inviteSnap.getTimestamp("expiresAt")!!
            val hid = snapshotData.householdId
            val hhName = snapshotData.householdName
            val role = snapshotData.role
            val linkedChildId = snapshotData.linkedChildId
            val displayName = Firebase.auth.currentUser?.displayName.orEmpty().ifBlank {
                if (role == "child") "Child Device" else "Co-Parent"
            }

            val batch = db.batch()
            batch.set(
                db.collection("households").document(hid).collection("members").document(uid),
                mapOf(
                    "uid" to uid,
                    "role" to role,
                    "linkedChildId" to linkedChildId,
                    "displayName" to displayName.take(80),
                    "inviteCode" to code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("invites").document(code),
                mapOf(
                    "redeemed" to true,
                    "redeemedByUid" to uid,
                    "redeemedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid),
                mapOf(
                    "householdId" to hid,
                    "role" to role,
                    "linkedChildId" to linkedChildId,
                    "displayName" to displayName.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            stopListeners()
            clearPendingDeleteHouseholdId()
            clearPendingMigrationState()
            proofStore.clearAllProofs()
            prefs.edit()
                .remove(KEY_CLOUD_SYNCED_TOMBSTONES)
                .remove(KEY_LOCAL_UNSETTLED_CHILD_TX_IDS)
                .putLong(KEY_LAST_SYNCED_EPOCH_MS, 0L)
                .commit()
            saveCachedHousehold(hid, role, linkedChildId, isOwner = false)
            if (role == "child" && linkedChildId.isNotBlank()) {
                proofStore.setDeviceOwnerChildId(linkedChildId)
            } else {
                proofStore.setDeviceOwnerChildId("")
            }
            withRemoteApply {
                database.withTransaction {
                    val priorSettings = dao.getSettings()?.toDomain()
                    dao.resetAllTables()
                    dao.upsertSettings(
                        buildPostInviteJoinSettings(
                            priorSettings = priorSettings,
                            role = role,
                            householdName = hhName,
                            nowMs = nowMs
                        ).toEntity()
                    )
                }
            }
            val resolvedChildName = if (role == "child" && linkedChildId.isNotBlank()) {
                runCatching {
                    db.collection("households").document(hid)
                        .collection("children").document(linkedChildId)
                        .get().await()
                        .getString("name").orEmpty().trim()
                }.getOrDefault("")
            } else {
                ""
            }
            val joinedInvite = CloudInvite(
                code = code,
                householdId = hid,
                householdName = hhName,
                role = role,
                linkedChildId = linkedChildId,
                linkedChildName = resolvedChildName,
                expiresAtEpochMs = expiresAt.toDate().time,
                redeemed = true
            )
            _sessionState.update {
                it.copy(
                    householdId = hid,
                    householdName = hhName,
                    role = role,
                    linkedChildId = linkedChildId,
                    isHouseholdOwner = false,
                    hasPreviousCloudLink = true,
                    wasHouseholdOwnerBeforeSignOut = false,
                    isBusy = false,
                    syncStatus = CloudSyncStatus.SYNCING,
                    statusMessage = formatCloudJoinMessage(joinedInvite)
                )
            }
            startListeners(hid, role, linkedChildId)
            Result.success(joinedInvite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            val msg = mapFriendlyCloudSyncError(e, "Could not join household with Cloud Sync.")
            _sessionState.update {
                it.copy(
                    isBusy = false,
                    syncStatus = CloudSyncStatus.ERROR,
                    statusMessage = msg
                )
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    fun startListeners(householdId: String, role: String, linkedChildId: String) {
        if (currentUid() == null || householdId.isBlank()) return
        if (
            shouldReuseActiveListeners(
                activeHouseholdId = activeHouseholdId,
                activeRole = activeRole,
                activeLinkedChildId = activeLinkedChildId,
                hasActiveListeners = listeners.isNotEmpty(),
                nextHouseholdId = householdId,
                nextRole = role,
                nextLinkedChildId = linkedChildId
            )
        ) return
        stopListeners()
        activeHouseholdId = householdId
        activeRole = role
        activeLinkedChildId = linkedChildId

        val uid = currentUid() ?: return
        val hhRef = db.collection("households").document(householdId)
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

        listeners += hhRef.addSnapshotListener { snap, err ->
            if (tearingDownHousehold) return@addSnapshotListener
            if (err != null) { handleListenerError(err, hhRef.path); return@addSnapshotListener }
            if (snap == null || !snap.exists()) {
                if (snap != null && !snap.metadata.isFromCache) {
                    scope.launch { verifyAndHandlePossibleRevocation(householdId, role) }
                }
                return@addSnapshotListener
            }
            val isPending = snap.metadata.hasPendingWrites()
            val isOffline = snap.metadata.isFromCache
            val ownerUid = snap.getString("ownerUid").orEmpty()
            val isOwner = ownerUid.isNotBlank() && ownerUid == currentUid()
            scope.launch {
                val hasLocalNewerSettings = applyHouseholdDocToRoom(snap, est)
                _sessionState.update { it.copy(isHouseholdOwner = isOwner) }
                updateSyncMetadata(isPending, isOffline, snap.getString("familyName").orEmpty())
                if (hasLocalNewerSettings && role == "parent" && !isPending) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("members").document(uid).addSnapshotListener { snap, err ->
            if (tearingDownHousehold) return@addSnapshotListener
            if (err != null) { handleListenerError(err, "${hhRef.path}/members/$uid"); return@addSnapshotListener }
            if (snap != null && !snap.exists() && !snap.metadata.isFromCache) {
                scope.launch { verifyAndHandlePossibleRevocation(householdId, role) }
            }
        }

        val isParentRole = role == "parent"

        listeners += hhRef.collection("members").addSnapshotListener { snap, err ->
            if (tearingDownHousehold) return@addSnapshotListener
            if (err != null) { handleListenerError(err, "${hhRef.path}/members"); return@addSnapshotListener }
            val docs = snap?.documents.orEmpty()
            remoteMemberRolesByUid.clear()
            val memberInfos = docs.map { doc ->
                val memberRole = doc.getString("role").orEmpty().ifBlank { "parent" }
                val memberChildId = doc.getString("linkedChildId").orEmpty()
                val memberDisplayName = doc.getString("displayName").orEmpty()
                if (doc.id.isNotBlank()) {
                    remoteMemberRolesByUid[doc.id] = memberRole to memberChildId
                }
                CloudMemberInfo(
                    uid = doc.id,
                    role = memberRole,
                    linkedChildId = memberChildId,
                    displayName = memberDisplayName
                )
            }
            membersSnapshotLoaded = true
            _sessionState.update { it.copy(memberCount = docs.size, members = memberInfos) }
            if (isParentRole) {
                scope.launch { settlePendingChildTransactionsIfReady(householdId, uid) }
            }
        }

        listeners += hhRef.collection("childTxSettlements").addSnapshotListener { snap, err ->
            if (tearingDownHousehold) return@addSnapshotListener
            if (err != null) { handleListenerError(err, "${hhRef.path}/childTxSettlements"); return@addSnapshotListener }
            val settledIds = snap?.documents?.map { it.id }?.toSet().orEmpty()
            remoteSettledChildTxIds.clear()
            remoteSettledChildTxIds.addAll(settledIds)
            settlementsSnapshotLoaded = true
            val prunedAny = pruneSettledLocalChildTxIds(settledIds)
            if (isParentRole) {
                scope.launch { settlePendingChildTransactionsIfReady(householdId, uid) }
            } else if (prunedAny && linkedChildId.isNotBlank()) {
                scope.launch { reapplyLatestRemoteChildWithOverlay(linkedChildId) }
            }
        }

        if (role == "parent") {
            listeners += hhRef.collection("parentPrivate").document("security").addSnapshotListener { snap, err ->
                if (err != null) { handleListenerError(err, "${hhRef.path}/parentPrivate/security"); return@addSnapshotListener }
                if (snap == null) return@addSnapshotListener
                if (!snap.exists()) {
                    remoteParentPrivateSignature = ""
                    parentPrivateLoaded = true
                    return@addSnapshotListener
                }
                val pinHash = snap.getString("pinHash").orEmpty()
                val pinSalt = snap.getString("pinSalt").orEmpty()
                val recHash = snap.getString("recoveryCodeHash").orEmpty()
                val recSalt = snap.getString("recoveryCodeSalt").orEmpty()
                remoteParentPrivateSignature = "$pinHash|$pinSalt|$recHash|$recSalt"
                parentPrivateLoaded = true
                scope.launch {
                    if (isPersistedChildRole()) return@launch
                    val cur = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = false, parentPin = "")
                    if (!shouldSeedParentPrivateFromCloud(cur)) return@launch
                    if (pinHash.isNotBlank() && pinSalt.isNotBlank()) {
                        val nextRecHash = recHash.ifBlank { cur.recoveryCodeHash }
                        val nextRecSalt = recSalt.ifBlank { cur.recoveryCodeSalt }
                        withRemoteApply {
                            dao.upsertSettings(
                                cur.copy(
                                    parentPin = "",
                                    pinHash = pinHash,
                                    pinSalt = pinSalt,
                                    recoveryCodeHash = nextRecHash,
                                    recoveryCodeSalt = nextRecSalt
                                ).toEntity()
                            )
                        }
                    }
                }
            }
        }

        listeners += hhRef.collection("children").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/children"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val isPendingWrite = snap.metadata.hasPendingWrites()
            val previousKnownIds = remoteChildIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { doc -> doc.toChildProfile(est) }
            val nextIds = list.map { it.id }.toSet()
            if (!isPendingWrite) {
                previousKnownIds.filter { it !in nextIds }.forEach {
                    remoteDocUpdatedAt.remove("children/$it")
                    remoteChildHasActiveScreenSession.remove(it)
                }
            }
            remoteChildIds.clear()
            remoteChildIds.addAll(nextIds)
            list.forEach { child ->
                if (!isPendingWrite) {
                    remoteDocUpdatedAt["children/${child.id}"] = child.updatedAtEpochMs
                }
                if (child.hasScreenTimeSession) {
                    remoteChildHasActiveScreenSession.add(child.id)
                } else {
                    remoteChildHasActiveScreenSession.remove(child.id)
                }
            }
            if (!isParentRole && linkedChildId.isNotBlank()) {
                latestRemoteLinkedChild = list.firstOrNull { it.id == linkedChildId }
            }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllChildren().map { it.toDomain() }
                        val localById = localItems.associateBy { it.id }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.CHILD)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "children",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = isParentRole,
                            // Parent balances/jars are authoritative; child device preserves locally
                            // newer screen-time timer fields + unsettled local spend via overlay below.
                            canLocalUpdateItem = { isParentRole }
                        )
                        val finalChildren = if (!isParentRole && linkedChildId.isNotBlank()) {
                            val localTxs = dao.getEntireLedger().map { it.toDomain() }
                            val settings = dao.getSettings()?.toDomain() ?: FamilySettings()
                            val rewardsById = dao.getAllRewards().associate { it.id to it.toDomain() }
                            val localUnsettled = loadLocalUnsettledChildTxIds()
                            val settled = remoteSettledChildTxIds.toSet()
                            val nowMs = System.currentTimeMillis()
                            merged.map { remoteChild ->
                                if (remoteChild.id == linkedChildId) {
                                    overlayUnsettledChildTransactionsOnChildProfile(
                                        remoteChild = remoteChild,
                                        localChild = localById[remoteChild.id],
                                        localTransactions = localTxs,
                                        localUnsettledChildTxIds = localUnsettled,
                                        remoteSettledChildTxIds = settled,
                                        settings = settings,
                                        rewardsById = rewardsById,
                                        nowMs = nowMs,
                                        preserveLocalActiveScreenSession = (remoteChild.id !in remoteChildHasActiveScreenSession)
                                    )
                                } else {
                                    remoteChild
                                }
                            }
                        } else {
                            merged
                        }
                        if (finalChildren.associateBy { it.id } != localById) {
                            dao.deleteAllChildren()
                            if (finalChildren.isNotEmpty()) {
                                dao.upsertChildren(finalChildren.map { it.toEntity() })
                            }
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = pendingTombstones.isNotEmpty() || finalChildren.any { c ->
                                val remoteTs = remoteDocUpdatedAt["children/${c.id}"]
                                c.id !in nextIds || (remoteTs != null && c.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("children", snap)
                updateSyncMetadata(snap.metadata.hasPendingWrites(), snap.metadata.isFromCache, null)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("standards").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/standards"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val isPendingWrite = snap.metadata.hasPendingWrites()
            val wasStandardsLoaded = "standards" in loadedCollections
            val previousCompletedById = remoteStandardCompletedById.toMap()
            val previousKnownIds = remoteStandardIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val todayIso = RolloverCalculator.formatIsoDateKey()
            val rawList = snap.documents.map { it.toDailyStandard(est) }
            val hadStaleRemoteDay = rawList.any { it.hasStaleProgressForDate(todayIso) }
            val list = rawList.map { it.normalizedForActiveDate(todayIso) }
            val nextIds = list.map { it.id }.toSet()
            val previousChildStdStates = remoteStandardChildState.toMap()
            var newlySignedOffCount = 0
            var lastSignedOffTitle = ""
            if (!isPendingWrite) {
                previousKnownIds.filter { it !in nextIds }.forEach {
                    remoteDocUpdatedAt.remove("standards/$it")
                    remoteStandardCompletedById.remove(it)
                    remoteStandardChildState.remove(it)
                }
            }
            remoteStandardIds.clear()
            remoteStandardIds.addAll(nextIds)
            list.forEach { std ->
                // Only record server-confirmed timestamps so rejected optimistic writes cannot poison LWW checks
                if (!isPendingWrite) {
                    remoteDocUpdatedAt["standards/${std.id}"] = std.updatedAtEpochMs
                }
                val wasDone = previousCompletedById[std.id] == true
                remoteStandardCompletedById[std.id] = std.completedToday
                val prevChildSnap = previousChildStdStates[std.id]
                val curChildSnap = RemoteStandardChildSnapshot(
                    auditStatus = std.auditStatus,
                    flaggedNote = std.flaggedNote,
                    requiresPhotoProof = std.requiresPhotoProof,
                    verifiedByParent = std.verifiedByParent
                )
                remoteStandardChildState[std.id] = curChildSnap
                if (!std.completedToday) {
                    notifiedRemoteCompletionKeys.remove("std:${std.id}")
                } else if (wasStandardsLoaded &&
                    isParentRole &&
                    !snap.metadata.hasPendingWrites() &&
                    !wasDone &&
                    !std.verifiedByParent &&
                    !std.isAuditFailed &&
                    notifiedRemoteCompletionKeys.add("std:${std.id}")
                ) {
                    onRemoteCompletionDetected?.invoke(
                        RemoteCompletionEvent(
                            itemId = std.id,
                            childId = std.childId,
                            title = std.title,
                            isStandard = true,
                            detailLabel = std.period
                        )
                    )
                }
                // Child-side OS push triggers for parent actions on this child's standards
                if (wasStandardsLoaded &&
                    !isParentRole &&
                    linkedChildId.isNotBlank() &&
                    std.childId == linkedChildId &&
                    !snap.metadata.hasPendingWrites() &&
                    prevChildSnap != null
                ) {
                    if (!std.isAuditFailed) {
                        notifiedRemoteChildActionKeys.remove("std_audit:${std.id}")
                    } else if (prevChildSnap.auditStatus != AuditStatus.FAILED.name &&
                        notifiedRemoteChildActionKeys.add("std_audit:${std.id}")
                    ) {
                        onRemoteChildActionDetected?.invoke(
                            RemoteChildActionEvent(
                                itemId = std.id,
                                childId = std.childId,
                                itemType = "standard",
                                title = std.title,
                                alertKind = TidyPayWidgetDeepLink.ALERT_AUDIT_FAILED,
                                note = std.flaggedNote.ifBlank { std.auditNote }
                            )
                        )
                    }
                    if (std.flaggedNote.isBlank()) {
                        notifiedRemoteChildActionKeys.remove("std_flag:${std.id}")
                    } else if (!std.isAuditFailed &&
                        std.flaggedNote != prevChildSnap.flaggedNote &&
                        notifiedRemoteChildActionKeys.add("std_flag:${std.id}:${std.flaggedNote.hashCode()}")
                    ) {
                        onRemoteChildActionDetected?.invoke(
                            RemoteChildActionEvent(
                                itemId = std.id,
                                childId = std.childId,
                                itemType = "standard",
                                title = std.title,
                                alertKind = TidyPayWidgetDeepLink.ALERT_SENT_BACK,
                                note = std.flaggedNote
                            )
                        )
                    }
                    if (!std.requiresPhotoProof) {
                        notifiedRemoteChildActionKeys.remove("std_proof:${std.id}")
                    } else if (!prevChildSnap.requiresPhotoProof &&
                        notifiedRemoteChildActionKeys.add("std_proof:${std.id}")
                    ) {
                        onRemoteChildActionDetected?.invoke(
                            RemoteChildActionEvent(
                                itemId = std.id,
                                childId = std.childId,
                                itemType = "standard",
                                title = std.title,
                                alertKind = TidyPayWidgetDeepLink.ALERT_PROOF_REQUESTED
                            )
                        )
                    }
                    if (std.verifiedByParent && !prevChildSnap.verifiedByParent && !std.isAuditFailed) {
                        newlySignedOffCount++
                        lastSignedOffTitle = std.title
                    }
                }
            }
            if (newlySignedOffCount > 0 && !isParentRole && linkedChildId.isNotBlank()) {
                onRemoteChildActionDetected?.invoke(
                    RemoteChildActionEvent(
                        itemId = "",
                        childId = linkedChildId,
                        itemType = "standard",
                        title = lastSignedOffTitle,
                        alertKind = TidyPayWidgetDeepLink.ALERT_SIGN_OFF,
                        note = newlySignedOffCount.toString()
                    )
                )
            }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllStandards().map { it.toDomain() }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.STANDARD)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "standards",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = isParentRole,
                            canLocalUpdateItem = { isParentRole || it.childId == linkedChildId },
                            onLocalOverwritten = { local, remote, localTs, remoteTs, lastSyncedTs ->
                                if (local.taskState != remote.taskState ||
                                    local.verifiedByParent != remote.verifiedByParent ||
                                    local.auditStatus != remote.auditStatus
                                ) {
                                    Log.w(
                                        "TidyPayStandards",
                                        "Remote snapshot overwrote local standard id=${local.id} title=\"${local.title}\" " +
                                            "local=(state=${local.taskState},verified=${local.verifiedByParent},audit=${local.auditStatus},ts=$localTs) " +
                                            "remote=(state=${remote.taskState},verified=${remote.verifiedByParent},audit=${remote.auditStatus},ts=$remoteTs) " +
                                            "lastSyncedTs=$lastSyncedTs role=$activeRole"
                                    )
                                }
                            }
                        )
                        val normalizedMerged = merged.map { it.normalizedForActiveDate(todayIso) }
                        val stampedMerged = if (hadStaleRemoteDay && isParentRole) {
                            val nowResetMs = System.currentTimeMillis()
                            normalizedMerged.map { s ->
                                val raw = rawList.firstOrNull { it.id == s.id }
                                if (raw != null && raw.hasStaleProgressForDate(todayIso)) {
                                    s.copy(
                                        progressDateKey = todayIso,
                                        updatedAtEpochMs = maxOf(s.updatedAtEpochMs + 1L, nowResetMs)
                                    )
                                } else {
                                    s
                                }
                            }
                        } else {
                            normalizedMerged
                        }
                        if (stampedMerged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllStandards()
                            if (stampedMerged.isNotEmpty()) dao.upsertStandards(stampedMerged.map { it.toEntity() })
                        }
                        hasUnsentLocalChanges = if (isParentRole) {
                            hadStaleRemoteDay || pendingTombstones.isNotEmpty() || stampedMerged.any { s ->
                                val remoteTs = remoteDocUpdatedAt["standards/${s.id}"]
                                s.id !in nextIds || (remoteTs != null && s.updatedAtEpochMs > remoteTs)
                            }
                        } else {
                            linkedChildId.isNotBlank() && stampedMerged.any { s ->
                                val remoteTs = remoteDocUpdatedAt["standards/${s.id}"]
                                s.childId == linkedChildId && s.id in nextIds && remoteTs != null && s.updatedAtEpochMs > remoteTs
                            }
                        }
                    }
                }
                markCollectionLoaded("standards", snap)
                if (hasUnsentLocalChanges && !isPendingWrite) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("chores").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/chores"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val isPendingWrite = snap.metadata.hasPendingWrites()
            val wasChoresLoaded = "chores" in loadedCollections
            val previousChoreStates = remoteChoreSnapshotState.toMap()
            val previousKnownIds = remoteChoreIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toChoreJob(est) }
            val nextIds = list.map { it.id }.toSet()
            val previousChildChoreStates = remoteChoreChildState.toMap()
            if (!isPendingWrite) {
                previousKnownIds.filter { it !in nextIds }.forEach {
                    remoteDocUpdatedAt.remove("chores/$it")
                    remoteChoreChildState.remove(it)
                }
            }
            remoteChoreIds.clear()
            remoteChoreIds.addAll(nextIds)
            remoteChoreSnapshotState.clear()
            list.forEach { chore ->
                if (!isPendingWrite) {
                    remoteDocUpdatedAt["chores/${chore.id}"] = chore.updatedAtEpochMs
                }
                remoteChoreSnapshotState[chore.id] = chore.status to chore.claimedByChildId
                val prevStatus = previousChoreStates[chore.id]?.first
                val prevChildSnap = previousChildChoreStates[chore.id]
                val curChildSnap = RemoteChoreChildSnapshot(
                    auditStatus = chore.auditStatus,
                    rejectedReason = chore.rejectedReason,
                    requiresPhotoProof = chore.requiresPhotoProof,
                    status = chore.status
                )
                remoteChoreChildState[chore.id] = curChildSnap
                if (chore.status != "AWAITING_APPROVAL") {
                    notifiedRemoteCompletionKeys.remove("chore:${chore.id}")
                } else if (wasChoresLoaded &&
                    isParentRole &&
                    !snap.metadata.hasPendingWrites() &&
                    prevStatus != "AWAITING_APPROVAL" &&
                    notifiedRemoteCompletionKeys.add("chore:${chore.id}")
                ) {
                    onRemoteCompletionDetected?.invoke(
                        RemoteCompletionEvent(
                            itemId = chore.id,
                            childId = chore.claimedByChildId.ifBlank { chore.assignedChildId },
                            title = chore.title,
                            isStandard = false,
                            detailLabel = chore.category
                        )
                    )
                }
                val choreOwnerId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
                if (wasChoresLoaded &&
                    !isParentRole &&
                    linkedChildId.isNotBlank() &&
                    choreOwnerId == linkedChildId &&
                    !snap.metadata.hasPendingWrites() &&
                    prevChildSnap != null
                ) {
                    if (!chore.isAuditFailed) {
                        notifiedRemoteChildActionKeys.remove("chore_audit:${chore.id}")
                    } else if (prevChildSnap.auditStatus != AuditStatus.FAILED.name &&
                        notifiedRemoteChildActionKeys.add("chore_audit:${chore.id}")
                    ) {
                        onRemoteChildActionDetected?.invoke(
                            RemoteChildActionEvent(
                                itemId = chore.id,
                                childId = linkedChildId,
                                itemType = "chore",
                                title = chore.title,
                                alertKind = TidyPayWidgetDeepLink.ALERT_AUDIT_FAILED,
                                note = chore.rejectedReason.ifBlank { chore.auditNote }
                            )
                        )
                    }
                    if (chore.rejectedReason.isBlank()) {
                        notifiedRemoteChildActionKeys.remove("chore_flag:${chore.id}")
                    } else if (!chore.isAuditFailed &&
                        chore.rejectedReason != prevChildSnap.rejectedReason &&
                        notifiedRemoteChildActionKeys.add("chore_flag:${chore.id}:${chore.rejectedReason.hashCode()}")
                    ) {
                        onRemoteChildActionDetected?.invoke(
                            RemoteChildActionEvent(
                                itemId = chore.id,
                                childId = linkedChildId,
                                itemType = "chore",
                                title = chore.title,
                                alertKind = TidyPayWidgetDeepLink.ALERT_SENT_BACK,
                                note = chore.rejectedReason
                            )
                        )
                    }
                    if (!chore.requiresPhotoProof) {
                        notifiedRemoteChildActionKeys.remove("chore_proof:${chore.id}")
                    } else if (!prevChildSnap.requiresPhotoProof &&
                        notifiedRemoteChildActionKeys.add("chore_proof:${chore.id}")
                    ) {
                        onRemoteChildActionDetected?.invoke(
                            RemoteChildActionEvent(
                                itemId = chore.id,
                                childId = linkedChildId,
                                itemType = "chore",
                                title = chore.title,
                                alertKind = TidyPayWidgetDeepLink.ALERT_PROOF_REQUESTED
                            )
                        )
                    }
                }
            }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllChores().map { it.toDomain() }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.CHORE)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "chores",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = true,
                            canLocalUpdateItem = { chore ->
                                isParentRole ||
                                    (chore.isKidProposal && chore.proposedByChildId == linkedChildId) ||
                                    chore.claimedByChildId == linkedChildId ||
                                    chore.assignedChildId.isBlank() ||
                                    chore.assignedChildId == linkedChildId
                            },
                            onLocalOverwritten = { local, remote, localTs, remoteTs, lastSyncedTs ->
                                if (local.status != remote.status || local.claimedByChildId != remote.claimedByChildId) {
                                    Log.w(
                                        "TidyPayChores",
                                        "Remote snapshot overwrote local chore id=${local.id} title=\"${local.title}\" " +
                                            "local=(status=${local.status},claimedBy=${local.claimedByChildId},ts=$localTs) " +
                                            "remote=(status=${remote.status},claimedBy=${remote.claimedByChildId},ts=$remoteTs) " +
                                            "lastSyncedTs=$lastSyncedTs role=$activeRole"
                                    )
                                }
                            }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllChores()
                            if (merged.isNotEmpty()) dao.upsertChores(merged.map { it.toEntity() })
                        }
                        hasUnsentLocalChanges = if (isParentRole) {
                            pendingTombstones.isNotEmpty() || merged.any { j ->
                                val remoteTs = remoteDocUpdatedAt["chores/${j.id}"]
                                j.id !in nextIds || (remoteTs != null && j.updatedAtEpochMs > remoteTs)
                            }
                        } else {
                            linkedChildId.isNotBlank() && merged.any { j ->
                                val remoteTs = remoteDocUpdatedAt["chores/${j.id}"]
                                val isMine = (j.isKidProposal && j.proposedByChildId == linkedChildId) ||
                                    j.claimedByChildId == linkedChildId ||
                                    j.assignedChildId.isBlank() ||
                                    j.assignedChildId == linkedChildId
                                isMine && (
                                    (j.isKidProposal && j.id !in nextIds) ||
                                        (j.id in nextIds && remoteTs != null && j.updatedAtEpochMs > remoteTs)
                                    )
                            }
                        }
                    }
                }
                markCollectionLoaded("chores", snap)
                if (hasUnsentLocalChanges && !isPendingWrite) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("rewards").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/rewards"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val previousKnownIds = remoteRewardIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toRewardItem(est) }
            val nextIds = list.map { it.id }.toSet()
            previousKnownIds.filter { it !in nextIds }.forEach { remoteDocUpdatedAt.remove("rewards/$it") }
            remoteRewardIds.clear()
            remoteRewardIds.addAll(nextIds)
            list.forEach { remoteDocUpdatedAt["rewards/${it.id}"] = it.updatedAtEpochMs }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllRewards().map { it.toDomain() }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.REWARD)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "rewards",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = isParentRole,
                            canLocalUpdateItem = { isParentRole }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllRewards()
                            if (merged.isNotEmpty()) dao.upsertRewards(merged.map { it.toEntity() })
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = pendingTombstones.isNotEmpty() || merged.any { r ->
                                val remoteTs = remoteDocUpdatedAt["rewards/${r.id}"]
                                r.id !in nextIds || (remoteTs != null && r.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("rewards", snap)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        // APPEND-ONLY Transactions listener: persists ledger rows verbatim without overwriting
        // authoritative Spend/Save/Give balances, and triggers once-only parent settlement of
        // child-authored spend transactions.
        listeners += hhRef.collection("transactions").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/transactions"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val fsTxs = snap.documents.mapNotNull { doc ->
                doc.toObject(FsTransaction::class.java, est)?.let { parsed ->
                    if (parsed.id.isBlank()) parsed.copy(id = doc.id) else parsed
                }
            }
            val wasTxLoaded = transactionsSnapshotLoaded
            val previousTxStatuses = remoteTxStatusById.toMap()
            remoteTransactionsById.clear()
            remoteTxStatusById.clear()
            fsTxs.forEach { tx ->
                if (tx.id.isNotBlank()) {
                    remoteTransactionsById[tx.id] = tx
                    remoteTxStatusById[tx.id] = tx.status
                    val prevTxStatus = previousTxStatuses[tx.id]
                    if (wasTxLoaded &&
                        !isParentRole &&
                        linkedChildId.isNotBlank() &&
                        tx.childId == linkedChildId &&
                        !snap.metadata.hasPendingWrites() &&
                        tx.type == TransactionType.REDEEM_REWARD.name &&
                        prevTxStatus == TransactionStatus.PENDING_FULFILLMENT.name &&
                        (tx.status == TransactionStatus.COMPLETED.name || tx.status == TransactionStatus.FULFILLED.name) &&
                        notifiedRemoteChildActionKeys.add("reward_approved:${tx.id}")
                    ) {
                        onRemoteChildActionDetected?.invoke(
                            RemoteChildActionEvent(
                                itemId = tx.rewardId.ifBlank { tx.id },
                                childId = linkedChildId,
                                itemType = "reward",
                                title = tx.title.removePrefix("Redeemed: ").ifBlank { "Your reward" },
                                alertKind = TidyPayWidgetDeepLink.ALERT_REWARD_APPROVED
                            )
                        )
                    }
                }
            }
            transactionsSnapshotLoaded = true
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                val rawTxs = fsTxs.map { it.toDomain() }
                withRemoteApply {
                    database.withTransaction {
                        val pendingTxTombstones = pendingTombstoneMapFor(SyncEntityType.TRANSACTION)
                        val txs = filterIncomingTransactionsWithTombstones(rawTxs, pendingTxTombstones)
                        if (txs.isNotEmpty()) {
                            val localTxById = dao.getEntireLedger().associate { it.id to it.toDomain() }
                            val changedTxs = txs.filter { incomingTx ->
                                val localTx = localTxById[incomingTx.id]
                                when {
                                    localTx == null -> true
                                    isParentRole &&
                                        shouldPushTransactionStatusUpdate("parent", incomingTx.status, localTx.status) &&
                                        localTx.updatedAtEpochMs > lastSyncMs -> false
                                    else -> localTx.status != incomingTx.status ||
                                        localTx.amountPence != incomingTx.amountPence ||
                                        localTx.pointsDelta != incomingTx.pointsDelta ||
                                        localTx.title != incomingTx.title ||
                                        localTx.type != incomingTx.type ||
                                        localTx.childId != incomingTx.childId ||
                                        localTx.rewardId != incomingTx.rewardId ||
                                        localTx.screenTimeMinutes != incomingTx.screenTimeMinutes
                                }
                            }
                            if (changedTxs.isNotEmpty()) {
                                dao.upsertTransactions(changedTxs.map { it.toEntity() })
                            }
                        }
                    }
                }
                if (isParentRole) {
                    settlePendingChildTransactionsIfReady(householdId, uid)
                } else if (linkedChildId.isNotBlank()) {
                    val refundedIds = fsTxs
                        .asSequence()
                        .filter { it.status == TransactionStatus.REFUNDED.name }
                        .map { it.id }
                        .toSet()
                    if (pruneSettledLocalChildTxIds(refundedIds)) {
                        reapplyLatestRemoteChildWithOverlay(linkedChildId)
                    }
                }
                updateSyncMetadata(snap.metadata.hasPendingWrites(), snap.metadata.isFromCache, null)
            }
        }

        listeners += hhRef.collection("spotChecks").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/spotChecks"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val previousKnownIds = remoteSpotCheckIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toSpotCheckItem(est) }
            val nextIds = list.map { it.id }.toSet()
            previousKnownIds.filter { it !in nextIds }.forEach { remoteDocUpdatedAt.remove("spotChecks/$it") }
            remoteSpotCheckIds.clear()
            remoteSpotCheckIds.addAll(nextIds)
            list.forEach { remoteDocUpdatedAt["spotChecks/${it.id}"] = it.updatedAtEpochMs }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllSpotChecks().map { it.toDomain() }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.SPOT_CHECK)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "spotChecks",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = isParentRole,
                            canLocalUpdateItem = { isParentRole || it.childId == linkedChildId }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllSpotChecks()
                            if (merged.isNotEmpty()) dao.upsertSpotChecks(merged.map { it.toEntity() })
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = pendingTombstones.isNotEmpty() || merged.any { s ->
                                val remoteTs = remoteDocUpdatedAt["spotChecks/${s.id}"]
                                s.id !in nextIds || (remoteTs != null && s.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("spotChecks", snap)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("issues").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/issues"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val previousKnownIds = remoteIssueIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toIssueLogItem(est) }
            val nextIds = list.map { it.id }.toSet()
            previousKnownIds.filter { it !in nextIds }.forEach { remoteDocUpdatedAt.remove("issues/$it") }
            remoteIssueIds.clear()
            remoteIssueIds.addAll(nextIds)
            list.forEach { remoteDocUpdatedAt["issues/${it.id}"] = it.updatedAtEpochMs }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllIssues().map { it.toDomain() }
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "issues",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = emptyMap(),
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = isParentRole,
                            canLocalUpdateItem = { isParentRole || it.childId == linkedChildId }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllIssues()
                            if (merged.isNotEmpty()) dao.upsertIssues(merged.map { it.toEntity() })
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = merged.any { i ->
                                val remoteTs = remoteDocUpdatedAt["issues/${i.id}"]
                                i.id !in nextIds || (remoteTs != null && i.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("issues", snap)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("behaviorPresets").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/behaviorPresets"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val previousKnownIds = remotePresetIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toBehaviorPreset(est) }
            val nextIds = list.map { it.id }.toSet()
            previousKnownIds.filter { it !in nextIds }.forEach { remoteDocUpdatedAt.remove("behaviorPresets/$it") }
            remotePresetIds.clear()
            remotePresetIds.addAll(nextIds)
            list.forEach { remoteDocUpdatedAt["behaviorPresets/${it.id}"] = it.updatedAtEpochMs }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllBehaviorPresets().map { it.toDomain() }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.BEHAVIOR_PRESET)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "behaviorPresets",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = isParentRole,
                            canLocalUpdateItem = { isParentRole }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllPresets()
                            if (merged.isNotEmpty()) dao.upsertBehaviorPresets(merged.map { it.toEntity() })
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = pendingTombstones.isNotEmpty() || merged.any { p ->
                                val remoteTs = remoteDocUpdatedAt["behaviorPresets/${p.id}"]
                                p.id !in nextIds || (remoteTs != null && p.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("behaviorPresets", snap)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("notices").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/notices"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val previousKnownIds = remoteNoticeIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toBehaviorNotice(est) }
            val nextIds = list.map { it.id }.toSet()
            previousKnownIds.filter { it !in nextIds }.forEach { remoteDocUpdatedAt.remove("notices/$it") }
            remoteNoticeIds.clear()
            remoteNoticeIds.addAll(nextIds)
            list.forEach { remoteDocUpdatedAt["notices/${it.id}"] = it.updatedAtEpochMs }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllNotices().map { it.toDomain() }
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "notices",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = emptyMap(),
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = isParentRole,
                            canLocalUpdateItem = { isParentRole || it.childId == linkedChildId }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllNotices()
                            if (merged.isNotEmpty()) dao.upsertNotices(merged.map { it.toEntity() })
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = merged.any { n ->
                                val remoteTs = remoteDocUpdatedAt["notices/${n.id}"]
                                n.id !in nextIds || (remoteTs != null && n.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("notices", snap)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("wishItems").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/wishItems"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val previousKnownIds = remoteWishItemIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toWishListItem(est) }
            val nextIds = list.map { it.id }.toSet()
            previousKnownIds.filter { it !in nextIds }.forEach { remoteDocUpdatedAt.remove("wishItems/$it") }
            remoteWishItemIds.clear()
            remoteWishItemIds.addAll(nextIds)
            list.forEach { remoteDocUpdatedAt["wishItems/${it.id}"] = it.updatedAtEpochMs }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllWishItems().map { it.toDomain() }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.WISH_ITEM)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "wishItems",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = true,
                            canLocalUpdateItem = { isParentRole || it.childId == linkedChildId }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllWishItems()
                            if (merged.isNotEmpty()) dao.upsertWishItems(merged.map { it.toEntity() })
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = pendingTombstones.isNotEmpty() || merged.any { w ->
                                val remoteTs = remoteDocUpdatedAt["wishItems/${w.id}"]
                                w.id !in nextIds || (remoteTs != null && w.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("wishItems", snap)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        listeners += hhRef.collection("perkProposals").addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/perkProposals"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val previousKnownIds = remotePerkProposalIds.toSet()
            val previousUpdatedAt = remoteDocUpdatedAt.toMap()
            val list = snap.documents.map { it.toPerkProposal(est) }
            val nextIds = list.map { it.id }.toSet()
            previousKnownIds.filter { it !in nextIds }.forEach { remoteDocUpdatedAt.remove("perkProposals/$it") }
            remotePerkProposalIds.clear()
            remotePerkProposalIds.addAll(nextIds)
            list.forEach { remoteDocUpdatedAt["perkProposals/${it.id}"] = it.updatedAtEpochMs }
            scope.launch {
                val lastSyncMs = getLastCloudSyncEpochMs()
                var hasUnsentLocalChanges = false
                withRemoteApply {
                    database.withTransaction {
                        val localItems = dao.getAllPerkProposals().map { it.toDomain() }
                        val pendingTombstones = pendingTombstoneMapFor(SyncEntityType.PERK_PROPOSAL)
                        val merged = mergeRemoteSnapshotSafely(
                            collection = "perkProposals",
                            remoteItems = list,
                            localItems = localItems,
                            remoteKnownIds = previousKnownIds,
                            remoteKnownUpdatedAt = previousUpdatedAt,
                            lastCloudSyncEpochMs = lastSyncMs,
                            pendingTombstones = pendingTombstones,
                            idOf = { it.id },
                            updatedAtOf = { it.updatedAtEpochMs },
                            canLocalCreateInCollection = true,
                            canLocalUpdateItem = { isParentRole || it.childId == linkedChildId }
                        )
                        if (merged.associateBy { it.id } != localItems.associateBy { it.id }) {
                            dao.deleteAllPerkProposals()
                            if (merged.isNotEmpty()) dao.upsertPerkProposals(merged.map { it.toEntity() })
                        }
                        if (isParentRole) {
                            hasUnsentLocalChanges = pendingTombstones.isNotEmpty() || merged.any { p ->
                                val remoteTs = remoteDocUpdatedAt["perkProposals/${p.id}"]
                                p.id !in nextIds || (remoteTs != null && p.updatedAtEpochMs > remoteTs)
                            }
                        }
                    }
                }
                markCollectionLoaded("perkProposals", snap)
                if (hasUnsentLocalChanges && isParentRole && !snap.metadata.hasPendingWrites()) {
                    pushCurrentDaoSnapshotIfNeeded(uid, householdId)
                }
            }
        }

        // Compressed Before/After Parent Audit photo thumbnails.
        // Linked child devices MUST filter by childId to satisfy firestore.rules.
        val auditPhotosQuery = if (isParentRole || linkedChildId.isBlank()) {
            hhRef.collection("auditPhotos")
        } else {
            hhRef.collection("auditPhotos").whereEqualTo("childId", linkedChildId)
        }
        listeners += auditPhotosQuery.addSnapshotListener { snap, err ->
            if (err != null) { handleListenerError(err, "${hhRef.path}/auditPhotos"); return@addSnapshotListener }
            snap ?: return@addSnapshotListener
            val docs = snap.documents
            scope.launch {
                docs.forEach { doc ->
                    val photoId = doc.getString("photoId").orEmpty().ifBlank { doc.id }
                    if (photoId.isBlank() || !remoteAuditPhotoIds.add(photoId)) return@forEach
                    if (proofStore.getProofFileIfExists(photoId) != null) return@forEach
                    val base64 = doc.getString("jpegBase64").orEmpty()
                    if (base64.isNotBlank()) {
                        val saved = proofStore.saveAuditThumbnailFromBase64(photoId, base64)
                        if (saved != null) onAuditPhotoSynced?.invoke(photoId)
                    }
                }
            }
        }
    }

    private fun markCollectionLoaded(col: String, snap: com.google.firebase.firestore.QuerySnapshot) {
        loadedCollections.add(col)
        if (!snap.metadata.isFromCache || snap.documents.isNotEmpty()) {
            serverLoadedCollections.add(col)
        }
        refreshInitialCoreSyncReady()
    }

    fun stopListeners() {
        listeners.forEach { reg ->
            try { reg.remove() } catch (_: Exception) {}
        }
        listeners.clear()
        remoteChildIds.clear()
        remoteStandardIds.clear()
        remoteChoreIds.clear()
        remoteRewardIds.clear()
        remoteSpotCheckIds.clear()
        remoteIssueIds.clear()
        remotePresetIds.clear()
        remoteNoticeIds.clear()
        remoteWishItemIds.clear()
        remotePerkProposalIds.clear()
        loadedCollections.clear()
        serverLoadedCollections.clear()
        _initialCoreSyncReady.value = false
        remoteChildHasActiveScreenSession.clear()
        remoteDocUpdatedAt.clear()
        remoteChoreSnapshotState.clear()
        remoteStandardCompletedById.clear()
        notifiedRemoteCompletionKeys.clear()
        remoteStandardChildState.clear()
        remoteChoreChildState.clear()
        remoteTxStatusById.clear()
        notifiedRemoteChildActionKeys.clear()
        remoteAuditPhotoIds.clear()
        remoteMemberRolesByUid.clear()
        remoteSettledChildTxIds.clear()
        remoteTransactionsById.clear()
        inFlightSettlementTxIds.clear()
        lastPushErrorMessage = null
        latestRemoteLinkedChild = null
        membersSnapshotLoaded = false
        settlementsSnapshotLoaded = false
        transactionsSnapshotLoaded = false
        householdDocLoaded = false
        remoteHouseholdUpdatedAtEpochMs = 0L
        parentPrivateLoaded = false
        remoteParentPrivateSignature = ""
        activeHouseholdId = ""
        activeRole = ""
        activeLinkedChildId = ""
    }

    fun clearCachedHousehold() {
        prefs.edit()
            .remove(KEY_HOUSEHOLD_ID)
            .remove(KEY_ROLE)
            .remove(KEY_LINKED_CHILD_ID)
            .remove(KEY_OWNER_FLAG)
            .remove(KEY_CLOUD_SYNCED_TOMBSTONES)
            .remove(KEY_LAST_SYNCED_EPOCH_MS)
            .remove(KEY_LOCAL_UNSETTLED_CHILD_TX_IDS)
            .apply()
    }

    private fun clearEverLinkedHousehold() {
        prefs.edit().remove(KEY_EVER_LINKED_HOUSEHOLD_ID).apply()
        _sessionState.update {
            it.copy(
                hasPreviousCloudLink = false,
                wasHouseholdOwnerBeforeSignOut = false
            )
        }
    }

    /**
     * Deletes or unlinks Cloud Sync records BEFORE wiping local Room state or signing out.
     * - Household creator (`ownerUid == uid`): deletes invites, subcollections, linked members,
     *   household root document, and user link pointer while online and authenticated.
     * - Co-parent (`ownerUid != uid`): deletes only their own `members/{uid}` and `users/{uid}` docs.
     * - Unlinked / local-only: returns [CloudResetOutcome.LOCAL_ONLY].
     * - Previously linked but currently signed out: refuses silent local-only reset and asks to sign in.
     * Fails fast on offline/server errors so local data is preserved safely for retry.
     */
    suspend fun deleteOrUnlinkHouseholdBeforeLocalReset(
        onProgress: (String) -> Unit = {}
    ): Result<CloudResetOutcome> {
        val uid = currentUid()
        val pendingDeleteHid = prefs.getString(KEY_PENDING_DELETE_HOUSEHOLD_ID, "").orEmpty()
        val hid = pendingDeleteHid.ifBlank {
            activeHouseholdId.ifBlank { prefs.getString(KEY_HOUSEHOLD_ID, "").orEmpty() }
        }
        val everLinkedHid = prefs.getString(KEY_EVER_LINKED_HOUSEHOLD_ID, "").orEmpty()
        if (requiresSignInBeforeCloudReset(uid = uid, activeOrCachedHid = hid, everLinkedHid = everLinkedHid)) {
            return Result.failure(
                IllegalStateException(
                    "This device was linked to Cloud Sync. Sign in with Google first so Cloud Sync can cleanly delete or unlink your household before resetting local data."
                )
            )
        }
        if (uid == null || hid.isBlank()) {
            stopListeners()
            clearPendingDeleteHouseholdId()
            clearCachedHousehold()
            clearEverLinkedHousehold()
            _sessionState.update {
                it.copy(
                    householdId = "",
                    householdName = "",
                    isHouseholdOwner = false,
                    activeInvite = null,
                    syncStatus = CloudSyncStatus.LOCAL_ONLY,
                    statusMessage = null
                )
            }
            return Result.success(CloudResetOutcome.LOCAL_ONLY)
        }

        val hhRef = db.collection("households").document(hid)
        val memberRef = hhRef.collection("members").document(uid)
        val userRef = db.collection("users").document(uid)
        val cachedRole = activeRole.ifBlank { prefs.getString(KEY_ROLE, "parent").orEmpty() }
        val cachedChildId = activeLinkedChildId.ifBlank { prefs.getString(KEY_LINKED_CHILD_ID, "").orEmpty() }
        val wasOwner = prefs.getBoolean(KEY_OWNER_FLAG, false)

        onProgress("Checking Cloud Sync connection…")
        val hhSnap = try {
            withTimeout(COMMIT_TIMEOUT_MS) { hhRef.get(Source.SERVER).await() }
        } catch (e: TimeoutCancellationException) {
            handleFirestoreError(e, OperationType.GET, hhRef.path)
            return Result.failure(
                IllegalStateException(
                    "Cloud Sync timed out while checking connection. Check your internet connection and tap Retry—your local data has been kept intact.",
                    e
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isPermissionDeniedError(e)) {
                val memberSnap = runCatching {
                    withTimeout(COMMIT_TIMEOUT_MS) { memberRef.get(Source.SERVER).await() }
                }.getOrNull()
                if (memberSnap != null && !memberSnap.exists()) {
                    tearingDownHousehold = true
                    try {
                        stopListeners()
                        runCatching { withTimeout(COMMIT_TIMEOUT_MS) { userRef.delete().await() } }
                        clearPendingDeleteHouseholdId()
                        clearCachedHousehold()
                        clearEverLinkedHousehold()
                        _sessionState.update {
                            it.copy(
                                householdId = "",
                                householdName = "",
                                isHouseholdOwner = false,
                                activeInvite = null,
                                syncStatus = CloudSyncStatus.LOCAL_ONLY,
                                statusMessage = null
                            )
                        }
                        return Result.success(
                            if (pendingDeleteHid == hid && wasOwner) {
                                CloudResetOutcome.DELETED_CLOUD_HOUSEHOLD
                            } else {
                                CloudResetOutcome.UNLINKED_COPARENT_DEVICE
                            }
                        )
                    } finally {
                        tearingDownHousehold = false
                    }
                }
                handleFirestoreError(e, OperationType.GET, hhRef.path)
                return Result.failure(
                    IllegalStateException("Permission denied while checking Cloud Sync. Ensure you are signed in as the household parent and retry.")
                )
            }
            handleFirestoreError(e, OperationType.GET, hhRef.path)
            return Result.failure(
                IllegalStateException("Unable to reach Cloud Sync. Check your internet connection and tap Retry—your local data has been kept intact.")
            )
        }

        if (!hhSnap.exists()) {
            tearingDownHousehold = true
            return try {
                stopListeners()
                runCatching { withTimeout(COMMIT_TIMEOUT_MS) { userRef.delete().await() } }
                clearPendingDeleteHouseholdId()
                clearCachedHousehold()
                clearEverLinkedHousehold()
                _sessionState.update {
                    it.copy(
                        householdId = "",
                        householdName = "",
                        isHouseholdOwner = false,
                        activeInvite = null,
                        syncStatus = CloudSyncStatus.LOCAL_ONLY,
                        statusMessage = null
                    )
                }
                Result.success(
                    if (pendingDeleteHid == hid && wasOwner) {
                        CloudResetOutcome.DELETED_CLOUD_HOUSEHOLD
                    } else {
                        CloudResetOutcome.UNLINKED_COPARENT_DEVICE
                    }
                )
            } finally {
                tearingDownHousehold = false
            }
        }

        val ownerUid = hhSnap.getString("ownerUid").orEmpty()
        tearingDownHousehold = true
        stopListeners()
        return try {
            if (ownerUid != uid) {
                executePendingSafeCoParentUnlink(
                    prefs = prefs,
                    hid = hid,
                    commitTimeoutMs = COMMIT_TIMEOUT_MS,
                    onProgress = onProgress,
                    commitUnlinkBatch = {
                        val batch = db.batch()
                        batch.delete(memberRef)
                        batch.delete(userRef)
                        batch.commit().await()
                    },
                    onRestoreListeners = { startListeners(hid, cachedRole, cachedChildId) },
                    onClearCompletedState = {
                        clearCachedHousehold()
                        clearEverLinkedHousehold()
                        _sessionState.update {
                            it.copy(
                                householdId = "",
                                householdName = "",
                                isHouseholdOwner = false,
                                activeInvite = null,
                                syncStatus = CloudSyncStatus.LOCAL_ONLY,
                                statusMessage = null
                            )
                        }
                    },
                    onErrorLogged = { err -> handleFirestoreError(err, OperationType.DELETE, hhRef.path) },
                    isPermissionDenied = { err -> isPermissionDeniedError(err) }
                )
            } else {
                val subcollections = listOf(
                    "parentPrivate",
                    "children",
                    "standards",
                    "chores",
                    "rewards",
                    "transactions",
                    "spotChecks",
                    "issues",
                    "behaviorPresets",
                    "notices",
                    "wishItems",
                    "perkProposals",
                    "childTxSettlements",
                    "auditPhotos",
                    "pushTokens"
                )
                executePendingSafeOwnerDeletion(
                    prefs = prefs,
                    hid = hid,
                    commitTimeoutMs = COMMIT_TIMEOUT_MS,
                    chunkSize = BATCH_CHUNK_SIZE,
                    onProgress = onProgress,
                    fetchOtherMemberRefs = {
                        hhRef.collection("members")
                            .get(Source.SERVER)
                            .await()
                            .documents
                            .filter { it.id != uid }
                            .map { it.reference }
                    },
                    fetchDataRefsToDelete = {
                        val refs = mutableListOf<DocumentReference>()
                        val invitesSnap = db.collection("invites")
                            .whereEqualTo("householdId", hid)
                            .get(Source.SERVER)
                            .await()
                        invitesSnap.documents.forEach { refs += it.reference }
                        subcollections.forEach { sub ->
                            val snap = hhRef.collection(sub).get(Source.SERVER).await()
                            snap.documents.forEach { refs += it.reference }
                        }
                        refs
                    },
                    commitDeleteChunk = { chunk ->
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it) }
                        batch.commit().await()
                    },
                    commitFinalHouseholdDelete = {
                        val finalBatch = db.batch()
                        finalBatch.delete(hhRef)
                        finalBatch.delete(memberRef)
                        finalBatch.delete(userRef)
                        finalBatch.commit().await()
                    },
                    onRestoreListeners = { startListeners(hid, cachedRole, cachedChildId) },
                    onClearCompletedState = {
                        clearCachedHousehold()
                        clearEverLinkedHousehold()
                        clearPendingMigrationState()
                        _sessionState.update {
                            it.copy(
                                householdId = "",
                                householdName = "",
                                isHouseholdOwner = false,
                                memberCount = 0,
                                members = emptyList(),
                                activeInvite = null,
                                syncStatus = CloudSyncStatus.LOCAL_ONLY,
                                statusMessage = null
                            )
                        }
                    },
                    onErrorLogged = { err -> handleFirestoreError(err, OperationType.DELETE, hhRef.path) },
                    isPermissionDenied = { err -> isPermissionDeniedError(err) }
                )
            }
        } finally {
            tearingDownHousehold = false
        }
    }

    private fun clearPendingDeleteHouseholdId() {
        prefs.edit().remove(KEY_PENDING_DELETE_HOUSEHOLD_ID).commit()
    }

    private fun clearPendingMigrationState() {
        prefs.edit()
            .remove(KEY_PENDING_MIGRATION_HOUSEHOLD_ID)
            .remove(KEY_PENDING_MIGRATION_UID)
            .commit()
    }

    /**
     * Pushes a local Room snapshot diff safely upward to Firestore when connected
     * (parents push household & catalog updates; children push their allowed actions).
     * Append-only transactions are created using deterministic IDs so concurrent approvals
     * from two parents collide cleanly without double-paying.
     */
    fun pushLocalSnapshotAsync(snapshot: VaultSnapshot) {
        val uid = currentUid() ?: return
        val hid = activeHouseholdId.takeIf { it.isNotBlank() } ?: return
        scope.launch {
            pushMutex.withLock {
                var attempts = 0
                while (isApplyingRemoteSnapshot() && !tearingDownHousehold && attempts < 10) {
                    delay(50L)
                    attempts++
                }
                if (tearingDownHousehold || activeHouseholdId != hid) return@withLock
                if (isApplyingRemoteSnapshot()) {
                    Log.w(TAG, "pushLocalSnapshotAsync deferred while remote snapshot still applying")
                    return@withLock
                }
                val freshSnapshot = if (attempts > 0) readLocalVaultSnapshotFromDao() ?: snapshot else snapshot
                pushLocalSnapshot(freshSnapshot, uid, hid)
            }
        }
    }

    /**
     * Requests a fresh Room-to-Firestore push after an explicit local mutation (such as toggling
     * or verifying a Daily Standard), ensuring remote-apply windows cannot silently drop the edit.
     */
    fun pushCurrentDaoSnapshotAsync(reason: String) {
        val uid = currentUid() ?: return
        val hid = activeHouseholdId.takeIf { it.isNotBlank() } ?: return
        if (tearingDownHousehold) return
        scope.launch {
            pushMutex.withLock {
                var attempts = 0
                while (isApplyingRemoteSnapshot() && !tearingDownHousehold && attempts < 10) {
                    delay(50L)
                    attempts++
                }
                if (tearingDownHousehold || activeHouseholdId != hid || isApplyingRemoteSnapshot()) {
                    Log.w(TAG, "Skipped pushCurrentDaoSnapshotAsync($reason): applying=${isApplyingRemoteSnapshot()} tearingDown=$tearingDownHousehold")
                    return@withLock
                }
                val snapshot = readLocalVaultSnapshotFromDao() ?: return@withLock
                pushLocalSnapshot(snapshot, uid, hid)
            }
        }
    }

    private fun pushCurrentDaoSnapshotIfNeeded(uid: String, hid: String) {
        if (tearingDownHousehold || uid.isBlank() || hid.isBlank()) return
        scope.launch {
            pushMutex.withLock {
                var attempts = 0
                while (isApplyingRemoteSnapshot() && !tearingDownHousehold && attempts < 10) {
                    delay(50L)
                    attempts++
                }
                if (isApplyingRemoteSnapshot() || tearingDownHousehold) return@withLock
                if (activeHouseholdId != hid) return@withLock
                val snapshot = readLocalVaultSnapshotFromDao() ?: return@withLock
                pushLocalSnapshot(snapshot, uid, hid)
            }
        }
    }

    private suspend fun readLocalVaultSnapshotFromDao(): VaultSnapshot? {
        val settings = dao.getSettings()?.toDomain() ?: return null
        return VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = System.currentTimeMillis(),
            settings = settings,
            children = dao.getAllChildren().map { it.toDomain() },
            standards = dao.getAllStandards().map { it.toDomain() },
            chores = dao.getAllChores().map { it.toDomain() },
            rewards = dao.getAllRewards().map { it.toDomain() },
            transactions = dao.getEntireLedger().map { it.toDomain() },
            spotChecks = dao.getAllSpotChecks().map { it.toDomain() },
            issues = dao.getAllIssues().map { it.toDomain() },
            behaviorPresets = dao.getAllBehaviorPresets().map { it.toDomain() },
            notices = dao.getAllNotices().map { it.toDomain() },
            pairedDevices = dao.getAllPairedDevices().map { it.toDomain() },
            wishItems = dao.getAllWishItems().map { it.toDomain() },
            perkProposals = dao.getAllPerkProposals().map { it.toDomain() },
            tombstones = dao.getAllTombstones().map { it.toDomain() }
        )
    }

    private suspend fun pushLocalSnapshot(snapshot: VaultSnapshot, uid: String, hid: String) {
        val hhRef = db.collection("households").document(hid)
        val pushStartedMs = System.currentTimeMillis()
        val syncedTombstones = loadSyncedTombstoneKeys()
        try {
            if (activeRole == "parent") {
                val plan = planParentCloudPush(
                    snapshot = snapshot,
                    remoteIdsByCollection = currentRemoteIdsByCollection(),
                    remoteDocUpdatedAt = remoteDocUpdatedAt.toMap(),
                    loadedCollections = loadedCollections.toSet(),
                    serverLoadedCollections = serverLoadedCollections.toSet(),
                    lastCloudSyncEpochMs = getLastCloudSyncEpochMs(),
                    remoteHouseholdUpdatedAtEpochMs = remoteHouseholdUpdatedAtEpochMs,
                    householdDocLoaded = householdDocLoaded,
                    isOwner = prefs.getBoolean(KEY_OWNER_FLAG, false),
                    remoteParentPrivateSignature = remoteParentPrivateSignature,
                    parentPrivateLoaded = parentPrivateLoaded,
                    syncedTombstoneKeys = syncedTombstones,
                    remoteTransactionsById = remoteTransactionsById.toMap(),
                    transactionsSnapshotLoaded = transactionsSnapshotLoaded,
                    includeAllTransactionsWhenLoaded = true
                )
                if (!plan.hasAnyWork) {
                    val settleRes = settlePendingChildTransactionsIfReady(hid, uid)
                    if (settleRes.isFailure) {
                        val err = settleRes.exceptionOrNull()
                        val transient = err != null && isTransientOfflineError(err)
                        val msg = if (transient) null else mapFriendlyCloudSyncError(err)
                        lastPushErrorMessage = msg
                        _sessionState.update {
                            it.copy(
                                syncStatus = if (transient) CloudSyncStatus.OFFLINE_QUEUED else CloudSyncStatus.ERROR,
                                statusMessage = msg ?: "Waiting for connection…"
                            )
                        }
                    }
                    return
                }
                if (plan.pushHouseholdSettings) {
                    hhRef.set(snapshot.settings.toHouseholdUpdateMap(), SetOptions.merge()).await()
                    remoteHouseholdUpdatedAtEpochMs = maxOf(
                        remoteHouseholdUpdatedAtEpochMs,
                        snapshot.settings.updatedAtEpochMs.coerceAtLeast(1L)
                    )
                }
                if (plan.pushParentPrivate) {
                    hhRef.collection("parentPrivate").document("security")
                        .set(snapshot.settings.toParentPrivateMap(), SetOptions.merge()).await()
                    remoteParentPrivateSignature = snapshot.settings.toParentPrivateSignature()
                }
                val allOps = plan.upsertOps + plan.deleteOps
                val committedTombstoneKeys = mutableListOf<String>()
                var firstBatchError: Throwable? = null
                fun markParentOpCommitted(op: CloudDocOp) {
                    if (op.kind == CloudDocOpKind.DELETE) {
                        removeRemoteId(op.collection, op.docId)
                        op.tombstoneKey?.let { committedTombstoneKeys += it }
                    } else {
                        recordRemoteDocSynced(op.collection, op.docId, op.updatedAtEpochMs)
                        if (op.collection == "chores") {
                            val pushedStatus = op.payload["status"] as? String
                            val pushedClaimed = op.payload["claimedByChildId"] as? String
                            if (pushedStatus != null && pushedClaimed != null) {
                                remoteChoreSnapshotState[op.docId] = pushedStatus to pushedClaimed
                            }
                        }
                    }
                }
                allOps.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { op ->
                        val ref = hhRef.collection(op.collection).document(op.docId)
                        when (op.kind) {
                            CloudDocOpKind.UPSERT_MERGE -> batch.set(ref, op.payload, SetOptions.merge())
                            CloudDocOpKind.CREATE -> batch.set(ref, op.payload)
                            CloudDocOpKind.UPDATE -> batch.update(ref, op.payload)
                            CloudDocOpKind.DELETE -> batch.delete(ref)
                        }
                    }
                    try {
                        batch.commit().await()
                        chunk.forEach { markParentOpCommitted(it) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (batchErr: Exception) {
                        if (isTransientOfflineError(batchErr) || chunk.size <= 1) {
                            val single = chunk.firstOrNull()
                            if (single != null) {
                                handleFirestoreError(batchErr, OperationType.WRITE, "${hhRef.path}/${single.collection}/${single.docId}")
                                if (single.collection == "standards") {
                                    Log.e("TidyPayStandards", "Parent write failed on standards/${single.docId} ts=${single.updatedAtEpochMs}", batchErr)
                                }
                            }
                            if (firstBatchError == null) firstBatchError = batchErr
                        } else {
                            Log.w(TAG, "Parent batch commit failed (${chunk.size} ops); retrying individually to isolate bad doc: ${batchErr.message}")
                            chunk.forEach { op ->
                                val ref = hhRef.collection(op.collection).document(op.docId)
                                try {
                                    when (op.kind) {
                                        CloudDocOpKind.UPSERT_MERGE -> ref.set(op.payload, SetOptions.merge()).await()
                                        CloudDocOpKind.CREATE -> ref.set(op.payload).await()
                                        CloudDocOpKind.UPDATE -> ref.update(op.payload).await()
                                        CloudDocOpKind.DELETE -> ref.delete().await()
                                    }
                                    markParentOpCommitted(op)
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (opErr: Exception) {
                                    handleFirestoreError(opErr, OperationType.WRITE, ref.path)
                                    if (op.collection == "standards") {
                                        Log.e("TidyPayStandards", "Parent individual write failed on standards/${op.docId} kind=${op.kind} ts=${op.updatedAtEpochMs}", opErr)
                                    }
                                    if (firstBatchError == null) firstBatchError = opErr
                                }
                            }
                        }
                    }
                }
                if (committedTombstoneKeys.isNotEmpty()) {
                    markTombstonesSynced(committedTombstoneKeys)
                }
                // Push all new append-only transactions or parent-fulfilled/refunded status transitions
                var firstTxError: Throwable? = null
                plan.transactionsToPush.forEach { tx ->
                    val res = pushAppendOnlyTransaction(tx, uid, hid)
                    if (res.isFailure && firstTxError == null) {
                        firstTxError = res.exceptionOrNull()
                    }
                }
                val settleRes = settlePendingChildTransactionsIfReady(hid, uid)
                val settleErr = settleRes.exceptionOrNull()
                val failure = firstBatchError ?: firstTxError ?: settleErr
                if (failure == null) {
                    lastPushErrorMessage = null
                    // Only advance the global sync watermark once core collections have loaded so
                    // an early household-only push cannot poison LWW checks for unloaded standards/chores.
                    if ("children" in loadedCollections && "standards" in loadedCollections && "chores" in loadedCollections) {
                        setLastCloudSyncEpochMs(pushStartedMs)
                    }
                    updateSyncMetadata(isPending = false, isOffline = false, familyName = null)
                } else if (isTransientOfflineError(failure)) {
                    lastPushErrorMessage = null
                    _sessionState.update {
                        it.copy(syncStatus = CloudSyncStatus.OFFLINE_QUEUED, statusMessage = "Waiting for connection…")
                    }
                } else {
                    val friendly = mapFriendlyCloudSyncError(failure, "Cloud Sync couldn't save some updates.")
                    lastPushErrorMessage = friendly
                    _sessionState.update {
                        it.copy(syncStatus = CloudSyncStatus.ERROR, statusMessage = friendly)
                    }
                }
            } else if (activeRole == "child") {
                val myChildId = activeLinkedChildId.ifBlank { prefs.getString(KEY_LINKED_CHILD_ID, "").orEmpty() }
                if (myChildId.isBlank()) return
                val childOps = buildChildSyncOperations(
                    snapshot = snapshot,
                    linkedChildId = myChildId,
                    remoteIdsByCollection = currentRemoteIdsByCollection(),
                    remoteDocUpdatedAt = remoteDocUpdatedAt.toMap(),
                    remoteChoreSnapshotState = remoteChoreSnapshotState.toMap(),
                    syncedTombstoneKeys = syncedTombstones,
                    remoteChildHasActiveScreenSession = remoteChildHasActiveScreenSession.toSet()
                )
                val committedTombstoneKeys = mutableListOf<String>()
                var hadTransientFailure = false
                var permanentErrorMsg: String? = null
                childOps.forEach { op ->
                    val ref = hhRef.collection(op.collection).document(op.docId)
                    try {
                        when (op.kind) {
                            CloudDocOpKind.CREATE -> ref.set(op.payload).await()
                            CloudDocOpKind.UPDATE -> ref.update(op.payload).await()
                            CloudDocOpKind.UPSERT_MERGE -> ref.set(op.payload, SetOptions.merge()).await()
                            CloudDocOpKind.DELETE -> ref.delete().await()
                        }
                        if (op.kind == CloudDocOpKind.DELETE) {
                            removeRemoteId(op.collection, op.docId)
                            op.tombstoneKey?.let { committedTombstoneKeys += it }
                        } else {
                            recordRemoteDocSynced(op.collection, op.docId, op.updatedAtEpochMs)
                            if (op.collection == "chores") {
                                val nextStatus = op.payload["status"] as? String
                                val nextClaimed = op.payload["claimedByChildId"] as? String
                                if (nextStatus != null && nextClaimed != null) {
                                    remoteChoreSnapshotState[op.docId] = nextStatus to nextClaimed
                                }
                            } else if (op.collection == "children" && op.docId == myChildId) {
                                val startedMs = (op.payload["activeScreenSessionStartedEpochMs"] as? Number)?.toLong() ?: 0L
                                val remainingSec = (op.payload["activeScreenSessionRemainingSeconds"] as? Number)?.toLong() ?: 0L
                                if (startedMs > 0L || remainingSec > 0L) {
                                    remoteChildHasActiveScreenSession.add(myChildId)
                                } else {
                                    remoteChildHasActiveScreenSession.remove(myChildId)
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val isBenignRace = isAlreadyExistsError(e) || (
                            isPermissionDeniedError(e) && (
                                (op.collection == "chores" && op.kind == CloudDocOpKind.UPDATE) ||
                                    (op.kind == CloudDocOpKind.DELETE && op.docId !in remoteSetFor(op.collection).orEmpty())
                                )
                            )
                        if (isBenignRace) {
                            if (op.kind == CloudDocOpKind.DELETE && op.docId !in remoteSetFor(op.collection).orEmpty()) {
                                op.tombstoneKey?.let { committedTombstoneKeys += it }
                            }
                            Log.w(TAG, "Child sync skipped benign race on ${op.collection}/${op.docId}: ${e.localizedMessage}")
                        } else if (isTransientOfflineError(e)) {
                            hadTransientFailure = true
                            handleFirestoreError(e, OperationType.WRITE, ref.path)
                        } else {
                            handleFirestoreError(e, OperationType.WRITE, ref.path)
                            if (op.collection == "standards") {
                                Log.e(
                                    "TidyPayStandards",
                                    "Child write failed on standards/${op.docId} kind=${op.kind} ts=${op.updatedAtEpochMs} keys=${op.payload.keys}",
                                    e
                                )
                            }
                            if (permanentErrorMsg == null) {
                                permanentErrorMsg = mapFriendlyCloudSyncError(e, "Could not sync one of your updates.")
                            }
                            if (isPermissionDeniedError(e)) {
                                scope.launch { verifyAndHandlePossibleRevocation(hid, "child") }
                            }
                        }
                    }
                }
                if (committedTombstoneKeys.isNotEmpty()) {
                    markTombstonesSynced(committedTombstoneKeys)
                }
                // Child devices push only rule-permitted non-positive spend transactions for their own profile
                val childSpendTxs = selectTransactionsToPush(
                    transactions = snapshot.transactions,
                    includeAllWhenLoaded = transactionsSnapshotLoaded
                ).filter { tx ->
                    tx.childId == myChildId &&
                        tx.amountPence <= 0L &&
                        tx.pointsDelta <= 0L &&
                        tx.type in CHILD_ALLOWED_TX_TYPES
                }
                val newOverlayIds = childSpendTxs
                    .asSequence()
                    .filter { tx ->
                        tx.type in CLOUD_CHILD_REPLAYABLE_TX_TYPES &&
                            tx.statusEnum != TransactionStatus.REFUNDED &&
                            tx.id !in remoteSettledChildTxIds &&
                            (remoteTransactionsById[tx.id]?.createdByUid.isNullOrBlank() ||
                                remoteTransactionsById[tx.id]?.createdByUid == uid)
                    }
                    .map { it.id }
                    .toList()
                if (newOverlayIds.isNotEmpty()) {
                    addLocalUnsettledChildTxIds(newOverlayIds)
                }
                childSpendTxs.forEach { tx ->
                    val res = pushAppendOnlyTransaction(tx, uid, hid)
                    if (res.isFailure) {
                        val err = res.exceptionOrNull()
                        if (err != null && isTransientOfflineError(err)) {
                            hadTransientFailure = true
                        } else if (permanentErrorMsg == null) {
                            permanentErrorMsg = mapFriendlyCloudSyncError(err, "Could not sync a wallet transaction.")
                        }
                    }
                }
                when {
                    permanentErrorMsg != null -> {
                        lastPushErrorMessage = permanentErrorMsg
                        _sessionState.update {
                            it.copy(syncStatus = CloudSyncStatus.ERROR, statusMessage = permanentErrorMsg)
                        }
                    }
                    hadTransientFailure -> {
                        lastPushErrorMessage = null
                        _sessionState.update {
                            it.copy(syncStatus = CloudSyncStatus.OFFLINE_QUEUED, statusMessage = "Waiting for connection…")
                        }
                    }
                    else -> {
                        lastPushErrorMessage = null
                        setLastCloudSyncEpochMs(pushStartedMs)
                        updateSyncMetadata(isPending = false, isOffline = false, familyName = null)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAlreadyExistsError(e)) {
                handleFirestoreError(e, OperationType.WRITE, "households/$hid")
                if (isTransientOfflineError(e)) {
                    _sessionState.update {
                        it.copy(syncStatus = CloudSyncStatus.OFFLINE_QUEUED, statusMessage = "Waiting for connection…")
                    }
                } else {
                    val friendly = mapFriendlyCloudSyncError(e, "Cloud Sync couldn't save your updates.")
                    lastPushErrorMessage = friendly
                    _sessionState.update {
                        it.copy(syncStatus = CloudSyncStatus.ERROR, statusMessage = friendly)
                    }
                }
            }
        }
    }

    private fun seedRemoteTrackingFromSnapshot(snapshot: VaultSnapshot) {
        remoteChildIds.clear(); remoteChildIds.addAll(snapshot.children.map { it.id })
        remoteStandardIds.clear(); remoteStandardIds.addAll(snapshot.standards.map { it.id })
        remoteChoreIds.clear(); remoteChoreIds.addAll(snapshot.chores.map { it.id })
        remoteRewardIds.clear(); remoteRewardIds.addAll(snapshot.rewards.map { it.id })
        remoteSpotCheckIds.clear(); remoteSpotCheckIds.addAll(snapshot.spotChecks.map { it.id })
        remoteIssueIds.clear(); remoteIssueIds.addAll(snapshot.issues.map { it.id })
        remotePresetIds.clear(); remotePresetIds.addAll(snapshot.behaviorPresets.map { it.id })
        remoteNoticeIds.clear(); remoteNoticeIds.addAll(snapshot.notices.map { it.id })
        remoteWishItemIds.clear(); remoteWishItemIds.addAll(snapshot.wishItems.map { it.id })
        remotePerkProposalIds.clear(); remotePerkProposalIds.addAll(snapshot.perkProposals.map { it.id })
        val allCols = listOf(
            "children", "standards", "chores", "rewards",
            "spotChecks", "issues", "behaviorPresets", "notices", "wishItems", "perkProposals"
        )
        loadedCollections.clear()
        loadedCollections.addAll(allCols)
        serverLoadedCollections.clear()
        serverLoadedCollections.addAll(allCols)
        remoteChildHasActiveScreenSession.clear()
        snapshot.children.filter { it.hasScreenTimeSession }.forEach { remoteChildHasActiveScreenSession.add(it.id) }
        remoteHouseholdUpdatedAtEpochMs = snapshot.settings.updatedAtEpochMs.coerceAtLeast(1L)
        householdDocLoaded = true
        refreshInitialCoreSyncReady()
        remoteParentPrivateSignature = snapshot.settings.toParentPrivateSignature()
        parentPrivateLoaded = true
        remoteTransactionsById.clear()
        snapshot.transactions.forEach { tx ->
            if (tx.id.isNotBlank()) {
                remoteTransactionsById[tx.id] = FsTransaction(
                    id = tx.id,
                    childId = tx.childId,
                    childName = tx.childName,
                    title = tx.title,
                    type = tx.type,
                    amountPence = tx.amountPence,
                    pointsDelta = tx.pointsDelta,
                    status = tx.status,
                    rewardId = tx.rewardId,
                    spendCategory = tx.spendCategory,
                    screenTimeMinutes = tx.screenTimeMinutes,
                    createdAtEpochMs = tx.createdAtEpochMs
                )
            }
        }
        transactionsSnapshotLoaded = true
        remoteDocUpdatedAt.clear()
        snapshot.children.forEach { remoteDocUpdatedAt["children/${it.id}"] = it.updatedAtEpochMs }
        snapshot.standards.forEach { remoteDocUpdatedAt["standards/${it.id}"] = it.updatedAtEpochMs }
        snapshot.chores.forEach {
            remoteDocUpdatedAt["chores/${it.id}"] = it.updatedAtEpochMs
            remoteChoreSnapshotState[it.id] = it.status to it.claimedByChildId
        }
        snapshot.rewards.forEach { remoteDocUpdatedAt["rewards/${it.id}"] = it.updatedAtEpochMs }
        snapshot.spotChecks.forEach { remoteDocUpdatedAt["spotChecks/${it.id}"] = it.updatedAtEpochMs }
        snapshot.issues.forEach { remoteDocUpdatedAt["issues/${it.id}"] = it.updatedAtEpochMs }
        snapshot.behaviorPresets.forEach { remoteDocUpdatedAt["behaviorPresets/${it.id}"] = it.updatedAtEpochMs }
        snapshot.notices.forEach { remoteDocUpdatedAt["notices/${it.id}"] = it.updatedAtEpochMs }
        snapshot.wishItems.forEach { remoteDocUpdatedAt["wishItems/${it.id}"] = it.updatedAtEpochMs }
        snapshot.perkProposals.forEach { remoteDocUpdatedAt["perkProposals/${it.id}"] = it.updatedAtEpochMs }
    }

    private fun currentRemoteIdsByCollection(): Map<String, Set<String>> = mapOf(
        "children" to remoteChildIds.toSet(),
        "standards" to remoteStandardIds.toSet(),
        "chores" to remoteChoreIds.toSet(),
        "rewards" to remoteRewardIds.toSet(),
        "spotChecks" to remoteSpotCheckIds.toSet(),
        "issues" to remoteIssueIds.toSet(),
        "behaviorPresets" to remotePresetIds.toSet(),
        "notices" to remoteNoticeIds.toSet(),
        "wishItems" to remoteWishItemIds.toSet(),
        "perkProposals" to remotePerkProposalIds.toSet()
    )

    private fun remoteSetFor(collection: String): MutableSet<String>? = when (collection) {
        "children" -> remoteChildIds
        "standards" -> remoteStandardIds
        "chores" -> remoteChoreIds
        "rewards" -> remoteRewardIds
        "spotChecks" -> remoteSpotCheckIds
        "issues" -> remoteIssueIds
        "behaviorPresets" -> remotePresetIds
        "notices" -> remoteNoticeIds
        "wishItems" -> remoteWishItemIds
        "perkProposals" -> remotePerkProposalIds
        else -> null
    }

    private fun recordRemoteDocSynced(collection: String, docId: String, updatedAtEpochMs: Long) {
        remoteSetFor(collection)?.add(docId)
        remoteDocUpdatedAt["$collection/$docId"] = updatedAtEpochMs.coerceAtLeast(1L)
    }

    private fun removeRemoteId(collection: String, docId: String) {
        remoteSetFor(collection)?.remove(docId)
        remoteDocUpdatedAt.remove("$collection/$docId")
        if (collection == "chores") remoteChoreSnapshotState.remove(docId)
    }

    private fun loadSyncedTombstoneKeys(): Set<String> =
        prefs.getStringSet(KEY_CLOUD_SYNCED_TOMBSTONES, emptySet())?.toSet().orEmpty()

    private fun markTombstonesSynced(keys: Collection<String>) {
        if (keys.isEmpty()) return
        val updated = loadSyncedTombstoneKeys().toMutableSet().apply { addAll(keys) }
        prefs.edit().putStringSet(KEY_CLOUD_SYNCED_TOMBSTONES, updated).commit()
    }

    private suspend fun pendingTombstoneMapFor(entityType: String): Map<String, Long> {
        val synced = loadSyncedTombstoneKeys()
        return dao.getAllTombstones()
            .asSequence()
            .map { it.toDomain() }
            .filter { it.entityType == entityType && tombstoneSyncKey(it) !in synced }
            .associate { it.entityId to it.deletedAtEpochMs }
    }

    private fun getLastCloudSyncEpochMs(): Long =
        prefs.getLong(KEY_LAST_SYNCED_EPOCH_MS, 0L)

    private fun setLastCloudSyncEpochMs(epochMs: Long) {
        val next = maxOf(getLastCloudSyncEpochMs(), epochMs)
        prefs.edit().putLong(KEY_LAST_SYNCED_EPOCH_MS, next).commit()
    }

    private fun loadLocalUnsettledChildTxIds(): Set<String> =
        prefs.getStringSet(KEY_LOCAL_UNSETTLED_CHILD_TX_IDS, emptySet())?.toSet().orEmpty()

    private fun addLocalUnsettledChildTxIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val current = loadLocalUnsettledChildTxIds()
        val toAdd = ids.filter { it.isNotBlank() && it !in current && it !in remoteSettledChildTxIds }
        if (toAdd.isEmpty()) return
        val updated = current.toMutableSet().apply { addAll(toAdd) }
        prefs.edit().putStringSet(KEY_LOCAL_UNSETTLED_CHILD_TX_IDS, updated).commit()
    }

    private fun pruneSettledLocalChildTxIds(settledIds: Set<String>): Boolean {
        if (settledIds.isEmpty()) return false
        val current = loadLocalUnsettledChildTxIds()
        val remaining = current - settledIds
        if (remaining.size == current.size) return false
        prefs.edit().putStringSet(KEY_LOCAL_UNSETTLED_CHILD_TX_IDS, remaining).commit()
        return true
    }

    /**
     * Immediately records locally created child spend/vault/donation/screen-time transactions
     * for optimistic overlay protection before the next remote `children` snapshot arrives.
     */
    suspend fun trackLocalChildSpendTransactions(childId: String) {
        if (!isPersistedChildRole()) return
        val myChildId = activeLinkedChildId.ifBlank { prefs.getString(KEY_LINKED_CHILD_ID, "").orEmpty() }
        if (myChildId.isBlank() || childId != myChildId) return
        val uid = currentUid()
        val localIds = dao.getEntireLedger()
            .asSequence()
            .map { it.toDomain() }
            .filter { tx ->
                tx.childId == myChildId &&
                    tx.type in CLOUD_CHILD_REPLAYABLE_TX_TYPES &&
                    tx.amountPence <= 0L &&
                    tx.pointsDelta <= 0L &&
                    tx.statusEnum != TransactionStatus.REFUNDED &&
                    tx.id !in remoteSettledChildTxIds &&
                    (remoteTransactionsById[tx.id]?.createdByUid.isNullOrBlank() ||
                        (uid != null && remoteTransactionsById[tx.id]?.createdByUid == uid))
            }
            .map { it.id }
            .toList()
        if (localIds.isNotEmpty()) {
            addLocalUnsettledChildTxIds(localIds)
        }
    }

    private suspend fun reapplyLatestRemoteChildWithOverlay(linkedChildId: String) {
        val remoteChild = latestRemoteLinkedChild ?: return
        if (remoteChild.id != linkedChildId || tearingDownHousehold) return
        withRemoteApply {
            database.withTransaction {
                val localChild = dao.getChildById(linkedChildId)?.toDomain()
                val localTxs = dao.getEntireLedger().map { it.toDomain() }
                val settings = dao.getSettings()?.toDomain() ?: FamilySettings()
                val rewardsById = dao.getAllRewards().associate { it.id to it.toDomain() }
                val overlaid = overlayUnsettledChildTransactionsOnChildProfile(
                    remoteChild = remoteChild,
                    localChild = localChild,
                    localTransactions = localTxs,
                    localUnsettledChildTxIds = loadLocalUnsettledChildTxIds(),
                    remoteSettledChildTxIds = remoteSettledChildTxIds.toSet(),
                    settings = settings,
                    rewardsById = rewardsById,
                    nowMs = System.currentTimeMillis(),
                    preserveLocalActiveScreenSession = (remoteChild.id !in remoteChildHasActiveScreenSession)
                )
                if (localChild != overlaid) {
                    dao.upsertChild(overlaid.toEntity())
                }
            }
        }
    }

    /**
     * Atomically replays each unsettled child-authored transaction once on a parent device,
     * guarded by an immutable `/households/{hid}/childTxSettlements/{txId}` lock document so
     * multiple online parents (Owner + Co-Parent) never double-apply any child spend.
     */
    private suspend fun settlePendingChildTransactionsIfReady(hid: String, uid: String): Result<Unit> {
        if (tearingDownHousehold ||
            activeRole != "parent" ||
            activeHouseholdId != hid ||
            !membersSnapshotLoaded ||
            !settlementsSnapshotLoaded ||
            !transactionsSnapshotLoaded
        ) {
            return Result.success(Unit)
        }
        val pending = selectUnsettledChildTransactionsForParent(
            remoteTransactions = remoteTransactionsById.values.toList(),
            memberRolesByUid = remoteMemberRolesByUid.toMap(),
            settledTxIds = remoteSettledChildTxIds.toSet(),
            inFlightTxIds = inFlightSettlementTxIds.toSet()
        )
        if (pending.isEmpty()) return Result.success(Unit)

        val hhRef = db.collection("households").document(hid)
        val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        var firstFailure: Throwable? = null
        for (fsTx in pending) {
            if (tearingDownHousehold || activeRole != "parent" || activeHouseholdId != hid) break
            if (!inFlightSettlementTxIds.add(fsTx.id)) continue
            try {
                val settlementRef = hhRef.collection("childTxSettlements").document(fsTx.id)
                val childRef = hhRef.collection("children").document(fsTx.childId)
                val txRef = hhRef.collection("transactions").document(fsTx.id)
                val domainTx = fsTx.toDomain()
                val settledResult = withTimeout(COMMIT_TIMEOUT_MS) {
                    db.runTransaction { tr ->
                        val existingSettlement = tr.get(settlementRef)
                        if (existingSettlement.exists()) {
                            return@runTransaction null
                        }
                        val childSnap = tr.get(childRef)
                        if (!childSnap.exists()) {
                            return@runTransaction null
                        }
                        val hhSnap = tr.get(hhRef)
                        val rewardSnap = if (domainTx.typeEnum == TransactionType.REDEEM_REWARD && domainTx.rewardId.isNotBlank()) {
                            tr.get(hhRef.collection("rewards").document(domainTx.rewardId))
                        } else {
                            null
                        }

                        val remoteChild = childSnap.toChildProfile(est)
                        val remoteSettings = FamilySettings(
                            parentMatchPercent = (hhSnap.getLong("parentMatchPercent") ?: 0L).toInt().coerceIn(0, 500),
                            sharedGoalTitle = hhSnap.getString("sharedGoalTitle").orEmpty(),
                            sharedGoalTargetPence = hhSnap.getLong("sharedGoalTargetPence") ?: 0L,
                            sharedGoalSavedPence = hhSnap.getLong("sharedGoalSavedPence") ?: 0L,
                            sharedGoalActive = hhSnap.getBoolean("sharedGoalActive") ?: false
                        )
                        val rewardsById = if (rewardSnap != null && rewardSnap.exists()) {
                            val r = rewardSnap.toRewardItem(est)
                            mapOf(r.id to r)
                        } else {
                            emptyMap()
                        }
                        val nowMs = System.currentTimeMillis()
                        val result = replayChildTransactionForCloudSettlement(
                            tx = domainTx,
                            child = remoteChild,
                            settings = remoteSettings,
                            rewardsById = rewardsById,
                            nowMs = nowMs,
                            includeParentMatchBonus = true,
                            explicitScreenTimeMinutes = domainTx.screenTimeMinutes.takeIf { it > 0L }
                        )

                        tr.set(
                            settlementRef,
                            buildChildTxSettlementMap(
                                txId = domainTx.id,
                                childId = domainTx.childId,
                                settledByUid = uid,
                                outcome = result.outcome
                            )
                        )
                        if (result.outcome == ChildTxSettlementOutcome.APPLIED) {
                            tr.set(
                                childRef,
                                result.updatedChild.toSettlementUpdateMap(),
                                SetOptions.merge()
                            )
                            if (result.settingsChanged) {
                                tr.set(
                                    hhRef,
                                    mapOf(
                                        "sharedGoalSavedPence" to result.updatedSettings.sharedGoalSavedPence.coerceIn(0L, 10_000_000L),
                                        "updatedAtEpochMs" to nowMs,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    ),
                                    SetOptions.merge()
                                )
                            }
                            result.parentMatchBonusTx?.let { matchTx ->
                                tr.set(
                                    hhRef.collection("transactions").document(matchTx.id),
                                    matchTx.toAppendOnlyFirestoreMap(uid)
                                )
                            }
                        } else {
                            tr.update(txRef, mapOf("status" to TransactionStatus.REFUNDED.name))
                        }
                        result
                    }.await()
                }
                remoteSettledChildTxIds.add(fsTx.id)
                if (settledResult != null) {
                    remoteDocUpdatedAt["children/${settledResult.updatedChild.id}"] = settledResult.updatedChild.updatedAtEpochMs
                    if (settledResult.settingsChanged) {
                        remoteHouseholdUpdatedAtEpochMs = maxOf(
                            remoteHouseholdUpdatedAtEpochMs,
                            settledResult.updatedSettings.updatedAtEpochMs
                        )
                    }
                    withRemoteApply {
                        database.withTransaction {
                            val existingChild = dao.getChildById(settledResult.updatedChild.id)?.toDomain()
                            val childToPersist = if (existingChild != null) {
                                existingChild.copy(
                                    balancePence = settledResult.updatedChild.balancePence,
                                    pointsBalance = settledResult.updatedChild.pointsBalance,
                                    savedGoalPence = settledResult.updatedChild.savedGoalPence,
                                    giveBalancePence = settledResult.updatedChild.giveBalancePence,
                                    totalDonatedPence = settledResult.updatedChild.totalDonatedPence,
                                    screenTimeBankMinutes = settledResult.updatedChild.screenTimeBankMinutes,
                                    updatedAtEpochMs = settledResult.updatedChild.updatedAtEpochMs
                                )
                            } else {
                                settledResult.updatedChild
                            }
                            dao.upsertChild(childToPersist.toEntity())
                            if (settledResult.settingsChanged) {
                                val currentSettings = dao.getSettings()?.toDomain()
                                if (currentSettings != null) {
                                    dao.upsertSettings(
                                        currentSettings.copy(
                                            sharedGoalSavedPence = settledResult.updatedSettings.sharedGoalSavedPence,
                                            updatedAtEpochMs = settledResult.updatedSettings.updatedAtEpochMs
                                        ).toEntity()
                                    )
                                }
                            }
                            settledResult.parentMatchBonusTx?.let { matchTx ->
                                dao.upsertTransaction(matchTx.toEntity())
                            }
                            if (settledResult.outcome == ChildTxSettlementOutcome.DECLINED) {
                                dao.upsertTransaction(settledResult.reconciledTx.toEntity())
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isAlreadyExistsError(e)) {
                    remoteSettledChildTxIds.add(fsTx.id)
                } else {
                    handleFirestoreError(e, OperationType.WRITE, "${hhRef.path}/childTxSettlements/${fsTx.id}")
                    if (firstFailure == null) firstFailure = e
                }
            } finally {
                inFlightSettlementTxIds.remove(fsTx.id)
            }
        }
        return if (firstFailure == null) Result.success(Unit) else Result.failure(firstFailure!!)
    }

    suspend fun pushAppendOnlyTransaction(tx: WalletTransaction, uidOverride: String? = null, hidOverride: String? = null): Result<Boolean> {
        val uid = uidOverride ?: currentUid() ?: return Result.success(false)
        val hid = hidOverride ?: activeHouseholdId.takeIf { it.isNotBlank() } ?: return Result.success(false)
        val txRef = db.collection("households").document(hid).collection("transactions").document(tx.id)
        return try {
            val mutated = syncTransactionWithCloud(
                tx = tx,
                activeRole = activeRole,
                fetchRemoteStatusOrNull = {
                    val existing = txRef.get().await()
                    if (existing.exists()) existing.getString("status").orEmpty() else null
                },
                createRemote = {
                    txRef.set(tx.toAppendOnlyFirestoreMap(uid)).await()
                },
                updateRemoteStatus = { nextStatus ->
                    txRef.update("status", nextStatus).await()
                }
            )
            Result.success(mutated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isDuplicateRace = when {
                isAlreadyExistsError(e) -> true
                isPermissionDeniedError(e) -> runCatching { txRef.get().await().exists() }.getOrDefault(false)
                else -> false
            }
            if (isDuplicateRace) {
                // Concurrent parent approval won the race on deterministic ID
                Result.success(false)
            } else {
                handleFirestoreError(e, OperationType.CREATE, txRef.path)
                val friendly = mapFriendlyCloudSyncError(e, "Could not sync a wallet transaction.")
                _sessionState.update {
                    it.copy(
                        syncStatus = CloudSyncStatus.ERROR,
                        statusMessage = friendly
                    )
                }
                Result.failure(IllegalStateException(friendly, e))
            }
        }
    }

    /**
     * Uploads a compressed Before/After Parent Audit thumbnail so linked child devices
     * can view the exact timestamped evidence without full-resolution cloud storage bloat.
     */
    suspend fun uploadAuditPhotoThumbnail(record: AuditPhotoSyncRecord): Result<Unit> {
        val hid = activeHouseholdId.takeIf { it.isNotBlank() }
            ?: return Result.success(Unit)
        if (activeRole != "parent") {
            return Result.failure(IllegalStateException("Only a parent device can upload audit evidence."))
        }
        val safePhotoId = record.photoId.trim().take(128)
        if (safePhotoId.isBlank() || record.jpegBase64.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing audit thumbnail data."))
        }
        return try {
            val docRef = db.collection("households").document(hid)
                .collection("auditPhotos").document(safePhotoId)
            docRef.set(record.copy(photoId = safePhotoId).toFirestoreMap()).await()
            remoteAuditPhotoIds.add(safePhotoId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "households/$hid/auditPhotos/$safePhotoId")
            Result.failure(IllegalStateException(mapFriendlyCloudSyncError(e, "Could not sync audit photo."), e))
        }
    }

    /**
     * Registers or updates this device's FCM token under `/households/{hid}/pushTokens/{deviceId}`
     * for server-side Cloud Function parent completion push delivery.
     */
    suspend fun registerPushToken(
        deviceId: String,
        fcmToken: String,
        approvalAlertsEnabled: Boolean
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.success(Unit)
        val hid = activeHouseholdId.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val role = activeRole.takeIf { it == "parent" || it == "child" } ?: return Result.success(Unit)
        val safeDeviceId = deviceId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        if (safeDeviceId.isBlank() || fcmToken.isBlank()) return Result.success(Unit)
        return try {
            val ref = db.collection("households").document(hid)
                .collection("pushTokens").document(safeDeviceId)
            ref.set(
                mapOf(
                    "uid" to uid,
                    "role" to role,
                    "platform" to "android",
                    "fcmToken" to fcmToken.take(4096),
                    "approvalAlertsEnabled" to approvalAlertsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "households/$hid/pushTokens/$safeDeviceId")
            Result.failure(e)
        }
    }

    private fun saveCachedHousehold(
        hid: String,
        role: String,
        linkedChildId: String,
        isOwner: Boolean
    ) {
        prefs.edit()
            .putString(KEY_HOUSEHOLD_ID, hid)
            .putString(KEY_EVER_LINKED_HOUSEHOLD_ID, hid)
            .putString(KEY_ROLE, role)
            .putString(KEY_LINKED_CHILD_ID, linkedChildId)
            .putBoolean(KEY_OWNER_FLAG, isOwner)
            .apply()
        _sessionState.update {
            it.copy(
                hasPreviousCloudLink = true,
                wasHouseholdOwnerBeforeSignOut = isOwner
            )
        }
    }

    private suspend fun verifyAndHandlePossibleRevocation(hid: String, role: String) {
        if (tearingDownHousehold) return
        val uid = currentUid() ?: return
        if (hid.isBlank()) return
        val wasChild = role == "child" || prefs.getString(KEY_ROLE, "") == "child"
        try {
            val memberSnap = db.collection("households").document(hid)
                .collection("members").document(uid)
                .get(Source.SERVER)
                .await()
            if (!memberSnap.exists()) {
                handleRemoteRevocation(uid = uid, wasChild = wasChild)
                return
            }
            val hhSnap = db.collection("households").document(hid).get(Source.SERVER).await()
            if (!hhSnap.exists()) {
                handleRemoteRevocation(uid = uid, wasChild = wasChild)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isPermissionDeniedError(e)) {
                handleRemoteRevocation(uid = uid, wasChild = wasChild)
            }
        }
    }

    private suspend fun handleRemoteRevocation(uid: String, wasChild: Boolean) {
        if (tearingDownHousehold) return
        stopListeners()
        clearCachedHousehold()
        clearEverLinkedHousehold()
        runCatching { db.collection("users").document(uid).delete().await() }
        _sessionState.update {
            it.copy(
                householdId = "",
                householdName = "",
                role = "parent",
                linkedChildId = "",
                isHouseholdOwner = false,
                memberCount = 0,
                members = emptyList(),
                activeInvite = null,
                isBusy = false,
                migrationProgress = null,
                syncStatus = if (wasChild) CloudSyncStatus.DISCONNECTED else CloudSyncStatus.LOCAL_ONLY,
                statusMessage = if (wasChild) {
                    "This household was reset or this device's access was removed by a parent."
                } else {
                    "This account is no longer linked to that household."
                }
            )
        }
    }

    private fun handleListenerError(error: Exception, path: String) {
        if (tearingDownHousehold || currentUid() == null) return
        handleFirestoreError(error, OperationType.LIST, path)
        if (isPermissionDeniedError(error)) {
            val hid = activeHouseholdId
            val role = activeRole
            scope.launch { verifyAndHandlePossibleRevocation(hid, role) }
            return
        }
        _sessionState.update {
            it.copy(
                syncStatus = CloudSyncStatus.OFFLINE_QUEUED,
                statusMessage = "Waiting for connection…"
            )
        }
    }

    private fun updateSyncMetadata(isPending: Boolean, isOffline: Boolean, familyName: String?) {
        _sessionState.update { cur ->
            val unresolvedError = lastPushErrorMessage
            val nextStatus = when {
                isPending -> CloudSyncStatus.OFFLINE_QUEUED
                isOffline -> CloudSyncStatus.OFFLINE_QUEUED
                unresolvedError != null -> CloudSyncStatus.ERROR
                else -> CloudSyncStatus.SYNCED
            }
            cur.copy(
                householdName = familyName?.takeIf { it.isNotBlank() } ?: cur.householdName,
                syncStatus = nextStatus,
                statusMessage = if (nextStatus == CloudSyncStatus.ERROR) unresolvedError else cur.statusMessage,
                lastSyncedEpochMs = if (!isOffline && !isPending && unresolvedError == null) {
                    System.currentTimeMillis()
                } else {
                    cur.lastSyncedEpochMs
                }
            )
        }
    }

    private suspend fun applyHouseholdDocToRoom(
        snap: DocumentSnapshot,
        est: DocumentSnapshot.ServerTimestampBehavior
    ): Boolean {
        val isChild = isPersistedChildRole()
        val existingRow = dao.getSettings()
        val hadLocalRow = existingRow != null
        val existing = existingRow?.toDomain() ?: FamilySettings(onboarded = true, parentPin = "")
        val previousRemoteTs = remoteHouseholdUpdatedAtEpochMs
        val lastSyncMs = getLastCloudSyncEpochMs()
        val remoteUpdatedAtMs = snap.getLong("updatedAtEpochMs")
            ?: (snap.getTimestamp("updatedAt", est)?.toDate()?.time ?: 0L)

        if (
            shouldPreserveLocalHouseholdSettings(
                isChildDevice = isChild,
                hasLocalSettingsRow = hadLocalRow,
                localSettings = existing,
                remoteUpdatedAtEpochMs = remoteUpdatedAtMs,
                lastKnownRemoteUpdatedAtEpochMs = previousRemoteTs,
                lastCloudSyncEpochMs = lastSyncMs
            )
        ) {
            remoteHouseholdUpdatedAtEpochMs = remoteUpdatedAtMs
            householdDocLoaded = true
            refreshInitialCoreSyncReady()
            return true
        }

        @Suppress("UNCHECKED_CAST")
        val customInset = (snap.get("customInsetDates") as? List<*>)?.mapNotNull { it as? String } ?: existing.customInsetDates
        val resolvedUpdatedAtMs = remoteUpdatedAtMs.takeIf { it > 0L } ?: existing.updatedAtEpochMs
        val merged = existing.copy(
            familyName = snap.getString("familyName") ?: existing.familyName,
            currencySymbol = snap.getString("currencySymbol") ?: existing.currencySymbol,
            pointsPerPound = snap.getLong("pointsPerPound") ?: existing.pointsPerPound,
            weeklyBudgetPence = snap.getLong("weeklyBudgetPence") ?: existing.weeklyBudgetPence,
            standardsUnlockDays = snap.getLong("standardsUnlockDays") ?: existing.standardsUnlockDays,
            payoutSchedule = snap.getString("payoutSchedule") ?: existing.payoutSchedule,
            lastDailyResetDate = snap.getString("lastDailyResetDate") ?: existing.lastDailyResetDate,
            lastWeeklyResetKey = snap.getString("lastWeeklyResetKey") ?: existing.lastWeeklyResetKey,
            lastInterestWeekKey = snap.getString("lastInterestWeekKey") ?: existing.lastInterestWeekKey,
            lastAllowanceWeekKey = snap.getString("lastAllowanceWeekKey") ?: existing.lastAllowanceWeekKey,
            lastAutoPaydayPeriodKey = snap.getString("lastAutoPaydayPeriodKey") ?: existing.lastAutoPaydayPeriodKey,
            schoolCalendarRegionId = snap.getString("schoolCalendarRegionId") ?: existing.schoolCalendarRegionId,
            customInsetDates = customInset,
            spendSplitPct = (snap.getLong("spendSplitPct") ?: existing.spendSplitPct.toLong()).toInt(),
            saveSplitPct = (snap.getLong("saveSplitPct") ?: existing.saveSplitPct.toLong()).toInt(),
            giveSplitPct = (snap.getLong("giveSplitPct") ?: existing.giveSplitPct.toLong()).toInt(),
            savingsInterestRateBps = (snap.getLong("savingsInterestRateBps") ?: existing.savingsInterestRateBps.toLong()).toInt(),
            parentMatchPercent = (snap.getLong("parentMatchPercent") ?: existing.parentMatchPercent.toLong()).toInt(),
            sharedGoalTitle = snap.getString("sharedGoalTitle") ?: existing.sharedGoalTitle,
            sharedGoalTargetPence = snap.getLong("sharedGoalTargetPence") ?: existing.sharedGoalTargetPence,
            sharedGoalSavedPence = snap.getLong("sharedGoalSavedPence") ?: existing.sharedGoalSavedPence,
            sharedGoalActive = snap.getBoolean("sharedGoalActive") ?: existing.sharedGoalActive,
            sharedGoalResetEpochMs = snap.getLong("sharedGoalResetEpochMs") ?: existing.sharedGoalResetEpochMs,
            allowanceEnabled = snap.getBoolean("allowanceEnabled") ?: existing.allowanceEnabled,
            weeklyAllowancePence = snap.getLong("weeklyAllowancePence") ?: existing.weeklyAllowancePence,
            allowanceRequiresStandards = snap.getBoolean("allowanceRequiresStandards") ?: existing.allowanceRequiresStandards,
            streakBonusPence = snap.getLong("streakBonusPence") ?: existing.streakBonusPence,
            completedPaydaysCount = (snap.getLong("completedPaydaysCount") ?: existing.completedPaydaysCount.toLong()).toInt(),
            autoPaydayEnabled = snap.getBoolean("autoPaydayEnabled") ?: existing.autoPaydayEnabled,
            autoPaydayDayOfWeek = (snap.getLong("autoPaydayDayOfWeek") ?: existing.autoPaydayDayOfWeek.toLong()).toInt(),
            autoPaydayHour = (snap.getLong("autoPaydayHour") ?: existing.autoPaydayHour.toLong()).toInt(),
            onboarded = true,
            updatedAtEpochMs = resolvedUpdatedAtMs
        )
        val updated = if (isChild) {
            merged.copy(
                deviceRole = DeviceRole.LINKED_CHILD.name,
                parentPin = "",
                pinHash = "",
                pinSalt = "",
                recoveryCodeHash = "",
                recoveryCodeSalt = "",
                biometricUnlockEnabled = false
            )
        } else {
            merged.copy(
                deviceRole = DeviceRole.PARENT_HUB.name,
                createdAtEpochMs = snap.createdMs(est, existing.createdAtEpochMs.takeIf { it > 0L })
            )
        }
        remoteHouseholdUpdatedAtEpochMs = updated.updatedAtEpochMs
        householdDocLoaded = true
        refreshInitialCoreSyncReady()
        if (!hadLocalRow || updated != existing) {
            withRemoteApply {
                dao.upsertSettings(updated.toEntity())
            }
        }
        return false
    }

    // --- Safe DocumentSnapshot -> Domain Mappers ---

    private fun DocumentSnapshot.strList(key: String): List<String> =
        (get(key) as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    private fun DocumentSnapshot.tsMs(est: DocumentSnapshot.ServerTimestampBehavior): Long =
        getLong("updatedAtEpochMs")
            ?: getTimestamp("updatedAt", est)?.toDate()?.time
            ?: getTimestamp("createdAt", est)?.toDate()?.time
            ?: 0L

    private fun DocumentSnapshot.createdMs(
        est: DocumentSnapshot.ServerTimestampBehavior,
        fallbackMs: Long? = null
    ): Long =
        getLong("createdAtEpochMs")
            ?: getTimestamp("createdAt", est)?.toDate()?.time
            ?: fallbackMs
            ?: tsMs(est)

    private fun DocumentSnapshot.toChildProfile(est: DocumentSnapshot.ServerTimestampBehavior): ChildProfile =
        ChildProfile(
            id = id,
            name = getString("name").orEmpty(),
            initial = getString("initial").orEmpty(),
            avatarColorHex = getString("avatarColorHex") ?: "#4F46E5",
            balancePence = getLong("balancePence") ?: 0L,
            pointsBalance = getLong("pointsBalance") ?: 0L,
            weeklyEarnedPence = getLong("weeklyEarnedPence") ?: 0L,
            savedGoalPence = getLong("savedGoalPence") ?: 0L,
            savingsGoalName = getString("savingsGoalName").orEmpty(),
            savingsGoalTargetPence = getLong("savingsGoalTargetPence") ?: 2000L,
            personalBestPence = getLong("personalBestPence") ?: 0L,
            currentStreakDays = getLong("currentStreakDays") ?: 0L,
            excellentCount = getLong("excellentCount") ?: 0L,
            excusedToday = getBoolean("excusedToday") ?: false,
            weekCompletedDays = strList("weekCompletedDays"),
            completedDateKeys = strList("completedDateKeys"),
            giveBalancePence = getLong("giveBalancePence") ?: 0L,
            ageMode = getString("ageMode") ?: "EARNER",
            totalInterestEarnedPence = getLong("totalInterestEarnedPence") ?: 0L,
            totalDonatedPence = getLong("totalDonatedPence") ?: 0L,
            earnedBadgeIds = strList("earnedBadgeIds"),
            screenTimeBankMinutes = getLong("screenTimeBankMinutes") ?: 0L,
            activeScreenSessionLabel = getString("activeScreenSessionLabel").orEmpty(),
            activeScreenSessionTotalSeconds = getLong("activeScreenSessionTotalSeconds") ?: 0L,
            activeScreenSessionRemainingSeconds = getLong("activeScreenSessionRemainingSeconds") ?: 0L,
            activeScreenSessionStartedEpochMs = getLong("activeScreenSessionStartedEpochMs") ?: 0L,
            advanceOwedPence = getLong("advanceOwedPence") ?: 0L,
            advanceWeeklyRepayPence = getLong("advanceWeeklyRepayPence") ?: 0L,
            allowancePaused = getBoolean("allowancePaused") ?: false,
            allowancePauseReason = getString("allowancePauseReason").orEmpty(),
            sickFreezeUntilIsoDate = getString("sickFreezeUntilIsoDate").orEmpty(),
            excusedDateKeys = strList("excusedDateKeys"),
            groundedUntilEpochMs = getLong("groundedUntilEpochMs") ?: 0L,
            groundedReason = getString("groundedReason").orEmpty(),
            groundedLockRewards = getBoolean("groundedLockRewards") ?: true,
            groundedLockScreenTime = getBoolean("groundedLockScreenTime") ?: true,
            customWeeklyAllowancePence = getLong("customWeeklyAllowancePence") ?: -1L,
            morningStartMinute = (getLong("morningStartMinute") ?: -1L).toInt(),
            afterSchoolStartMinute = (getLong("afterSchoolStartMinute") ?: -1L).toInt(),
            eveningStartMinute = (getLong("eveningStartMinute") ?: -1L).toInt(),
            auditBlockedDateKey = getString("auditBlockedDateKey").orEmpty(),
            auditBlockedReason = getString("auditBlockedReason").orEmpty(),
            auditBlockedItemId = getString("auditBlockedItemId").orEmpty(),
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toDailyStandard(est: DocumentSnapshot.ServerTimestampBehavior): DailyStandard =
        DailyStandard(
            id = id,
            childId = getString("childId").orEmpty(),
            title = getString("title").orEmpty(),
            description = getString("description").orEmpty(),
            period = getString("period") ?: "MORNING",
            steps = strList("steps"),
            schoolOnly = getBoolean("schoolOnly") ?: false,
            sharedTeam = getBoolean("sharedTeam") ?: false,
            inProgressToday = getBoolean("inProgressToday") ?: false,
            completedToday = getBoolean("completedToday") ?: false,
            verifiedByParent = getBoolean("verifiedByParent") ?: false,
            flaggedNote = getString("flaggedNote").orEmpty(),
            rewardPence = getLong("rewardPence") ?: 50L,
            sortOrder = getLong("sortOrder") ?: 0L,
            activeDaysMask = (getLong("activeDaysMask") ?: 127L).toInt(),
            requiresPhotoProof = getBoolean("requiresPhotoProof") ?: false,
            auditStatus = getString("auditStatus") ?: AuditStatus.NONE.name,
            auditNote = getString("auditNote").orEmpty(),
            auditBeforeCapturedAtMs = getLong("auditBeforeCapturedAtMs") ?: 0L,
            auditAfterCapturedAtMs = getLong("auditAfterCapturedAtMs") ?: 0L,
            auditLoggedAtMs = getLong("auditLoggedAtMs") ?: 0L,
            auditDateKey = getString("auditDateKey").orEmpty(),
            auditPrevCompleted = getBoolean("auditPrevCompleted") ?: false,
            auditBeforeThumbId = getString("auditBeforeThumbId").orEmpty(),
            auditAfterThumbId = getString("auditAfterThumbId").orEmpty(),
            progressDateKey = getString("progressDateKey").orEmpty(),
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toChoreJob(est: DocumentSnapshot.ServerTimestampBehavior): ChoreJob =
        ChoreJob(
            id = id,
            title = getString("title").orEmpty(),
            description = getString("description").orEmpty(),
            category = getString("category") ?: "HOUSEHOLD",
            rewardPence = getLong("rewardPence") ?: 0L,
            rewardPoints = getLong("rewardPoints") ?: 0L,
            rewardType = getString("rewardType") ?: "MONEY",
            durationMins = getLong("durationMins") ?: 15L,
            capLabel = getString("capLabel") ?: "Daily cap: 1x",
            scheduleType = getString("scheduleType") ?: "ONE_TIME",
            dueDateEpochMs = getLong("dueDateEpochMs") ?: 0L,
            assignedChildId = getString("assignedChildId").orEmpty(),
            claimedByChildId = getString("claimedByChildId").orEmpty(),
            status = getString("status") ?: "AVAILABLE",
            steps = strList("steps"),
            cooldownHours = getLong("cooldownHours") ?: 0L,
            cooldownUntilEpochMs = getLong("cooldownUntilEpochMs") ?: 0L,
            lastApprovedBy = getString("lastApprovedBy").orEmpty(),
            rejectedReason = getString("rejectedReason").orEmpty(),
            hasBeforePhoto = getBoolean("hasBeforePhoto") ?: false,
            hasAfterPhoto = getBoolean("hasAfterPhoto") ?: false,
            qualityBonusAwarded = getBoolean("qualityBonusAwarded") ?: false,
            timerStartedEpochMs = getLong("timerStartedEpochMs") ?: 0L,
            timerRemainingSeconds = getLong("timerRemainingSeconds") ?: 0L,
            rotationChildIds = strList("rotationChildIds"),
            rotationCursor = (getLong("rotationCursor") ?: 0L).toInt(),
            screenTimeMinutes = getLong("screenTimeMinutes") ?: 0L,
            isKidProposal = getBoolean("kidProposal") ?: false,
            proposedByChildId = getString("proposedByChildId").orEmpty(),
            activeDaysMask = (getLong("activeDaysMask") ?: 127L).toInt(),
            requiresPhotoProof = getBoolean("requiresPhotoProof") ?: false,
            auditStatus = getString("auditStatus") ?: AuditStatus.NONE.name,
            auditNote = getString("auditNote").orEmpty(),
            auditBeforeCapturedAtMs = getLong("auditBeforeCapturedAtMs") ?: 0L,
            auditAfterCapturedAtMs = getLong("auditAfterCapturedAtMs") ?: 0L,
            auditLoggedAtMs = getLong("auditLoggedAtMs") ?: 0L,
            auditDateKey = getString("auditDateKey").orEmpty(),
            auditPrevStatus = getString("auditPrevStatus").orEmpty(),
            auditBeforeThumbId = getString("auditBeforeThumbId").orEmpty(),
            auditAfterThumbId = getString("auditAfterThumbId").orEmpty(),
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toRewardItem(est: DocumentSnapshot.ServerTimestampBehavior): RewardItem =
        RewardItem(
            id = id,
            title = getString("title").orEmpty(),
            description = getString("description").orEmpty(),
            category = getString("category") ?: "SCREEN_TIME",
            costPence = getLong("costPence") ?: 0L,
            costPoints = getLong("costPoints") ?: 0L,
            iconKey = getString("iconKey") ?: "tv",
            active = getBoolean("active") ?: true,
            screenTimeMinutes = getLong("screenTimeMinutes") ?: 0L,
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toSpotCheckItem(est: DocumentSnapshot.ServerTimestampBehavior): SpotCheckItem =
        SpotCheckItem(
            id = id,
            childId = getString("childId").orEmpty(),
            childName = getString("childName").orEmpty(),
            room = getString("room") ?: "Bedroom",
            status = getString("status") ?: "REQUESTED",
            note = getString("note").orEmpty(),
            photoCount = getLong("photoCount") ?: 0L,
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toIssueLogItem(est: DocumentSnapshot.ServerTimestampBehavior): IssueLogItem =
        IssueLogItem(
            id = id,
            childId = getString("childId").orEmpty(),
            childName = getString("childName").orEmpty(),
            title = getString("title").orEmpty(),
            notes = getString("notes").orEmpty(),
            deductionPence = getLong("deductionPence") ?: 0L,
            appealStatus = getString("appealStatus") ?: "NONE",
            appealNote = getString("appealNote").orEmpty(),
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toBehaviorPreset(est: DocumentSnapshot.ServerTimestampBehavior): BehaviorPreset =
        BehaviorPreset(
            id = id,
            label = getString("label").orEmpty(),
            amountPence = getLong("amountPence") ?: 50L,
            positive = getBoolean("positive") ?: true,
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toBehaviorNotice(est: DocumentSnapshot.ServerTimestampBehavior): BehaviorNotice =
        BehaviorNotice(
            id = id,
            childId = getString("childId").orEmpty(),
            label = getString("label").orEmpty(),
            amountPence = getLong("amountPence") ?: 0L,
            dismissed = getBoolean("dismissed") ?: false,
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toWishListItem(est: DocumentSnapshot.ServerTimestampBehavior): WishListItem =
        WishListItem(
            id = id,
            childId = getString("childId").orEmpty(),
            title = getString("title").orEmpty(),
            targetPence = getLong("targetPence") ?: 0L,
            category = getString("category") ?: "TOYS_GAMES",
            notes = getString("notes").orEmpty(),
            priority = (getLong("priority") ?: 1L).toInt(),
            hasPhoto = getBoolean("hasPhoto") ?: false,
            purchased = getBoolean("purchased") ?: false,
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )

    private fun DocumentSnapshot.toPerkProposal(est: DocumentSnapshot.ServerTimestampBehavior): PerkProposal =
        PerkProposal(
            id = id,
            childId = getString("childId").orEmpty(),
            childName = getString("childName").orEmpty(),
            title = getString("title").orEmpty(),
            note = getString("note").orEmpty(),
            suggestedCostPence = getLong("suggestedCostPence") ?: 0L,
            status = getString("status") ?: "PENDING",
            category = getString("category") ?: "TREATS",
            createdAtEpochMs = createdMs(est),
            updatedAtEpochMs = tsMs(est)
        )
}

internal data class MigrationChunkWrite(
    val collection: String,
    val docId: String,
    val payload: Map<String, Any>,
    val merge: Boolean
)

internal suspend fun executePendingSafeMigration(
    prefs: SharedPreferences,
    uid: String,
    snapshot: VaultSnapshot,
    commitTimeoutMs: Long = CloudHouseholdSyncEngine.COMMIT_TIMEOUT_MS,
    chunkSize: Int = CloudHouseholdSyncEngine.BATCH_CHUNK_SIZE,
    idGenerator: () -> String = { "hh_${UUID.randomUUID().toString().replace("-", "").take(16)}" },
    onProgress: (String) -> Unit = {},
    checkRootExists: suspend (householdId: String) -> Boolean,
    createRootHouseholdAndMember: suspend (householdId: String) -> Unit,
    mergeExistingHouseholdSettings: suspend (householdId: String) -> Unit,
    writeParentPrivateIfNeeded: suspend (householdId: String) -> Unit,
    fetchExistingDocIds: suspend (householdId: String, collection: String) -> Set<String>,
    commitChunk: suspend (householdId: String, chunk: List<MigrationChunkWrite>) -> Unit,
    writeUserPointer: suspend (householdId: String) -> Unit
): String {
    val savedHid = prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_HOUSEHOLD_ID, "").orEmpty()
    val savedUid = prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_UID, "").orEmpty()
    val isResuming = savedHid.isNotBlank() && savedUid == uid
    val householdId = if (isResuming) savedHid else idGenerator()

    // Persist pending householdId before creating/uploading anything so retry reuses the same ID
    prefs.edit()
        .putString(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_HOUSEHOLD_ID, householdId)
        .putString(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_UID, uid)
        .commit()

    onProgress("Creating Cloud Sync household…")
    val rootAlreadyExists = if (isResuming) {
        withTimeout(commitTimeoutMs) { checkRootExists(householdId) }
    } else {
        false
    }
    if (!rootAlreadyExists) {
        withTimeout(commitTimeoutMs) { createRootHouseholdAndMember(householdId) }
    } else {
        withTimeout(commitTimeoutMs) { mergeExistingHouseholdSettings(householdId) }
    }

    if (snapshot.settings.hasHashedPin || snapshot.settings.hasRecoveryCode) {
        withTimeout(commitTimeoutMs) { writeParentPrivateIfNeeded(householdId) }
    }

    val existingIdsByCollection: Map<String, Set<String>> = if (rootAlreadyExists) {
        CloudHouseholdSyncEngine.MIGRATION_SUBCOLLECTIONS.associateWith { col ->
            withTimeout(commitTimeoutMs) { fetchExistingDocIds(householdId, col) }
        }
    } else {
        emptyMap()
    }
    fun existing(col: String): Set<String> = existingIdsByCollection[col].orEmpty()

    val pendingOps = mutableListOf<MigrationChunkWrite>()
    snapshot.children.forEach { c ->
        val exists = c.id in existing("children")
        pendingOps += MigrationChunkWrite("children", c.id, c.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.standards.forEach { s ->
        val exists = s.id in existing("standards")
        pendingOps += MigrationChunkWrite("standards", s.id, s.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.chores.forEach { j ->
        val exists = j.id in existing("chores")
        pendingOps += MigrationChunkWrite("chores", j.id, j.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.rewards.forEach { r ->
        val exists = r.id in existing("rewards")
        pendingOps += MigrationChunkWrite("rewards", r.id, r.toFirestoreMap(!exists), merge = exists)
    }
    val existingTxIds = existing("transactions")
    snapshot.transactions.forEach { t ->
        if (t.id !in existingTxIds) {
            pendingOps += MigrationChunkWrite("transactions", t.id, t.toAppendOnlyFirestoreMap(uid), merge = false)
        }
    }
    snapshot.spotChecks.forEach { s ->
        val exists = s.id in existing("spotChecks")
        pendingOps += MigrationChunkWrite("spotChecks", s.id, s.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.issues.forEach { i ->
        val exists = i.id in existing("issues")
        pendingOps += MigrationChunkWrite("issues", i.id, i.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.behaviorPresets.forEach { p ->
        val exists = p.id in existing("behaviorPresets")
        pendingOps += MigrationChunkWrite("behaviorPresets", p.id, p.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.notices.forEach { n ->
        val exists = n.id in existing("notices")
        pendingOps += MigrationChunkWrite("notices", n.id, n.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.wishItems.forEach { w ->
        val exists = w.id in existing("wishItems")
        pendingOps += MigrationChunkWrite("wishItems", w.id, w.toFirestoreMap(!exists), merge = exists)
    }
    snapshot.perkProposals.forEach { p ->
        val exists = p.id in existing("perkProposals")
        pendingOps += MigrationChunkWrite("perkProposals", p.id, p.toFirestoreMap(!exists), merge = exists)
    }

    val chunks = pendingOps.chunked(chunkSize)
    chunks.forEachIndexed { idx, chunk ->
        onProgress("Uploading household data (${idx + 1}/${chunks.size})…")
        withTimeout(commitTimeoutMs) { commitChunk(householdId, chunk) }
    }

    // Write users/{uid} pointer ONLY after all chunks have committed
    onProgress("Finalising Cloud Sync link…")
    withTimeout(commitTimeoutMs) { writeUserPointer(householdId) }

    // Clear pending migration ID ONLY after users/{uid} commits
    prefs.edit()
        .remove(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_HOUSEHOLD_ID)
        .remove(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_UID)
        .commit()

    return householdId
}

internal suspend fun <T> executePendingSafeOwnerDeletion(
    prefs: SharedPreferences,
    hid: String,
    commitTimeoutMs: Long = CloudHouseholdSyncEngine.COMMIT_TIMEOUT_MS,
    chunkSize: Int = CloudHouseholdSyncEngine.BATCH_CHUNK_SIZE,
    onProgress: (String) -> Unit = {},
    fetchOtherMemberRefs: suspend () -> List<T>,
    fetchDataRefsToDelete: suspend () -> List<T>,
    commitDeleteChunk: suspend (List<T>) -> Unit,
    commitFinalHouseholdDelete: suspend () -> Unit,
    onRestoreListeners: () -> Unit,
    onClearCompletedState: () -> Unit,
    onErrorLogged: (Exception) -> Unit = {},
    isPermissionDenied: (Exception) -> Boolean = { false }
): Result<CloudResetOutcome> {
    val alreadyPending = prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, "") == hid
    prefs.edit().putString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, hid).commit()
    var anyChunkCommitted = alreadyPending

    return try {
        // 1. Revoke all other members (co-parents & linked children) FIRST before deleting data chunks
        onProgress("Revoking linked devices from Cloud Sync…")
        val otherMembers = withTimeout(commitTimeoutMs) { fetchOtherMemberRefs() }
        val memberChunks = otherMembers.chunked(chunkSize)
        memberChunks.forEachIndexed { idx, chunk ->
            onProgress("Revoking linked devices (${idx + 1}/${memberChunks.size})…")
            withTimeout(commitTimeoutMs) { commitDeleteChunk(chunk) }
            anyChunkCommitted = true
        }

        // 2. Delete invites & subcollection data chunks
        onProgress("Removing Cloud Sync invites and household records…")
        val dataRefs = withTimeout(commitTimeoutMs) { fetchDataRefsToDelete() }
        val dataChunks = dataRefs.chunked(chunkSize)
        dataChunks.forEachIndexed { idx, chunk ->
            onProgress("Deleting Cloud Sync data (${idx + 1}/${dataChunks.size})…")
            withTimeout(commitTimeoutMs) { commitDeleteChunk(chunk) }
            anyChunkCommitted = true
        }

        // 3. Delete household root, owner member, and user pointer
        onProgress("Finalising Cloud Sync household deletion…")
        withTimeout(commitTimeoutMs) { commitFinalHouseholdDelete() }
        anyChunkCommitted = true

        // 4. Clear pending deletion flag ONLY after teardown completes
        prefs.edit().remove(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID).commit()
        onClearCompletedState()
        Result.success(CloudResetOutcome.DELETED_CLOUD_HOUSEHOLD)
    } catch (e: TimeoutCancellationException) {
        onErrorLogged(e)
        // Outcome unknown: do NOT restart listeners and keep pending deletion flag for clean retry
        Result.failure(
            IllegalStateException(
                "Cloud Sync timed out while removing household data. The remote state may have partially changed—check your connection and tap Retry to finish cleanly.",
                e
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onErrorLogged(e)
        if (!anyChunkCommitted) {
            prefs.edit().remove(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID).commit()
            onRestoreListeners()
        }
        val msg = when {
            isPermissionDenied(e) ->
                "Only the household creator can delete the entire Cloud Sync household."
            anyChunkCommitted ->
                "Cloud Sync removal was interrupted partway through. Check your internet connection and tap Retry to finish removing Cloud Sync data."
            else ->
                "Could not finish removing Cloud Sync data. Check your internet connection and tap Retry—your local data has not been erased."
        }
        Result.failure(IllegalStateException(msg, e))
    }
}

internal suspend fun executePendingSafeCoParentUnlink(
    prefs: SharedPreferences,
    hid: String,
    commitTimeoutMs: Long = CloudHouseholdSyncEngine.COMMIT_TIMEOUT_MS,
    onProgress: (String) -> Unit = {},
    commitUnlinkBatch: suspend () -> Unit,
    onRestoreListeners: () -> Unit,
    onClearCompletedState: () -> Unit,
    onErrorLogged: (Exception) -> Unit = {},
    isPermissionDenied: (Exception) -> Boolean = { false }
): Result<CloudResetOutcome> {
    val alreadyPending = prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, "") == hid
    prefs.edit().putString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, hid).commit()
    return try {
        onProgress("Unlinking this co-parent device from Cloud Sync…")
        withTimeout(commitTimeoutMs) { commitUnlinkBatch() }
        prefs.edit().remove(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID).commit()
        onClearCompletedState()
        Result.success(CloudResetOutcome.UNLINKED_COPARENT_DEVICE)
    } catch (e: TimeoutCancellationException) {
        onErrorLogged(e)
        Result.failure(
            IllegalStateException(
                "Cloud Sync timed out while unlinking this device. Check your connection and tap Retry to finish cleanly.",
                e
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onErrorLogged(e)
        if (!alreadyPending) {
            prefs.edit().remove(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID).commit()
            onRestoreListeners()
        }
        val msg = if (isPermissionDenied(e)) {
            "Permission denied while unlinking from Cloud Sync. Please sign in and retry."
        } else {
            "Could not finish unlinking from Cloud Sync. Check your internet connection and tap Retry—your local data has not been erased."
        }
        Result.failure(IllegalStateException(msg, e))
    }
}

internal fun filterIncomingTransactionsWithTombstones(
    incomingTxs: List<WalletTransaction>,
    pendingTxTombstones: Map<String, Long>
): List<WalletTransaction> {
    if (incomingTxs.isEmpty() || pendingTxTombstones.isEmpty()) return incomingTxs
    return incomingTxs.filterNot { tx ->
        val deletedAt = pendingTxTombstones[tx.id] ?: return@filterNot false
        tx.updatedAtEpochMs <= deletedAt
    }
}

internal fun selectTransactionsToPush(
    transactions: List<WalletTransaction>,
    recentCreatedLimit: Int = 40,
    recentUpdatedLimit: Int = 20,
    includeAllWhenLoaded: Boolean = false
): List<WalletTransaction> {
    if (transactions.isEmpty()) return emptyList()
    if (includeAllWhenLoaded) {
        return transactions
            .sortedWith(compareBy<WalletTransaction>({ it.createdAtEpochMs }, { it.id }))
            .distinctBy { it.id }
    }
    val recentByCreated = transactions.take(recentCreatedLimit)
    val recentByUpdated = transactions.sortedByDescending { it.updatedAtEpochMs }.take(recentUpdatedLimit)
    return (recentByCreated + recentByUpdated).distinctBy { it.id }
}

internal fun shouldPushTransactionStatusUpdate(
    activeRole: String,
    remoteStatus: String,
    localStatus: String
): Boolean {
    if (activeRole != "parent") return false
    if (localStatus.isBlank() || localStatus == remoteStatus) return false
    return remoteStatus == TransactionStatus.PENDING_FULFILLMENT.name &&
        (localStatus == TransactionStatus.FULFILLED.name || localStatus == TransactionStatus.REFUNDED.name)
}

internal suspend fun syncTransactionWithCloud(
    tx: WalletTransaction,
    activeRole: String,
    fetchRemoteStatusOrNull: suspend () -> String?,
    createRemote: suspend () -> Unit,
    updateRemoteStatus: suspend (String) -> Unit
): Boolean {
    val remoteStatus = fetchRemoteStatusOrNull()
    return if (remoteStatus == null) {
        createRemote()
        true
    } else if (shouldPushTransactionStatusUpdate(activeRole, remoteStatus, tx.status)) {
        updateRemoteStatus(tx.status)
        true
    } else {
        false
    }
}

internal enum class CloudDocOpKind {
    UPSERT_MERGE,
    CREATE,
    UPDATE,
    DELETE
}

internal data class CloudDocOp(
    val collection: String,
    val docId: String,
    val kind: CloudDocOpKind,
    val payload: Map<String, Any> = emptyMap(),
    val updatedAtEpochMs: Long = 0L,
    val tombstoneKey: String? = null
)

internal fun tombstoneSyncKey(t: SyncTombstone): String =
    "${t.entityType}:${t.entityId}:${t.deletedAtEpochMs}"

internal fun tombstoneCollectionFor(entityType: String, activeRole: String): String? {
    if (activeRole == "child") {
        return if (entityType == SyncEntityType.WISH_ITEM) "wishItems" else null
    }
    if (activeRole != "parent") return null
    return when (entityType) {
        SyncEntityType.CHILD -> "children"
        SyncEntityType.STANDARD -> "standards"
        SyncEntityType.CHORE -> "chores"
        SyncEntityType.REWARD -> "rewards"
        SyncEntityType.SPOT_CHECK -> "spotChecks"
        SyncEntityType.BEHAVIOR_PRESET -> "behaviorPresets"
        SyncEntityType.WISH_ITEM -> "wishItems"
        SyncEntityType.PERK_PROPOSAL -> "perkProposals"
        else -> null // Transactions are owner-only delete and append-only in regular sync
    }
}

internal fun resolvePendingTombstoneDeletes(
    tombstones: List<SyncTombstone>,
    activeRole: String,
    syncedTombstoneKeys: Set<String>
): List<CloudDocOp> {
    if (tombstones.isEmpty()) return emptyList()
    return tombstones.mapNotNull { t ->
        if (t.entityId.isBlank()) return@mapNotNull null
        val key = tombstoneSyncKey(t)
        if (key in syncedTombstoneKeys) return@mapNotNull null
        val collection = tombstoneCollectionFor(t.entityType, activeRole) ?: return@mapNotNull null
        CloudDocOp(
            collection = collection,
            docId = t.entityId,
            kind = CloudDocOpKind.DELETE,
            tombstoneKey = key
        )
    }
}

internal data class ParentCloudPushPlan(
    val pushHouseholdSettings: Boolean,
    val pushParentPrivate: Boolean,
    val upsertOps: List<CloudDocOp>,
    val deleteOps: List<CloudDocOp>,
    val transactionsToPush: List<WalletTransaction>
) {
    val hasAnyWork: Boolean
        get() = pushHouseholdSettings ||
            pushParentPrivate ||
            upsertOps.isNotEmpty() ||
            deleteOps.isNotEmpty() ||
            transactionsToPush.isNotEmpty()
}

internal fun shouldPushHouseholdSettings(
    localUpdatedAtEpochMs: Long,
    remoteUpdatedAtEpochMs: Long,
    householdSnapshotLoaded: Boolean = true
): Boolean {
    if (!householdSnapshotLoaded) return false
    if (remoteUpdatedAtEpochMs <= 0L) return true
    return localUpdatedAtEpochMs > remoteUpdatedAtEpochMs
}

internal fun shouldPushParentPrivate(
    isOwner: Boolean,
    settings: FamilySettings,
    remoteParentPrivateSignature: String,
    parentPrivateLoaded: Boolean = true
): Boolean {
    if (!isOwner || !parentPrivateLoaded) return false
    if (!settings.hasHashedPin && !settings.hasRecoveryCode) return false
    return settings.toParentPrivateSignature() != remoteParentPrivateSignature
}

internal fun shouldPreserveLocalHouseholdSettings(
    isChildDevice: Boolean,
    hasLocalSettingsRow: Boolean,
    localSettings: FamilySettings,
    remoteUpdatedAtEpochMs: Long,
    lastKnownRemoteUpdatedAtEpochMs: Long,
    lastCloudSyncEpochMs: Long
): Boolean {
    if (isChildDevice || !hasLocalSettingsRow || !localSettings.onboarded) return false
    if (remoteUpdatedAtEpochMs <= 0L) return false
    val syncBaseline = maxOf(lastKnownRemoteUpdatedAtEpochMs, lastCloudSyncEpochMs)
    return localSettings.updatedAtEpochMs > syncBaseline &&
        localSettings.updatedAtEpochMs > remoteUpdatedAtEpochMs
}

internal fun filterParentTransactionsNeedingPush(
    candidates: List<WalletTransaction>,
    remoteTransactionsById: Map<String, FsTransaction>,
    transactionsSnapshotLoaded: Boolean = true
): List<WalletTransaction> {
    if (candidates.isEmpty() || !transactionsSnapshotLoaded) return emptyList()
    return candidates.filter { tx ->
        val remote = remoteTransactionsById[tx.id] ?: return@filter true
        shouldPushTransactionStatusUpdate(
            activeRole = "parent",
            remoteStatus = remote.status,
            localStatus = tx.status
        )
    }
}

internal fun planParentCloudPush(
    snapshot: VaultSnapshot,
    remoteIdsByCollection: Map<String, Set<String>>,
    remoteDocUpdatedAt: Map<String, Long>,
    loadedCollections: Set<String>? = null,
    serverLoadedCollections: Set<String>? = null,
    lastCloudSyncEpochMs: Long = 0L,
    remoteHouseholdUpdatedAtEpochMs: Long,
    householdDocLoaded: Boolean = true,
    isOwner: Boolean,
    remoteParentPrivateSignature: String,
    parentPrivateLoaded: Boolean = true,
    syncedTombstoneKeys: Set<String>,
    remoteTransactionsById: Map<String, FsTransaction> = emptyMap(),
    transactionsSnapshotLoaded: Boolean = true,
    includeAllTransactionsWhenLoaded: Boolean = false
): ParentCloudPushPlan {
    val pushSettings = shouldPushHouseholdSettings(
        localUpdatedAtEpochMs = snapshot.settings.updatedAtEpochMs,
        remoteUpdatedAtEpochMs = remoteHouseholdUpdatedAtEpochMs,
        householdSnapshotLoaded = householdDocLoaded
    )
    val pushPrivate = shouldPushParentPrivate(
        isOwner = isOwner,
        settings = snapshot.settings,
        remoteParentPrivateSignature = remoteParentPrivateSignature,
        parentPrivateLoaded = parentPrivateLoaded
    )
    val upsertOps = buildParentSyncOperations(
        snapshot = snapshot,
        remoteIdsByCollection = remoteIdsByCollection,
        remoteDocUpdatedAt = remoteDocUpdatedAt,
        loadedCollections = loadedCollections,
        serverLoadedCollections = serverLoadedCollections,
        lastCloudSyncEpochMs = lastCloudSyncEpochMs
    )
    val deleteOps = resolvePendingTombstoneDeletes(
        tombstones = snapshot.tombstones,
        activeRole = "parent",
        syncedTombstoneKeys = syncedTombstoneKeys
    )
    val txsToPush = filterParentTransactionsNeedingPush(
        candidates = selectTransactionsToPush(
            transactions = snapshot.transactions,
            includeAllWhenLoaded = includeAllTransactionsWhenLoaded && transactionsSnapshotLoaded
        ),
        remoteTransactionsById = remoteTransactionsById,
        transactionsSnapshotLoaded = transactionsSnapshotLoaded
    )
    return ParentCloudPushPlan(
        pushHouseholdSettings = pushSettings,
        pushParentPrivate = pushPrivate,
        upsertOps = upsertOps,
        deleteOps = deleteOps,
        transactionsToPush = txsToPush
    )
}

internal fun buildParentSyncOperations(
    snapshot: VaultSnapshot,
    remoteIdsByCollection: Map<String, Set<String>>,
    remoteDocUpdatedAt: Map<String, Long> = emptyMap(),
    loadedCollections: Set<String>? = null,
    serverLoadedCollections: Set<String>? = null,
    lastCloudSyncEpochMs: Long = 0L
): List<CloudDocOp> {
    val ops = mutableListOf<CloudDocOp>()
    fun known(col: String): Set<String> = remoteIdsByCollection[col].orEmpty()
    fun shouldPushDoc(col: String, id: String, localTs: Long): Boolean {
        if (loadedCollections != null && col !in loadedCollections) return false
        if (id !in known(col)) {
            if (serverLoadedCollections != null && col !in serverLoadedCollections && localTs <= lastCloudSyncEpochMs) {
                return false
            }
            return true
        }
        val lastRemoteTs = remoteDocUpdatedAt["$col/$id"] ?: return true
        return localTs > lastRemoteTs
    }

    snapshot.children.forEach { c ->
        if (shouldPushDoc("children", c.id, c.updatedAtEpochMs)) {
            ops += CloudDocOp("children", c.id, CloudDocOpKind.UPSERT_MERGE, c.toFirestoreMap(c.id !in known("children")), c.updatedAtEpochMs)
        }
    }
    snapshot.standards.forEach { s ->
        if (shouldPushDoc("standards", s.id, s.updatedAtEpochMs)) {
            ops += CloudDocOp("standards", s.id, CloudDocOpKind.UPSERT_MERGE, s.toFirestoreMap(s.id !in known("standards")), s.updatedAtEpochMs)
        }
    }
    snapshot.chores.forEach { j ->
        if (shouldPushDoc("chores", j.id, j.updatedAtEpochMs)) {
            ops += CloudDocOp("chores", j.id, CloudDocOpKind.UPSERT_MERGE, j.toFirestoreMap(j.id !in known("chores")), j.updatedAtEpochMs)
        }
    }
    snapshot.rewards.forEach { r ->
        if (shouldPushDoc("rewards", r.id, r.updatedAtEpochMs)) {
            ops += CloudDocOp("rewards", r.id, CloudDocOpKind.UPSERT_MERGE, r.toFirestoreMap(r.id !in known("rewards")), r.updatedAtEpochMs)
        }
    }
    snapshot.spotChecks.forEach { s ->
        if (shouldPushDoc("spotChecks", s.id, s.updatedAtEpochMs)) {
            ops += CloudDocOp("spotChecks", s.id, CloudDocOpKind.UPSERT_MERGE, s.toFirestoreMap(s.id !in known("spotChecks")), s.updatedAtEpochMs)
        }
    }
    snapshot.issues.forEach { i ->
        if (shouldPushDoc("issues", i.id, i.updatedAtEpochMs)) {
            ops += CloudDocOp("issues", i.id, CloudDocOpKind.UPSERT_MERGE, i.toFirestoreMap(i.id !in known("issues")), i.updatedAtEpochMs)
        }
    }
    snapshot.behaviorPresets.forEach { p ->
        if (shouldPushDoc("behaviorPresets", p.id, p.updatedAtEpochMs)) {
            ops += CloudDocOp("behaviorPresets", p.id, CloudDocOpKind.UPSERT_MERGE, p.toFirestoreMap(p.id !in known("behaviorPresets")), p.updatedAtEpochMs)
        }
    }
    snapshot.notices.forEach { n ->
        if (shouldPushDoc("notices", n.id, n.updatedAtEpochMs)) {
            ops += CloudDocOp("notices", n.id, CloudDocOpKind.UPSERT_MERGE, n.toFirestoreMap(n.id !in known("notices")), n.updatedAtEpochMs)
        }
    }
    snapshot.wishItems.forEach { w ->
        if (shouldPushDoc("wishItems", w.id, w.updatedAtEpochMs)) {
            ops += CloudDocOp("wishItems", w.id, CloudDocOpKind.UPSERT_MERGE, w.toFirestoreMap(w.id !in known("wishItems")), w.updatedAtEpochMs)
        }
    }
    snapshot.perkProposals.forEach { p ->
        if (shouldPushDoc("perkProposals", p.id, p.updatedAtEpochMs)) {
            ops += CloudDocOp("perkProposals", p.id, CloudDocOpKind.UPSERT_MERGE, p.toFirestoreMap(p.id !in known("perkProposals")), p.updatedAtEpochMs)
        }
    }
    return ops
}

internal fun buildChildSyncOperations(
    snapshot: VaultSnapshot,
    linkedChildId: String,
    remoteIdsByCollection: Map<String, Set<String>>,
    remoteDocUpdatedAt: Map<String, Long>,
    remoteChoreSnapshotState: Map<String, Pair<String, String>>,
    syncedTombstoneKeys: Set<String>,
    remoteChildHasActiveScreenSession: Set<String> = emptySet()
): List<CloudDocOp> {
    if (linkedChildId.isBlank()) return emptyList()
    val ops = mutableListOf<CloudDocOp>()
    fun known(col: String): Set<String> = remoteIdsByCollection[col].orEmpty()
    fun isLocallyNewer(col: String, id: String, localTs: Long): Boolean {
        val lastRemoteTs = remoteDocUpdatedAt["$col/$id"] ?: return true
        return localTs > lastRemoteTs
    }

    // 1. Own child profile screen-time session fields only
    snapshot.children
        .firstOrNull { it.id == linkedChildId }
        ?.takeIf {
            it.id in known("children") &&
                (isLocallyNewer("children", it.id, it.updatedAtEpochMs) ||
                    (it.hasScreenTimeSession && it.id !in remoteChildHasActiveScreenSession))
        }
        ?.let { child ->
            ops += CloudDocOp("children", child.id, CloudDocOpKind.UPDATE, child.toChildAllowedUpdateMap(), child.updatedAtEpochMs)
        }

    // 2. Own Daily Standards progress updates only
    snapshot.standards
        .filter { it.childId == linkedChildId && it.id in known("standards") && isLocallyNewer("standards", it.id, it.updatedAtEpochMs) }
        .forEach { s ->
            ops += CloudDocOp("standards", s.id, CloudDocOpKind.UPDATE, s.toChildAllowedUpdateMap(), s.updatedAtEpochMs)
        }

    // 3. Chores: create kid proposals OR update active/unclaimed/own-claimed chores
    val childUpdatableExistingStatuses = setOf(
        ChoreStatus.AVAILABLE.name,
        ChoreStatus.CLAIMED.name,
        ChoreStatus.IN_PROGRESS.name
    )
    val childAllowedTargetStatuses = setOf(
        ChoreStatus.AVAILABLE.name,
        ChoreStatus.CLAIMED.name,
        ChoreStatus.IN_PROGRESS.name,
        ChoreStatus.AWAITING_APPROVAL.name
    )
    snapshot.chores.forEach { chore ->
        if (chore.id !in known("chores")) {
            if (chore.isKidProposal && chore.proposedByChildId == linkedChildId && chore.status == ChoreStatus.PROPOSED.name) {
                ops += CloudDocOp("chores", chore.id, CloudDocOpKind.CREATE, chore.toFirestoreMap(includeCreatedAt = true), chore.updatedAtEpochMs)
            }
        } else if (isLocallyNewer("chores", chore.id, chore.updatedAtEpochMs)) {
            val remoteState = remoteChoreSnapshotState[chore.id]
            val existingStatusOk = remoteState == null || remoteState.first in childUpdatableExistingStatuses
            val existingClaimedOk = remoteState == null || remoteState.second.isBlank() || remoteState.second == linkedChildId
            val assignedOk = chore.assignedChildId.isBlank() || chore.assignedChildId == linkedChildId
            val targetClaimedOk = chore.claimedByChildId.isBlank() || chore.claimedByChildId == linkedChildId
            if (existingStatusOk && existingClaimedOk && assignedOk && targetClaimedOk && chore.status in childAllowedTargetStatuses) {
                ops += CloudDocOp("chores", chore.id, CloudDocOpKind.UPDATE, chore.toChildAllowedUpdateMap(), chore.updatedAtEpochMs)
            }
        }
    }

    // 4. Spot checks: child may submit own spot check (status == SUBMITTED)
    snapshot.spotChecks
        .filter {
            it.childId == linkedChildId &&
                it.id in known("spotChecks") &&
                it.status == SpotCheckStatus.SUBMITTED.name &&
                isLocallyNewer("spotChecks", it.id, it.updatedAtEpochMs)
        }
        .forEach { spot ->
            ops += CloudDocOp("spotChecks", spot.id, CloudDocOpKind.UPDATE, spot.toChildAllowedUpdateMap(), spot.updatedAtEpochMs)
        }

    // 5. Issues: child may appeal own issue (appealStatus == APPEALED)
    snapshot.issues
        .filter {
            it.childId == linkedChildId &&
                it.id in known("issues") &&
                it.appealStatus == AppealStatus.APPEALED.name &&
                isLocallyNewer("issues", it.id, it.updatedAtEpochMs)
        }
        .forEach { issue ->
            ops += CloudDocOp("issues", issue.id, CloudDocOpKind.UPDATE, issue.toChildAllowedUpdateMap(), issue.updatedAtEpochMs)
        }

    // 6. Notices: child may dismiss own notices
    snapshot.notices
        .filter { it.childId == linkedChildId && it.id in known("notices") && isLocallyNewer("notices", it.id, it.updatedAtEpochMs) }
        .forEach { notice ->
            ops += CloudDocOp("notices", notice.id, CloudDocOpKind.UPDATE, notice.toChildAllowedUpdateMap(), notice.updatedAtEpochMs)
        }

    // 7. Wish Items: child may create, update, or delete own wish items
    snapshot.wishItems
        .filter { it.childId == linkedChildId }
        .forEach { wish ->
            if (wish.id !in known("wishItems")) {
                ops += CloudDocOp("wishItems", wish.id, CloudDocOpKind.CREATE, wish.toFirestoreMap(includeCreatedAt = true), wish.updatedAtEpochMs)
            } else if (isLocallyNewer("wishItems", wish.id, wish.updatedAtEpochMs)) {
                ops += CloudDocOp("wishItems", wish.id, CloudDocOpKind.UPDATE, wish.toFirestoreMap(includeCreatedAt = false), wish.updatedAtEpochMs)
            }
        }
    ops += resolvePendingTombstoneDeletes(
        tombstones = snapshot.tombstones,
        activeRole = "child",
        syncedTombstoneKeys = syncedTombstoneKeys
    )

    // 8. Perk Proposals: child may create new PENDING perk proposals
    snapshot.perkProposals
        .filter { it.childId == linkedChildId && it.id !in known("perkProposals") && it.status == "PENDING" }
        .forEach { proposal ->
            ops += CloudDocOp("perkProposals", proposal.id, CloudDocOpKind.CREATE, proposal.toFirestoreMap(includeCreatedAt = true), proposal.updatedAtEpochMs)
        }

    return ops
}

internal fun <T> mergeRemoteSnapshotSafely(
    collection: String,
    remoteItems: List<T>,
    localItems: List<T>,
    remoteKnownIds: Set<String>,
    remoteKnownUpdatedAt: Map<String, Long>,
    lastCloudSyncEpochMs: Long,
    pendingTombstones: Map<String, Long>,
    idOf: (T) -> String,
    updatedAtOf: (T) -> Long,
    canLocalCreateInCollection: Boolean = true,
    canLocalUpdateItem: (T) -> Boolean = { true },
    onLocalOverwritten: ((local: T, remote: T, localTs: Long, remoteTs: Long, lastSyncedRemoteTs: Long) -> Unit)? = null
): List<T> {
    val localById = localItems.associateBy(idOf)
    val merged = LinkedHashMap<String, T>()

    // 1. Accept incoming remote items except those suppressed by pending local tombstones
    //    or superseded by an unsent local edit.
    remoteItems.forEach { remote ->
        val id = idOf(remote)
        if (id in pendingTombstones) return@forEach
        val local = localById[id]
        if (local != null && canLocalUpdateItem(local)) {
            val localTs = updatedAtOf(local)
            val remoteTs = updatedAtOf(remote)
            val lastSyncedRemoteTs = remoteKnownUpdatedAt["$collection/$id"] ?: lastCloudSyncEpochMs
            if (localTs > lastSyncedRemoteTs && localTs > remoteTs) {
                merged[id] = local
                return@forEach
            }
            if (local != remote) {
                onLocalOverwritten?.invoke(local, remote, localTs, remoteTs, lastSyncedRemoteTs)
            }
        }
        merged[id] = remote
    }

    // 2. Preserve locally created rows that have not been uploaded yet (never previously seen remotely
    //    and modified after the last successful cloud sync).
    if (canLocalCreateInCollection) {
        localItems.forEach { local ->
            val id = idOf(local)
            if (id in merged || id in pendingTombstones) return@forEach
            val wasPreviouslyRemote = id in remoteKnownIds
            val localTs = updatedAtOf(local)
            if (!wasPreviouslyRemote && localTs > lastCloudSyncEpochMs && canLocalUpdateItem(local)) {
                merged[id] = local
            }
        }
    }

    return merged.values.toList()
}

internal fun shouldReuseActiveListeners(
    activeHouseholdId: String,
    activeRole: String,
    activeLinkedChildId: String,
    hasActiveListeners: Boolean,
    nextHouseholdId: String,
    nextRole: String,
    nextLinkedChildId: String
): Boolean {
    return hasActiveListeners &&
        activeHouseholdId == nextHouseholdId &&
        activeRole == nextRole &&
        activeLinkedChildId == nextLinkedChildId
}

internal fun requiresSignInBeforeCloudReset(
    uid: String?,
    activeOrCachedHid: String,
    everLinkedHid: String
): Boolean {
    if (!uid.isNullOrBlank()) return false
    return activeOrCachedHid.isNotBlank() || everLinkedHid.isNotBlank()
}

internal fun shouldSeedParentPrivateFromCloud(currentSettings: FamilySettings): Boolean =
    !currentSettings.hasHashedPin && currentSettings.parentPin.isBlank()

internal fun buildPostInviteJoinSettings(
    priorSettings: FamilySettings?,
    role: String,
    householdName: String,
    nowMs: Long
): FamilySettings {
    return if (role == "child") {
        FamilySettings(
            familyName = householdName.ifBlank { "My Family" },
            onboarded = true,
            deviceRole = DeviceRole.LINKED_CHILD.name,
            parentPin = "",
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = 0L
        )
    } else {
        val keepHashedPin = priorSettings != null && priorSettings.hasHashedPin
        val keepLegacyPin = priorSettings != null && !keepHashedPin && priorSettings.parentPin.isNotBlank()
        val keepRecovery = priorSettings?.hasRecoveryCode == true
        FamilySettings(
            familyName = householdName.ifBlank { priorSettings?.familyName ?: "My Family" },
            parentPin = if (keepLegacyPin) priorSettings?.parentPin.orEmpty() else "",
            pinHash = if (keepHashedPin) priorSettings.pinHash else "",
            pinSalt = if (keepHashedPin) priorSettings.pinSalt else "",
            recoveryCodeHash = if (keepRecovery) priorSettings.recoveryCodeHash else "",
            recoveryCodeSalt = if (keepRecovery) priorSettings.recoveryCodeSalt else "",
            biometricUnlockEnabled = priorSettings?.biometricUnlockEnabled ?: false,
            failedPinAttempts = priorSettings?.failedPinAttempts ?: 0,
            pinLockoutUntilEpochMs = priorSettings?.pinLockoutUntilEpochMs ?: 0L,
            onboarded = true,
            deviceRole = DeviceRole.PARENT_HUB.name,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = 0L
        )
    }
}

