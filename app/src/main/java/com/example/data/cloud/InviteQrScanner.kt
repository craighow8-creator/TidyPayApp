package com.example.data.cloud

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Launches Google Play Services Code Scanner (`GmsBarcodeScanning`) for TidyPay QR invites
 * without requiring an app-level CAMERA runtime permission.
 */
object InviteQrScanner {

    fun launchQrScan(
        context: Context,
        onTokenScanned: (String) -> Unit,
        onCancelled: () -> Unit = {},
        onError: (String) -> Unit
    ) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()

        runCatching {
            val scanner = GmsBarcodeScanning.getClient(context, options)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val raw = barcode.rawValue.orEmpty()
                    val normalized = InviteTokenPolicy.normalizeInviteInput(raw)
                    if (InviteTokenPolicy.isAcceptableRedeemToken(normalized)) {
                        onTokenScanned(normalized)
                    } else {
                        onError("That QR code isn't a valid TidyPay invite. Paste the invite link or token below instead.")
                    }
                }
                .addOnCanceledListener {
                    onCancelled()
                }
                .addOnFailureListener { e ->
                    val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    val msg = if (detail != null && detail.contains("download", ignoreCase = true)) {
                        "QR scanner module is still preparing. Wait a moment or paste the invite link or token below."
                    } else {
                        "QR scanner is unavailable on this device. Paste the invite link or token below instead."
                    }
                    onError(msg)
                }
        }.onFailure {
            onError("QR scanner is unavailable on this device. Paste the invite link or token below instead.")
        }
    }
}
