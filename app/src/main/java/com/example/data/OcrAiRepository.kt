package com.example.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class OcrExtractionResult(
    val pages: List<String>,
    val pageCount: Int,
    val isHandwritten: Boolean,
    val uncertainSegments: List<String>,
    val extractedText: String
)

/**
 * Local, on-device OCR repository powered by Google ML Kit Text Recognition (Latin script).
 * Images and extracted text never leave the device.
 */
class OcrAiRepository {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractTextFromBitmaps(
        filename: String,
        pageBitmaps: List<Bitmap>
    ): OcrExtractionResult {
        require(pageBitmaps.isNotEmpty()) {
            "Could not decode any readable image pages from \"$filename\"."
        }

        val extractedPages = mutableListOf<String>()

        for (bitmap in pageBitmaps) {
            val image = InputImage.fromBitmap(bitmap, 0)
            val visionText = recognizer.process(image).await()
            val pageText = formatRecognizedText(visionText)
            if (pageText.isNotBlank()) {
                extractedPages.add(pageText)
            }
        }

        if (extractedPages.isEmpty()) {
            throw IllegalStateException(
                "No recognizable English text was found in \"$filename\". " +
                    "Please retake or choose a clearer, well-lit photograph of a printed page."
            )
        }

        val formattedExtractedText = if (extractedPages.size > 1) {
            extractedPages.mapIndexed { idx, p ->
                "--- Page ${idx + 1} ---\n${p.trim()}"
            }.joinToString("\n\n")
        } else {
            extractedPages.first().trim()
        }

        return OcrExtractionResult(
            pages = extractedPages,
            pageCount = extractedPages.size,
            isHandwritten = false,
            uncertainSegments = emptyList(),
            extractedText = formattedExtractedText
        )
    }

    private suspend fun formatRecognizedText(visionText: Text): String =
        withContext(Dispatchers.Default) {
            val blocks = visionText.textBlocks
                .sortedWith(
                    compareBy<Text.TextBlock> { it.boundingBox?.top ?: 0 }
                        .thenBy { it.boundingBox?.left ?: 0 }
                )
                .map { block ->
                    block.lines
                        .joinToString(" ") { line -> line.text.trim() }
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }
                .filter { it.isNotEmpty() }

            if (blocks.isNotEmpty()) {
                blocks.joinToString("\n\n")
            } else {
                visionText.text.trim()
            }
        }
}
