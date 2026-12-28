package com.spendguard.scan

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads text from a screenshot entirely on the phone (ML Kit bundled model, no network)
 * and extracts the amount paid. The image itself is never copied or stored.
 */
class ScreenshotReader(private val context: Context) {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun readRows(uri: Uri): List<String> {
        val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
        val text: Text = suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        val lines = text.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                line.boundingBox?.let { r -> LineBox(line.text, r.left, r.top, r.right, r.bottom) }
            }
        }
        return RowGrouper.group(lines)
    }

    /** Amount found on the screenshot, or null if none could be read. */
    suspend fun scan(uri: Uri): ReceiptResult? = ReceiptParser.parse(readRows(uri))
}
