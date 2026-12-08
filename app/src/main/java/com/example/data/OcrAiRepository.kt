package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.util.AppCheckStatusTracker
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "OcrAiRepository"
private const val PRIMARY_PAGE_TIMEOUT_MS = 20_000L
private const val FALLBACK_PAGE_TIMEOUT_MS = 25_000L

data class OcrExtractionResult(
    val pages: List<String>,
    val pageCount: Int,
    val isHandwritten: Boolean,
    val uncertainSegments: List<String>,
    val extractedText: String,
    val engineUsed: String = "Cloud Gemini OCR"
)

private data class SinglePageOcrResult(
    val pageText: String,
    val isHandwritten: Boolean,
    val uncertainSegments: List<String>,
    val usedOnDeviceFallback: Boolean
)

class OcrAiRepository {

    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "pages" to Schema.array(
                items = Schema.string(),
                description = "Extracted text for the page in reading order, preserving paragraph breaks."
            ),
            "pageCount" to Schema.integer(
                description = "Total number of pages processed in this request."
            ),
            "isHandwritten" to Schema.boolean(
                description = "True if the page contains handwritten text."
            ),
            "uncertainSegments" to Schema.array(
                items = Schema.string(),
                description = "List of uncertain or illegible words flagged during extraction (e.g. \"[word?]\" or \"[illegible]\")."
            )
        )
    )

    private val ocrSystemInstruction = content {
        text(
            """You are an accurate OCR and handwriting recognition tool for Lexcount, a document word-frequency analyser.
Extract all readable text from the uploaded document page accurately.

RULES:
1. Extract ALL readable text from the page in reading order.
2. Preserve the original spelling, capitalization, hyphenation, and punctuation of every word.
3. Do NOT paraphrase, summarise, correct grammar, or rewrite any extracted text.
4. Do NOT calculate word frequencies or add commentary.
5. Support both printed text and cursive or print handwriting.
6. If a word is partially illegible or uncertain, do not guess silently — enclose your best reading in square brackets with a question mark, e.g., [word?], and list it in uncertainSegments. If completely unreadable, insert [illegible].
7. Return the page's text inside the "pages" array, preserving paragraph breaks with newline characters ("\n\n")."""
        )
    }

    private fun createOcrModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = ocrSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ocrSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private val primaryModel by lazy {
        createOcrModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createOcrModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun describeExceptionCause(e: Throwable): String {
        val parts = mutableListOf<String>()
        var curr: Throwable? = e
        var depth = 0
        while (curr != null && depth < 4) {
            val msg = curr.message?.trim().orEmpty()
            val name = curr::class.java.simpleName
            val entry = if (msg.isNotEmpty()) "$name: $msg" else name
            if (entry !in parts) {
                parts.add(entry)
            }
            curr = curr.cause
            depth++
        }
        return parts.joinToString(" -> ")
    }

    /**
     * Runs the cloud Gemini model with automatic failover from `gemini-4-hydrogen`
     * to `gemini-3.5-flash-lite` on ANY non-cancellation failure (including `UnknownException`).
     */
    private suspend fun <T> runCloudWithFailover(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_PAGE_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary OCR model timed out after ${PRIMARY_PAGE_TIMEOUT_MS}ms; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(
                TAG,
                "Primary OCR model failed (${describeExceptionCause(e)}); failing over to gemini-3.5-flash-lite",
                e
            )
        }
        return withTimeout(FALLBACK_PAGE_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * Automatic On-Device OCR Fallback using Google ML Kit Text Recognition.
     * Works 100% offline on physical mobile phones even if cloud App Check or network fails.
     */
    private suspend fun extractPageWithOnDeviceMlKit(bitmap: Bitmap): String =
        suspendCancellableCoroutine { continuation ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val paragraphs = visionText.textBlocks.mapNotNull { block ->
                        block.text.trim().takeIf { it.isNotEmpty() }
                    }
                    val joined = paragraphs.joinToString("\n\n").trim()
                    recognizer.close()
                    if (continuation.isActive) {
                        continuation.resume(joined)
                    }
                }
                .addOnFailureListener { err ->
                    recognizer.close()
                    if (continuation.isActive) {
                        continuation.resumeWithException(err)
                    }
                }
        }

    private suspend fun extractSinglePage(
        filename: String,
        pageIndex: Int,
        totalPages: Int,
        pageBitmap: Bitmap
    ): SinglePageOcrResult {
        val prompt = content {
            image(pageBitmap)
            text(
                "Extract all readable text verbatim from page ${pageIndex + 1} of $totalPages in \"$filename\". Preserve paragraph breaks."
            )
        }

        try {
            val jsonString = runCloudWithFailover { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                throw IllegalStateException("Cloud OCR model returned an empty transcription response.")
            }

            val json = JSONObject(jsonString)
            val pagesArray = json.optJSONArray("pages")
            val pageText = buildString {
                if (pagesArray != null && pagesArray.length() > 0) {
                    for (i in 0 until pagesArray.length()) {
                        val segment = pagesArray.optString(i, "").trim()
                        if (segment.isNotEmpty()) {
                            if (isNotEmpty()) append("\n\n")
                            append(segment)
                        }
                    }
                }
            }.trim()

            val isHandwritten = json.optBoolean("isHandwritten", false)
            val uncertainArray = json.optJSONArray("uncertainSegments")
            val uncertainSegments = mutableListOf<String>()
            if (uncertainArray != null) {
                for (i in 0 until uncertainArray.length()) {
                    val seg = uncertainArray.optString(i, "").trim()
                    if (seg.isNotEmpty()) {
                        uncertainSegments.add(seg)
                    }
                }
            }

            return SinglePageOcrResult(
                pageText = pageText,
                isHandwritten = isHandwritten,
                uncertainSegments = uncertainSegments,
                usedOnDeviceFallback = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (cloudError: Exception) {
            val rootCause = describeExceptionCause(cloudError)
            Log.w(
                TAG,
                "Cloud OCR failed on page ${pageIndex + 1}/$totalPages ($rootCause). Switching to On-Device ML Kit OCR fallback.",
                cloudError
            )
            val localText = extractPageWithOnDeviceMlKit(pageBitmap)
            val currentDiag = AppCheckStatusTracker.diagnostics.value
            AppCheckStatusTracker.update(
                currentDiag.copy(
                    isHealthy = true,
                    modeLabel = "On-Device OCR Fallback Active",
                    detail = "Cloud OCR encountered a mobile network/attestation error ($rootCause); automatically extracted text locally on-device via ML Kit."
                )
            )
            return SinglePageOcrResult(
                pageText = localText,
                isHandwritten = false,
                uncertainSegments = emptyList(),
                usedOnDeviceFallback = true
            )
        }
    }

    suspend fun extractTextFromBitmaps(
        filename: String,
        pageBitmaps: List<Bitmap>,
        onPageProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> }
    ): OcrExtractionResult {
        require(pageBitmaps.isNotEmpty()) {
            "Could not render any readable pages from \"$filename\"."
        }

        val totalPages = pageBitmaps.size
        val extractedPages = mutableListOf<String>()
        val allUncertainSegments = mutableListOf<String>()
        var anyHandwritten = false
        var cloudPageCount = 0
        var onDevicePageCount = 0

        for ((index, bitmap) in pageBitmaps.withIndex()) {
            currentCoroutineContext().ensureActive()
            onPageProgress(index + 1, totalPages)

            val singlePage = extractSinglePage(
                filename = filename,
                pageIndex = index,
                totalPages = totalPages,
                pageBitmap = bitmap
            )
            extractedPages.add(singlePage.pageText)
            if (singlePage.isHandwritten) {
                anyHandwritten = true
            }
            singlePage.uncertainSegments.forEach { seg ->
                if (seg !in allUncertainSegments) {
                    allUncertainSegments.add(seg)
                }
            }
            if (singlePage.usedOnDeviceFallback) {
                onDevicePageCount++
            } else {
                cloudPageCount++
            }
        }

        if (extractedPages.all { it.isBlank() }) {
            throw IllegalStateException(
                "No readable text was detected in \"$filename\". Ensure the image or PDF page is in focus and contains visible text."
            )
        }

        val formattedExtractedText = if (extractedPages.size > 1) {
            extractedPages.mapIndexed { idx, p ->
                "--- Page ${idx + 1} ---\n${p.trim()}"
            }.joinToString("\n\n")
        } else {
            "--- Page 1 ---\n${extractedPages.first().trim()}"
        }

        val engineUsed = when {
            onDevicePageCount > 0 && cloudPageCount > 0 -> "Hybrid Cloud + On-Device OCR"
            onDevicePageCount > 0 -> "On-Device ML Kit OCR"
            else -> "Cloud Gemini OCR"
        }

        return OcrExtractionResult(
            pages = extractedPages,
            pageCount = totalPages,
            isHandwritten = anyHandwritten,
            uncertainSegments = allUncertainSegments,
            extractedText = formattedExtractedText,
            engineUsed = engineUsed
        )
    }
}
