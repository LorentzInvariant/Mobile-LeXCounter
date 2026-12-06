package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "OcrAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class OcrExtractionResult(
    val pages: List<String>,
    val pageCount: Int,
    val isHandwritten: Boolean,
    val uncertainSegments: List<String>,
    val extractedText: String
)

class OcrAiRepository {

    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "pages" to Schema.array(
                items = Schema.string(),
                description = "Extracted text for each page in sequential order, preserving paragraph breaks."
            ),
            "pageCount" to Schema.integer(
                description = "Total number of pages processed in the document."
            ),
            "isHandwritten" to Schema.boolean(
                description = "True if the document contains handwritten text."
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
Extract all readable text from the uploaded document accurately.

RULES:
1. Extract ALL readable text from every page of the document in reading order.
2. Preserve the original spelling, capitalization, hyphenation, and punctuation of every word.
3. Do NOT paraphrase, summarise, correct grammar, or rewrite any extracted text.
4. Do NOT calculate word frequencies or add commentary.
5. Support both printed text and cursive or print handwriting.
6. If a word is partially illegible or uncertain, do not guess silently — enclose your best reading in square brackets with a question mark, e.g., [word?], and list it in uncertainSegments. If completely unreadable, insert [illegible].
7. Return each page's text as an item in the "pages" array, preserving paragraph breaks with newline characters ("\n\n")."""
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

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary OCR model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary OCR model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractTextFromBitmaps(
        filename: String,
        pageBitmaps: List<Bitmap>
    ): OcrExtractionResult {
        require(pageBitmaps.isNotEmpty()) {
            "Could not render any readable pages from \"$filename\"."
        }

        val prompt = content {
            pageBitmaps.forEach { bitmap ->
                image(bitmap)
            }
            text(
                "Extract all readable text verbatim from \"$filename\" (${pageBitmaps.size} page(s)). Preserve paragraph breaks and page divisions."
            )
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("OCR model returned an empty transcription response.")
        }

        val json = JSONObject(jsonString)
        val pagesArray = json.optJSONArray("pages")
        val extractedPages = mutableListOf<String>()
        if (pagesArray != null) {
            for (i in 0 until pagesArray.length()) {
                extractedPages.add(pagesArray.optString(i, "").trim())
            }
        }
        if (extractedPages.isEmpty()) {
            extractedPages.add("")
        }

        val pageCount = json.optInt("pageCount", extractedPages.size).coerceAtLeast(extractedPages.size)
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

        val formattedExtractedText = if (extractedPages.size > 1) {
            extractedPages.mapIndexed { idx, p ->
                "--- Page ${idx + 1} ---\n${p.trim()}"
            }.joinToString("\n\n")
        } else {
            "--- Page 1 ---\n${extractedPages.first().trim()}"
        }

        return OcrExtractionResult(
            pages = extractedPages,
            pageCount = pageCount,
            isHandwritten = isHandwritten,
            uncertainSegments = uncertainSegments,
            extractedText = formattedExtractedText
        )
    }
}
