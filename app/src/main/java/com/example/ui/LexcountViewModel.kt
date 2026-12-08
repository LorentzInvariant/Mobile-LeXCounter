package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ArchivalDocument
import com.example.data.CorpusRepository
import com.example.data.DocumentFileType
import com.example.data.DocumentStatus
import com.example.data.LexcountDatabase
import com.example.data.OcrAiRepository
import com.example.data.SampleSpecimens
import com.example.domain.DisplayLimit
import com.example.domain.LexicalAnalysisResult
import com.example.domain.LexicalEngine
import com.example.domain.LexicalOptions
import com.example.util.DocumentExportAndFileUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "LexcountViewModel"

enum class ProcessingStage(
    val stepNumber: String,
    val title: String,
    val detail: String
) {
    IDLE("00", "Idle", ""),
    READING("01", "Reading document", "Opening file & checking pages"),
    EXTRACTING("02", "Extracting text", "Running OCR & handwriting recognition"),
    IDENTIFYING("03", "Identifying words", "Cleaning punctuation & finding words"),
    CALCULATING("04", "Calculating frequencies", "Counting & sorting words by frequency")
}

enum class WorkspaceTab(val title: String, val testTag: String) {
    SHELF("Shelf", "tab_shelf"),
    CONCORDANCE("Concordance", "tab_concordance"),
    TRANSCRIPT("Transcript", "tab_transcript"),
    DISTRIBUTION("Distribution", "tab_distribution"),
    COMPARE("Compare", "tab_compare")
}

class LexcountViewModel(
    private val corpusRepository: CorpusRepository,
    private val ocrAiRepository: OcrAiRepository
) : ViewModel() {

    val documents: StateFlow<List<ArchivalDocument>> = corpusRepository.allDocuments
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SampleSpecimens.ARCHIVAL_SPECIMENS
        )

    private val _activeDocumentId = MutableStateFlow(SampleSpecimens.ARCHIVAL_SPECIMENS.first().id)
    val activeDocumentId: StateFlow<String> = _activeDocumentId.asStateFlow()

    private val _selectedTab = MutableStateFlow(WorkspaceTab.SHELF)
    val selectedTab: StateFlow<WorkspaceTab> = _selectedTab.asStateFlow()

    private val _processingDocId = MutableStateFlow<String?>(null)
    val processingDocId: StateFlow<String?> = _processingDocId.asStateFlow()

    private val _processingStage = MutableStateFlow(ProcessingStage.IDLE)
    val processingStage: StateFlow<ProcessingStage> = _processingStage.asStateFlow()

    private val _processingPageProgress = MutableStateFlow<String?>(null)
    val processingPageProgress: StateFlow<String?> = _processingPageProgress.asStateFlow()

    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError: StateFlow<String?> = _uploadError.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _lexicalOptions = MutableStateFlow(
        LexicalOptions(
            caseSensitive = false,
            includeStopWords = false,
            includeNumbers = false
        )
    )
    val lexicalOptions: StateFlow<LexicalOptions> = _lexicalOptions.asStateFlow()

    private val _displayLimit = MutableStateFlow(DisplayLimit.TOP_25)
    val displayLimit: StateFlow<DisplayLimit> = _displayLimit.asStateFlow()

    val activeDocument: StateFlow<ArchivalDocument> = combine(
        documents,
        _activeDocumentId
    ) { docs, activeId ->
        docs.find { it.id == activeId }
            ?: docs.firstOrNull()
            ?: SampleSpecimens.ARCHIVAL_SPECIMENS.first()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SampleSpecimens.ARCHIVAL_SPECIMENS.first()
    )

    val activeAnalysis: StateFlow<LexicalAnalysisResult> = combine(
        activeDocument,
        _lexicalOptions
    ) { doc, opts ->
        LexicalEngine.analyzeTextFrequency(doc.extractedText, opts)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LexicalEngine.analyzeTextFrequency(
            SampleSpecimens.ARCHIVAL_SPECIMENS.first().extractedText,
            _lexicalOptions.value
        )
    )

    init {
        viewModelScope.launch {
            corpusRepository.seedSpecimensIfEmpty()
        }
    }

    fun selectTab(tab: WorkspaceTab) {
        _selectedTab.value = tab
    }

    fun selectDocument(id: String) {
        _activeDocumentId.value = id
    }

    fun updateLexicalOptions(newOptions: LexicalOptions) {
        _lexicalOptions.value = newOptions
    }

    fun updateDisplayLimit(limit: DisplayLimit) {
        _displayLimit.value = limit
    }

    fun clearUploadError() {
        _uploadError.value = null
    }

    fun showStatusMessage(message: String) {
        viewModelScope.launch {
            _statusBannerMessage.value = message
            delay(2800)
            if (_statusBannerMessage.value == message) {
                _statusBannerMessage.value = null
            }
        }
    }

    fun restoreSampleSpecimens() {
        viewModelScope.launch {
            corpusRepository.restoreSampleSpecimens()
            _activeDocumentId.value = SampleSpecimens.ARCHIVAL_SPECIMENS.first().id
            showStatusMessage("Loaded historical sample documents (Newton 1704 & Faraday 1831).")
        }
    }

    fun removeDocument(id: String) {
        viewModelScope.launch {
            val currentDocs = documents.value
            val remaining = currentDocs.filter { it.id != id }
            corpusRepository.deleteDocument(id)
            if (_activeDocumentId.value == id && remaining.isNotEmpty()) {
                _activeDocumentId.value = remaining.first().id
            }
        }
    }

    fun importFileFromUri(context: Context, uri: Uri, replaceTargetId: String? = null) {
        viewModelScope.launch {
            _uploadError.value = null
            val result = DocumentExportAndFileUtils.importDocumentFromUri(
                context = context,
                uri = uri,
                replaceTargetId = replaceTargetId
            )
            result.onSuccess { newDoc ->
                corpusRepository.saveDocument(newDoc)
                _activeDocumentId.value = newDoc.id
                showStatusMessage("Added \"${newDoc.filename}\" to shelf. Tap Analyse Document to run OCR.")
            }.onFailure { err ->
                _uploadError.value = err.localizedMessage ?: "Failed to import selected file."
            }
        }
    }

    fun importCameraScan(context: Context, cameraFile: File) {
        viewModelScope.launch {
            _uploadError.value = null
            val result = DocumentExportAndFileUtils.importCameraScanFile(context, cameraFile)
            result.onSuccess { scannedDoc ->
                corpusRepository.saveDocument(scannedDoc)
                _activeDocumentId.value = scannedDoc.id
                // Automatically trigger OCR analysis on newly scanned camera page
                analyseDocument(scannedDoc)
            }.onFailure { err ->
                _uploadError.value = err.localizedMessage ?: "Failed to process camera scan."
            }
        }
    }

    fun createDirectTextDocument(title: String, rawText: String, isHandwrittenNote: Boolean) {
        val cleanedTitle = title.trim().ifBlank { "Manuscript_Entry_${System.currentTimeMillis()}.txt" }
        val finalFilename = if (cleanedTitle.contains('.')) cleanedTitle else "$cleanedTitle.txt"
        val trimmedText = rawText.trim()
        if (trimmedText.isEmpty()) {
            _uploadError.value = "Please enter or paste manuscript text before saving."
            return
        }

        viewModelScope.launch {
            _uploadError.value = null
            val uncertainMatches = Regex("""\[[^\]]*\?[^\]]*\]|\[illegible\]""", RegexOption.IGNORE_CASE)
                .findAll(trimmedText)
                .map { it.value }
                .distinct()
                .toList()

            val formattedText = if (trimmedText.contains(Regex("""---\s*Page\s+\d+\s*---""", RegexOption.IGNORE_CASE))) {
                trimmedText
            } else {
                "--- Page 1 ---\n$trimmedText"
            }

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val doc = ArchivalDocument(
                id = "text-${System.currentTimeMillis()}",
                filename = finalFilename,
                fileType = DocumentFileType.TEXT,
                mimeType = "text/plain",
                fileSizeBytes = trimmedText.toByteArray(Charsets.UTF_8).size.toLong(),
                status = DocumentStatus.ANALYSED,
                isHandwritten = isHandwrittenNote,
                pageCount = 1,
                pages = listOf(trimmedText),
                extractedText = formattedText,
                uncertainSegments = uncertainMatches,
                sourceDescription = "Direct Manuscript Entry",
                createdAt = today,
                sortTimestamp = System.currentTimeMillis()
            )
            corpusRepository.saveDocument(doc)
            _activeDocumentId.value = doc.id
            _selectedTab.value = WorkspaceTab.CONCORDANCE
            showStatusMessage("Analysed \"$finalFilename\" (${LexicalEngine.tokenizeText(formattedText).size} words).")
        }
    }

    fun analyseDocument(doc: ArchivalDocument) {
        viewModelScope.launch {
            _uploadError.value = null
            _processingDocId.value = doc.id
            _processingPageProgress.value = null

            try {
                // Stage 1: Reading document
                _processingStage.value = ProcessingStage.READING
                delay(220)

                // Stage 2: Extracting text via Cloud Gemini OCR (with On-Device ML Kit fallback)
                _processingStage.value = ProcessingStage.EXTRACTING

                var updatedPages = doc.pages
                var updatedPageCount = doc.pageCount
                var updatedIsHandwritten = doc.isHandwritten
                var updatedUncertain = doc.uncertainSegments
                var updatedExtractedText = doc.extractedText
                var updatedSourceDescription = doc.sourceDescription

                if (!doc.localFilePath.isNullOrBlank()) {
                    val bitmaps = DocumentExportAndFileUtils.loadDocumentBitmapsForOcr(doc)
                    if (bitmaps.isEmpty()) {
                        throw IllegalStateException("Could not decode image or PDF pages for OCR extraction.")
                    }
                    val ocrResult = ocrAiRepository.extractTextFromBitmaps(
                        filename = doc.filename,
                        pageBitmaps = bitmaps,
                        onPageProgress = { currentPage, totalPages ->
                            _processingPageProgress.value = if (totalPages > 1) {
                                "Page $currentPage of $totalPages — Running OCR & handwriting recognition"
                            } else {
                                "Page 1 of 1 — Running OCR & handwriting recognition"
                            }
                        }
                    )
                    updatedPages = ocrResult.pages
                    updatedPageCount = ocrResult.pageCount
                    updatedIsHandwritten = ocrResult.isHandwritten
                    updatedUncertain = ocrResult.uncertainSegments
                    updatedExtractedText = ocrResult.extractedText
                    updatedSourceDescription = ocrResult.engineUsed
                } else {
                    // Pre-bundled historical specimen re-verification
                    delay(320)
                }

                // Stage 3: Identifying words
                _processingPageProgress.value = null
                _processingStage.value = ProcessingStage.IDENTIFYING
                delay(220)

                // Stage 4: Calculating frequencies
                _processingStage.value = ProcessingStage.CALCULATING
                delay(220)

                val analysedDoc = doc.copy(
                    status = DocumentStatus.ANALYSED,
                    errorMessage = null,
                    pages = updatedPages,
                    pageCount = updatedPageCount,
                    isHandwritten = updatedIsHandwritten,
                    uncertainSegments = updatedUncertain,
                    extractedText = updatedExtractedText,
                    sourceDescription = updatedSourceDescription
                )
                corpusRepository.saveDocument(analysedDoc)
                showStatusMessage("Analysis complete for \"${doc.filename}\" ($updatedSourceDescription).")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "OCR extraction timed out", e)
                val msg = "OCR extraction timed out. Please try again with a clearer or smaller page."
                corpusRepository.saveDocument(
                    doc.copy(status = DocumentStatus.ERROR, errorMessage = msg)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "OCR extraction failed", e)
                val msg = e.localizedMessage ?: "Could not extract text from the document."
                corpusRepository.saveDocument(
                    doc.copy(status = DocumentStatus.ERROR, errorMessage = msg)
                )
            } finally {
                _processingDocId.value = null
                _processingStage.value = ProcessingStage.IDLE
                _processingPageProgress.value = null
            }
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = LexcountDatabase.getInstance(context.applicationContext)
                    val repo = CorpusRepository(db.documentDao())
                    val ocrRepo = OcrAiRepository()
                    return LexcountViewModel(repo, ocrRepo) as T
                }
            }
        }
    }
}
