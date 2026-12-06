package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.example.data.ArchivalDocument
import com.example.data.DocumentFileType
import com.example.data.DocumentStatus
import com.example.domain.DisplayLimit
import com.example.domain.LexicalAnalysisResult
import com.example.domain.LexicalEngine
import com.example.domain.LexicalOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object DocumentExportAndFileUtils {

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        if (bytes < 1024L * 1024L) return String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun createCameraCaptureFile(context: Context): Pair<File, Uri> {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val photoFile = File(cameraDir, "Manuscript_Scan_$timestamp.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        return photoFile to uri
    }

    suspend fun importDocumentFromUri(
        context: Context,
        uri: Uri,
        replaceTargetId: String? = null
    ): Result<ArchivalDocument> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            var displayName = "Uploaded_Document"
            var fileSize = 0L

            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx != -1 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) {
                        fileSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            val rawMime = contentResolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)

            val isPdf = rawMime == "application/pdf" || ext == "pdf"
            val isPng = rawMime == "image/png" || ext == "png"
            val isJpeg = rawMime == "image/jpeg" || rawMime == "image/jpg" || ext == "jpg" || ext == "jpeg"

            if (!isPdf && !isPng && !isJpeg) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "\"$displayName\" is not a supported format. Please select a JPG, JPEG, PNG image, or PDF document."
                    )
                )
            }

            val corpusDir = File(context.filesDir, "corpus").apply { mkdirs() }
            val safeFileName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(corpusDir, "${System.currentTimeMillis()}_$safeFileName")

            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Could not open selected file.")
            )

            val actualSize = if (fileSize > 0L) fileSize else targetFile.length()
            if (actualSize > 20L * 1024L * 1024L) {
                targetFile.delete()
                return@withContext Result.failure(
                    IllegalArgumentException("\"$displayName\" exceeds the 20 MB document size limit.")
                )
            }

            // Normalize EXIF orientation and downscale oversized images (> 2200px)
            if (isJpeg || isPng) {
                val normalized = normalizeImageFileInPlace(
                    file = targetFile,
                    isPng = isPng,
                    maxDim = 2200
                )
                if (!normalized) {
                    targetFile.delete()
                    return@withContext Result.failure(
                        IllegalArgumentException("\"$displayName\" is not a valid or readable image file.")
                    )
                }
            }

            val fileType = when {
                isPdf -> DocumentFileType.PDF
                isPng -> DocumentFileType.PNG
                else -> DocumentFileType.JPEG
            }
            val normalizedMime = when (fileType) {
                DocumentFileType.PDF -> "application/pdf"
                DocumentFileType.PNG -> "image/png"
                else -> "image/jpeg"
            }

            val pageCount = if (isPdf) {
                getPdfPageCount(targetFile).coerceAtLeast(1)
            } else {
                1
            }

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val docId = replaceTargetId ?: "doc-${System.currentTimeMillis()}"

            Result.success(
                ArchivalDocument(
                    id = docId,
                    filename = displayName,
                    fileType = fileType,
                    mimeType = normalizedMime,
                    fileSizeBytes = targetFile.length(),
                    status = DocumentStatus.READY,
                    localFilePath = targetFile.absolutePath,
                    isHandwritten = false,
                    pageCount = pageCount,
                    pages = emptyList(),
                    extractedText = "",
                    uncertainSegments = emptyList(),
                    sourceDescription = "Uploaded Document",
                    createdAt = today,
                    sortTimestamp = System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importCameraScanFile(
        context: Context,
        cameraFile: File
    ): Result<ArchivalDocument> = withContext(Dispatchers.IO) {
        try {
            if (!cameraFile.exists() || cameraFile.length() == 0L) {
                return@withContext Result.failure(
                    IllegalStateException("Camera scan was cancelled or empty.")
                )
            }

            val corpusDir = File(context.filesDir, "corpus").apply { mkdirs() }
            val destFile = File(corpusDir, cameraFile.name)
            cameraFile.copyTo(destFile, overwrite = true)
            val normalized = normalizeImageFileInPlace(destFile, isPng = false, maxDim = 2200)
            if (!normalized) {
                destFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Captured photo could not be decoded as a valid image.")
                )
            }

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            Result.success(
                ArchivalDocument(
                    id = "scan-${System.currentTimeMillis()}",
                    filename = destFile.name,
                    fileType = DocumentFileType.JPEG,
                    mimeType = "image/jpeg",
                    fileSizeBytes = destFile.length(),
                    status = DocumentStatus.READY,
                    localFilePath = destFile.absolutePath,
                    isHandwritten = false,
                    pageCount = 1,
                    pages = emptyList(),
                    extractedText = "",
                    uncertainSegments = emptyList(),
                    sourceDescription = "Camera Page Scan",
                    createdAt = today,
                    sortTimestamp = System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Decodes an image file, applies its EXIF orientation transform so it is upright,
     * optionally scales down to [maxDim], and writes it back if transformed or oversized.
     * Returns false if the file cannot be decoded as a valid image.
     */
    private fun normalizeImageFileInPlace(file: File, isPng: Boolean, maxDim: Int): Boolean {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        val srcW = boundsOptions.outWidth
        val srcH = boundsOptions.outHeight
        if (srcW <= 0 || srcH <= 0) return false

        val orientation = readExifOrientation(file)
        val needsExifTransform = orientation != ExifInterface.ORIENTATION_NORMAL &&
            orientation != ExifInterface.ORIENTATION_UNDEFINED
        val needsDownscale = srcW > maxDim || srcH > maxDim

        if (!needsExifTransform && !needsDownscale) {
            return true
        }

        val bitmap = decodeBitmapWithExifRotation(file, maxDim = maxDim) ?: return false
        val format = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val quality = if (isPng) 100 else 90
        FileOutputStream(file).use { out ->
            bitmap.compress(format, quality, out)
        }
        return true
    }

    private fun readExifOrientation(file: File): Int {
        return try {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    fun decodeBitmapWithExifRotation(file: File, maxDim: Int = 2200): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        val srcW = boundsOptions.outWidth
        val srcH = boundsOptions.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sampleSize = 1
        while (max(srcW, srcH) / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null

        val orientation = readExifOrientation(file)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(270f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(90f)
            }
        }

        val oriented = if (!matrix.isIdentity) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }

        return if (oriented.width > maxDim || oriented.height > maxDim) {
            val ratio = maxDim.toFloat() / max(oriented.width, oriented.height).toFloat()
            val newW = (oriented.width * ratio).roundToInt().coerceAtLeast(1)
            val newH = (oriented.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(oriented, newW, newH, true)
                .also { if (it !== oriented) oriented.recycle() }
        } else {
            oriented
        }
    }

    private fun getPdfPageCount(pdfFile: File): Int {
        return try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        } catch (_: Exception) {
            1
        }
    }

    suspend fun loadDocumentBitmapsForOcr(
        doc: ArchivalDocument,
        maxPages: Int = 6
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val path = doc.localFilePath ?: return@withContext emptyList()
        val file = File(path)
        if (!file.exists()) return@withContext emptyList()

        if (doc.fileType == DocumentFileType.PDF) {
            val bitmaps = mutableListOf<Bitmap>()
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 2.0f
                            val width = (page.width * scale).roundToInt().coerceAtMost(2000)
                            val height = (page.height * scale).roundToInt().coerceAtMost(2600)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }
            bitmaps
        } else {
            val bmp = decodeBitmapWithExifRotation(file, maxDim = 2200)
            if (bmp != null) listOf(bmp) else emptyList()
        }
    }

    suspend fun renderFirstPdfPagePreview(localFilePath: String?): Bitmap? =
        withContext(Dispatchers.IO) {
            if (localFilePath.isNullOrBlank()) return@withContext null
            val file = File(localFilePath)
            if (!file.exists()) return@withContext null
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount <= 0) return@withContext null
                        renderer.openPage(0).use { page ->
                            val width = (page.width * 1.5f).roundToInt().coerceAtMost(1400)
                            val height = (page.height * 1.5f).roundToInt().coerceAtMost(1800)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            } catch (_: Exception) {
                null
            }
        }

    fun exportAndShareCsv(
        context: Context,
        analysis: LexicalAnalysisResult,
        doc: ArchivalDocument
    ) {
        val csvContent = LexicalEngine.generateFrequencyCsv(analysis, doc.filename)
        val baseName = doc.filename.substringBeforeLast('.').ifBlank { "document" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "${baseName}_lexcount_frequencies.csv")
        outFile.writeText(csvContent, Charsets.UTF_8)
        shareExportedFile(
            context = context,
            file = outFile,
            mimeType = "text/csv",
            chooserTitle = "Export Word Frequency CSV"
        )
    }

    fun exportAndShareTxt(
        context: Context,
        doc: ArchivalDocument
    ) {
        val baseName = doc.filename.substringBeforeLast('.').ifBlank { "document" }
        val pageLabel = if (doc.pageCount == 1) "page" else "pages"
        val header = listOf(
            "LEXCOUNT DIPLOMATIC TRANSCRIPTION",
            "Source Document: ${doc.filename}",
            "Format: ${doc.fileType.label} (${doc.pageCount} $pageLabel)",
            "Uncertain Flags: ${doc.uncertainSegments.size}",
            "================================================================",
            ""
        ).joinToString("\n")

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "${baseName}_extracted_text.txt")
        outFile.writeText(header + doc.extractedText, Charsets.UTF_8)
        shareExportedFile(
            context = context,
            file = outFile,
            mimeType = "text/plain",
            chooserTitle = "Export Extracted Text (.txt)"
        )
    }

    fun exportAndSharePdfReport(
        context: Context,
        doc: ArchivalDocument,
        analysis: LexicalAnalysisResult,
        options: LexicalOptions,
        displayLimit: DisplayLimit
    ) {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 width in pt
        val pageHeight = 842 // A4 height in pt
        val margin = 48f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 18f
            color = Color.rgb(28, 25, 23)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 12f
            color = Color.rgb(28, 25, 23)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 9.5f
            color = Color.rgb(115, 115, 115)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 9.5f
            color = Color.rgb(28, 25, 23)
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 9f
            color = Color.rgb(87, 83, 78)
        }
        val bodySerifPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textSize = 10f
            color = Color.rgb(41, 37, 36)
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(214, 206, 190)
            strokeWidth = 1f
        }

        var pageNumber = 1
        var currentPage = pdf.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        )
        var canvas = currentPage.canvas
        var y = margin

        fun startNewPage() {
            pdf.finishPage(currentPage)
            pageNumber++
            currentPage = pdf.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            canvas = currentPage.canvas
            y = margin
        }

        // Report Header
        canvas.drawText("LEXCOUNT — Lexical & Concordance Report", margin, y, titlePaint)
        y += 18f

        val stopMode = if (options.includeStopWords) "Included" else "Excluded"
        val caseMode = if (options.caseSensitive) "Sensitive" else "Insensitive"
        canvas.drawText(
            "Document: ${doc.filename}  |  Pages: ${doc.pageCount}  |  Stop Words: $stopMode  |  Case: $caseMode",
            margin,
            y,
            metaPaint
        )
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 20f

        // 1. Corpus Summary
        canvas.drawText("1. Corpus Summary & Vocabulary Distribution", margin, y, sectionPaint)
        y += 16f

        val mostFreqText = analysis.mostFrequentWord?.let {
            "\"${it.word}\" (${it.frequency} occurrences)"
        } ?: "N/A"
        val statsLines = listOf(
            "Total Words (Tokens):        ${String.format(Locale.US, "%,d", analysis.totalWords)}",
            "Unique Vocabulary (Types):   ${String.format(Locale.US, "%,d", analysis.uniqueWords)}",
            "Type-Token Ratio (TTR):      ${String.format(Locale.US, "%.1f%%", analysis.typeTokenRatio * 100.0)}",
            "Excluded Stop-Word Tokens:   ${String.format(Locale.US, "%,d", analysis.excludedStopWordsCount)}",
            "Most Frequent Word:          $mostFreqText",
            "Hapax Legomena (1x words):   ${analysis.hapaxLegomenaCount} (${String.format(Locale.US, "%.1f%%", analysis.hapaxPercentageOfVocabulary)} of active vocabulary)",
            "Dis Legomena (2x words):     ${analysis.disLegomenaCount}"
        )

        for (line in statsLines) {
            canvas.drawText(line, margin, y, monoPaint)
            y += 14f
        }

        y += 10f
        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 20f

        // 2. Ranked Word-Frequency Concordance
        canvas.drawText("2. Ranked Word-Frequency Concordance", margin, y, sectionPaint)
        y += 16f

        canvas.drawText("RANK", margin, y, monoBoldPaint)
        canvas.drawText("WORD", margin + 55f, y, monoBoldPaint)
        canvas.drawText("FREQUENCY", margin + 240f, y, monoBoldPaint)
        canvas.drawText("% OF CORPUS", margin + 335f, y, monoBoldPaint)
        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 14f

        val entriesToRender = displayLimit.limitValue?.let { analysis.entries.take(it) }
            ?: analysis.entries

        for (entry in entriesToRender) {
            if (y > pageHeight - 60f) {
                startNewPage()
            }
            canvas.drawText(entry.rank.toString(), margin, y, monoPaint)
            canvas.drawText(entry.word.take(28), margin + 55f, y, monoPaint)
            canvas.drawText(entry.frequency.toString(), margin + 240f, y, monoPaint)
            canvas.drawText(
                String.format(Locale.US, "%.2f%%", entry.percentageOfTotal),
                margin + 335f,
                y,
                monoPaint
            )
            y += 13f
        }

        y += 16f
        if (y > pageHeight - 100f) {
            startNewPage()
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 20f

        // 3. Verbatim Extracted Transcription
        canvas.drawText("3. Verbatim Extracted Transcription", margin, y, sectionPaint)
        y += 16f

        val maxLineWidth = pageWidth - margin * 2
        val rawLines = doc.extractedText.lines()
        for (paragraph in rawLines) {
            if (paragraph.isBlank()) {
                y += 8f
                continue
            }
            val words = paragraph.split(" ")
            var currentLine = ""
            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (bodySerifPaint.measureText(candidate) > maxLineWidth) {
                    if (y > pageHeight - 50f) startNewPage()
                    canvas.drawText(currentLine, margin, y, bodySerifPaint)
                    y += 14f
                    currentLine = word
                } else {
                    currentLine = candidate
                }
            }
            if (currentLine.isNotEmpty()) {
                if (y > pageHeight - 50f) startNewPage()
                canvas.drawText(currentLine, margin, y, bodySerifPaint)
                y += 14f
            }
        }

        pdf.finishPage(currentPage)

        val baseName = doc.filename.substringBeforeLast('.').ifBlank { "document" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "${baseName}_lexcount_report.pdf")
        FileOutputStream(outFile).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()

        shareExportedFile(
            context = context,
            file = outFile,
            mimeType = "application/pdf",
            chooserTitle = "Export Lexcount PDF Report"
        )
    }

    private fun shareExportedFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
