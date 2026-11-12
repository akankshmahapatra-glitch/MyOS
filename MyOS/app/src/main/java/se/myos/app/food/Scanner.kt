package se.myos.app.food

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Google's code scanner (ML Kit through Play services): fast, reads damaged and curved barcodes,
 * and needs no camera permission because Play services shows the camera.
 */
object Scanner {
    fun scan(context: Context, onCode: (String) -> Unit, onError: (String) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { b -> b.rawValue?.takeIf { it.isNotBlank() }?.let(onCode) ?: onError("Couldn't read that barcode.") }
            .addOnFailureListener { e -> onError("Scanner unavailable: ${e.message ?: "Google Play services may still be installing it"}") }
    }
}
