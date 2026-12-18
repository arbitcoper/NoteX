package com.notex.app.utils

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

object OcrHelper {
    suspend fun recognizeTextFromFile(context: Context, file: File): String = suspendCoroutine { cont ->
        runCatching {
            val image = InputImage.fromFilePath(context, Uri.fromFile(file))
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    recognizer.close()
                    cont.resume(result.text.trim())
                }
                .addOnFailureListener { ex ->
                    recognizer.close()
                    cont.resumeWithException(ex)
                }
        }.onFailure { cont.resumeWithException(it) }
    }
}
