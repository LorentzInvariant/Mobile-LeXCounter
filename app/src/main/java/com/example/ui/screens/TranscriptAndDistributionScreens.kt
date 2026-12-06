package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ArchivalDocument
import com.example.data.DocumentFileType
import com.example.domain.LexicalAnalysisResult
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LexcountColors
import com.example.ui.theme.SourceSerifFontFamily
import com.example.util.DocumentExportAndFileUtils
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtractedTextScreen(
    document: ArchivalDocument,
    onCopyFullText: () -> Unit,
    copiedText: Boolean,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var compareWithOriginal by remember { mutableStateOf(false) }
    var pdfPreviewBitmap by remember(document.id, document.localFilePath) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(document.id, document.localFilePath) {
        if (document.fileType == DocumentFileType.PDF && !document.localFilePath.isNullOrBlank()) {
            pdfPreviewBitmap = DocumentExportAndFileUtils.renderFirstPdfPagePreview(document.localFilePath)
        } else {
            pdfPreviewBitmap = null
        }
    }

    val matchCount by remember(searchQuery, document.extractedText) {
        derivedStateOf {
            val q = searchQuery.trim()
            if (q.isEmpty() || document.extractedText.isBlank()) {
                0
            } else {
                Regex(Regex.escape(q), RegexOption.IGNORE_CASE)
                    .findAll(document.extractedText)
                    .count()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header & Actions
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Extracted Text",
                    style = MaterialTheme.typography.displayMedium,
                    color = LexcountColors.InkPrimary
                )
                val pageWord = if (document.pageCount == 1) "page" else "pages"
                Text(
                    text = "· ${document.pageCount} $pageWord",
                    style = MaterialTheme.typography.labelMedium,
                    color = LexcountColors.StoneMuted
                )
            }
            Text(
                text = "Read, search, copy, or compare the diplomatic transcription alongside the original document.",
                style = MaterialTheme.typography.bodySmall,
                color = LexcountColors.StoneMuted
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { compareWithOriginal = !compareWithOriginal },
                    border = BorderStroke(
                        1.dp,
                        if (compareWithOriginal) LexcountColors.InkPrimary else LexcountColors.StrongBorder
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (compareWithOriginal) LexcountColors.InkPrimary else LexcountColors.ParchmentBg,
                        contentColor = if (compareWithOriginal) Color.White else LexcountColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("toggle_compare_original_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.VerticalSplit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (compareWithOriginal) "Single View" else "Compare with Original",
                        fontSize = 12.sp
                    )
                }

                OutlinedButton(
                    onClick = onCopyFullText,
                    border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LexcountColors.ParchmentBg,
                        contentColor = LexcountColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("copy_extracted_text_button")
                ) {
                    Icon(
                        imageVector = if (copiedText) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = if (copiedText) LexcountColors.ForestSuccess else LexcountColors.StoneMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copiedText) "Copied" else "Copy Text",
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Search Toolbar & Uncertain Words Banner
        Surface(
            color = LexcountColors.ParchmentBg,
            border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LexcountColors.WarmSandSurface)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search inside extracted text...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search within extracted text",
                                tint = LexcountColors.StoneSubtle
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transcript_search_input")
                    )

                    if (searchQuery.isNotBlank()) {
                        val matchWord = if (matchCount == 1) "match" else "matches"
                        Text(
                            text = "$matchCount $matchWord found",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = LexcountColors.TerracottaPrimary
                        )
                    }

                    if (document.uncertainSegments.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LexcountColors.AmberHighlightBg, RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Uncertain words warning",
                                tint = LexcountColors.AmberHighlightText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Uncertain words flagged: ${document.uncertainSegments.joinToString(", ")}",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 11.sp,
                                color = LexcountColors.AmberHighlightText
                            )
                        }
                    }
                }

                HorizontalDivider(color = LexcountColors.HairlineBorder)

                // Optional Original Document Comparison Pane
                if (compareWithOriginal) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LexcountColors.AlabasterCard)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Original Document (${document.filename})",
                                style = MaterialTheme.typography.titleSmall,
                                color = LexcountColors.StoneMuted
                            )
                            Text(
                                text = document.fileType.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = LexcountColors.StoneSubtle
                            )
                        }
                        HorizontalDivider(color = LexcountColors.HairlineBorder)

                        val localFile = document.localFilePath?.let { File(it) }
                        if (localFile != null && localFile.exists() && document.fileType != DocumentFileType.PDF) {
                            AsyncImage(
                                model = localFile,
                                contentDescription = "Original document ${document.filename}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(LexcountColors.ParchmentBg)
                            )
                        } else if (pdfPreviewBitmap != null) {
                            Image(
                                bitmap = pdfPreviewBitmap!!.asImageBitmap(),
                                contentDescription = "Original PDF ${document.filename}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White)
                            )
                        } else {
                            Surface(
                                color = LexcountColors.ParchmentBg,
                                border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Source Archival Specimen (${document.sourceDescription})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LexcountColors.TerracottaDark
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = document.pages.joinToString("\n\n"),
                                        fontFamily = SourceSerifFontFamily,
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp,
                                        color = LexcountColors.InkSecondary
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = LexcountColors.HairlineBorder)
                }

                // Verbatim Pages Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (document.pages.isEmpty() && document.extractedText.isBlank()) {
                        Text(
                            text = "No extracted text yet. Go to the Shelf tab and tap “Analyse Document” to extract text from this file.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = LexcountColors.StoneSubtle
                        )
                    } else {
                        val pagesToRender = if (document.pages.isNotEmpty()) {
                            document.pages
                        } else {
                            listOf(document.extractedText)
                        }

                        pagesToRender.forEachIndexed { pageIdx, pageContent ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Page ${pageIdx + 1} of ${document.pageCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LexcountColors.StoneSubtle
                                    )
                                }
                                HorizontalDivider(color = LexcountColors.HairlineBorder)

                                val paragraphs = pageContent
                                    .split(Regex("\\n\\s*\\n"))
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }

                                if (paragraphs.isEmpty()) {
                                    Text(
                                        text = "[No readable text detected on this page]",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontStyle = FontStyle.Italic,
                                        color = LexcountColors.StoneSubtle
                                    )
                                } else {
                                    paragraphs.forEach { para ->
                                        Text(
                                            text = buildHighlightedTranscriptParagraph(
                                                paragraph = para,
                                                query = searchQuery.trim()
                                            ),
                                            fontFamily = SourceSerifFontFamily,
                                            fontSize = 16.sp,
                                            lineHeight = 25.sp,
                                            color = LexcountColors.InkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildHighlightedTranscriptParagraph(
    paragraph: String,
    query: String
): AnnotatedString {
    if (query.isEmpty()) {
        val bracketRegex = Regex("""(\[[^\]]*\?[^\]]*\]|\[illegible\])""", RegexOption.IGNORE_CASE)
        return buildAnnotatedString {
            var lastIndex = 0
            for (match in bracketRegex.findAll(paragraph)) {
                if (match.range.first > lastIndex) {
                    append(paragraph.substring(lastIndex, match.range.first))
                }
                withStyle(
                    SpanStyle(
                        background = LexcountColors.AmberHighlightBg,
                        color = LexcountColors.AmberHighlightText,
                        fontFamily = IbmPlexMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                ) {
                    append(" ${match.value} ")
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < paragraph.length) {
                append(paragraph.substring(lastIndex))
            }
        }
    }

    val searchRegex = Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
    return buildAnnotatedString {
        var lastIndex = 0
        for (match in searchRegex.findAll(paragraph)) {
            if (match.range.first > lastIndex) {
                append(paragraph.substring(lastIndex, match.range.first))
            }
            withStyle(
                SpanStyle(
                    background = LexcountColors.TerracottaPrimary,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(match.value)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < paragraph.length) {
            append(paragraph.substring(lastIndex))
        }
    }
}

@Composable
fun FrequencyDistributionScreen(
    analysis: LexicalAnalysisResult,
    modifier: Modifier = Modifier
) {
    val maxBucketWords = remember(analysis.distributionBuckets) {
        analysis.distributionBuckets.maxOfOrNull { it.wordCount }?.coerceAtLeast(1) ?: 1
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Frequency Distribution & Vocabulary Stats",
                style = MaterialTheme.typography.displayMedium,
                color = LexcountColors.InkPrimary
            )
            Text(
                text = "See how many words occur once (Hapax legomena), twice (Dis legomena), or frequently across the document.",
                style = MaterialTheme.typography.bodySmall,
                color = LexcountColors.StoneMuted
            )
        }

        // 4 Key Distribution Metrics Card
        Surface(
            color = LexcountColors.AlabasterCard,
            border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(modifier = Modifier.fillMaxWidth()) {
                    SummaryMetricCell(
                        label = "Words Occurring Once",
                        value = String.format(Locale.US, "%,d", analysis.hapaxLegomenaCount),
                        subtitle = "Appear only 1 time",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCell(
                        label = "Words Occurring Twice",
                        value = String.format(Locale.US, "%,d", analysis.disLegomenaCount),
                        subtitle = "Appear 2 times",
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = LexcountColors.HairlineBorder)
                Row(modifier = Modifier.fillMaxWidth()) {
                    SummaryMetricCell(
                        label = "Single-Use Vocabulary %",
                        value = String.format(Locale.US, "%.1f%%", analysis.hapaxPercentageOfVocabulary),
                        valueColor = LexcountColors.TerracottaPrimary,
                        subtitle = "Share of vocabulary used once",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCell(
                        label = "Unique-to-Total Ratio",
                        value = String.format(Locale.US, "%.1f%%", analysis.typeTokenRatio * 100.0),
                        valueColor = LexcountColors.OxfordNavy,
                        subtitle = "${analysis.uniqueWords} unique / ${analysis.totalWords} total",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 6-Tier Word Occurrence Breakdown Card
        Surface(
            color = LexcountColors.ParchmentBg,
            border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LexcountColors.WarmSandSurface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Word Occurrence Breakdown",
                        style = MaterialTheme.typography.titleSmall,
                        color = LexcountColors.InkPrimary
                    )
                    Text(
                        text = "${analysis.displayedUniqueWords} unique words analysed",
                        style = MaterialTheme.typography.labelMedium,
                        color = LexcountColors.StoneSubtle
                    )
                }
                HorizontalDivider(color = LexcountColors.HairlineBorder)

                analysis.distributionBuckets.forEachIndexed { idx, bucket ->
                    val barFraction = if (bucket.wordCount > 0) {
                        (bucket.wordCount.toFloat() / maxBucketWords.toFloat()).coerceIn(0.04f, 1f)
                    } else 0f

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val timeWord = if (bucket.occurrences == "1") "time" else "times"
                            Text(
                                text = "${bucket.occurrences} $timeWord",
                                style = MaterialTheme.typography.titleSmall,
                                color = LexcountColors.InkPrimary
                            )
                            val wordLabel = if (bucket.wordCount == 1) "word" else "words"
                            Text(
                                text = "${bucket.wordCount} $wordLabel (${String.format(Locale.US, "%.1f%%", bucket.percentageOfVocabulary)})",
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 12.sp,
                                color = LexcountColors.StoneMuted
                            )
                        }

                        // Navy Progress Bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(LexcountColors.BarTrackBg)
                        ) {
                            if (barFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(barFraction)
                                        .background(LexcountColors.OxfordNavy.copy(alpha = 0.82f))
                                )
                            }
                        }

                        // Examples Row
                        if (bucket.examples.isNotEmpty()) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            color = LexcountColors.StoneSubtle,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 11.sp
                                        )
                                    ) {
                                        append("Examples: ")
                                    }
                                    withStyle(
                                        SpanStyle(
                                            fontFamily = SourceSerifFontFamily,
                                            color = LexcountColors.StoneMuted,
                                            fontSize = 13.sp
                                        )
                                    ) {
                                        append(bucket.examples.joinToString(", "))
                                    }
                                }
                            )
                        } else {
                            Text(
                                text = "Examples: None",
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                color = LexcountColors.StoneSubtle
                            )
                        }
                    }

                    if (idx < analysis.distributionBuckets.lastIndex) {
                        HorizontalDivider(color = LexcountColors.BarTrackBg)
                    }
                }
            }
        }
    }
}
