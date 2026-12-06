package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ArchivalDocument
import com.example.domain.DisplayLimit
import com.example.domain.HyphenStrategy
import com.example.domain.LexicalAnalysisResult
import com.example.domain.LexicalOptions
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LexcountColors
import com.example.ui.theme.SourceSerifFontFamily
import java.util.Locale

private enum class ConcordanceSortColumn {
    FREQUENCY,
    ALPHABETICAL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConcordanceScreen(
    document: ArchivalDocument,
    analysis: LexicalAnalysisResult,
    options: LexicalOptions,
    onChangeOptions: (LexicalOptions) -> Unit,
    displayLimit: DisplayLimit,
    onChangeDisplayLimit: (DisplayLimit) -> Unit,
    onExportCsv: () -> Unit,
    onExportTxt: () -> Unit,
    onExportPdf: () -> Unit,
    onCopyTable: () -> Unit,
    copiedTable: Boolean,
    onViewExtractedText: () -> Unit = {},
    onAnalyseAnotherPage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(ConcordanceSortColumn.FREQUENCY) }
    var sortDescending by remember { mutableStateOf(true) }
    var showTopChart by remember { mutableStateOf(true) }

    val topChartEntries = remember(analysis.entries) {
        analysis.entries.take(10)
    }
    val maxFrequency = remember(topChartEntries) {
        topChartEntries.firstOrNull()?.frequency?.coerceAtLeast(1) ?: 1
    }

    val filteredAndSortedEntries by remember(
        analysis.entries,
        searchQuery,
        sortBy,
        sortDescending,
        displayLimit
    ) {
        derivedStateOf {
            val query = searchQuery.trim().lowercase(Locale.ROOT)
            val filtered = if (query.isEmpty()) {
                analysis.entries
            } else {
                analysis.entries.filter { it.word.lowercase(Locale.ROOT).contains(query) }
            }

            val sorted = when (sortBy) {
                ConcordanceSortColumn.FREQUENCY -> {
                    if (sortDescending) {
                        filtered.sortedWith(compareByDescending<com.example.domain.WordFrequencyEntry> { it.frequency }.thenBy { it.word })
                    } else {
                        filtered.sortedWith(compareBy<com.example.domain.WordFrequencyEntry> { it.frequency }.thenBy { it.word })
                    }
                }
                ConcordanceSortColumn.ALPHABETICAL -> {
                    if (!sortDescending) {
                        filtered.sortedBy { it.word }
                    } else {
                        filtered.sortedByDescending { it.word }
                    }
                }
            }

            displayLimit.limitValue?.let { sorted.take(it) } ?: sorted
        }
    }

    fun toggleSort(column: ConcordanceSortColumn) {
        if (sortBy == column) {
            sortDescending = !sortDescending
        } else {
            sortBy = column
            sortDescending = (column == ConcordanceSortColumn.FREQUENCY)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section Header & Export Action Strip
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Word Frequency Results",
                style = MaterialTheme.typography.displayMedium,
                color = LexcountColors.InkPrimary
            )
            Text(
                text = "Showing ranked word counts for ${document.filename}, ordered from most frequent to least frequent.",
                style = MaterialTheme.typography.bodySmall,
                color = LexcountColors.StoneMuted
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportCsv,
                    border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LexcountColors.WarmSandSurface,
                        contentColor = LexcountColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("export_csv_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.TableChart,
                        contentDescription = null,
                        tint = LexcountColors.TerracottaPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.btn_export_csv), fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onExportTxt,
                    border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LexcountColors.WarmSandSurface,
                        contentColor = LexcountColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("export_txt_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = LexcountColors.OxfordNavy,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.btn_export_txt), fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onCopyTable,
                    border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LexcountColors.WarmSandSurface,
                        contentColor = LexcountColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("copy_table_button")
                ) {
                    Icon(
                        imageVector = if (copiedTable) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = if (copiedTable) LexcountColors.ForestSuccess else LexcountColors.StoneMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copiedTable) "Copied" else stringResource(R.string.btn_copy_table),
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = onExportPdf,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LexcountColors.InkPrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("export_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.btn_export_pdf), fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onViewExtractedText,
                    border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LexcountColors.ParchmentBg,
                        contentColor = LexcountColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("view_extracted_text_button")
                ) {
                    Text(text = "View Extracted Text", fontSize = 12.sp)
                }

                Button(
                    onClick = onAnalyseAnotherPage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LexcountColors.TerracottaPrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.testTag("analyse_another_page_button")
                ) {
                    Text(text = "Analyse Another Page", fontSize = 12.sp)
                }
            }
        }

        // 5-Metric Summary Grid
        Surface(
            color = LexcountColors.AlabasterCard,
            border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val stopFilterEnabled = !options.includeStopWords
            Column {
                Row(modifier = Modifier.fillMaxWidth()) {
                    SummaryMetricCell(
                        label = if (stopFilterEnabled) "Original Total Words" else "Total Words",
                        value = String.format(Locale.US, "%,d", analysis.totalWords),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCell(
                        label = if (stopFilterEnabled) "Unique Words (Filtered)" else "Unique Words",
                        value = if (stopFilterEnabled) {
                            "${String.format(Locale.US, "%,d", analysis.displayedUniqueWords)} / ${String.format(Locale.US, "%,d", analysis.uniqueWords)}"
                        } else {
                            String.format(Locale.US, "%,d", analysis.uniqueWords)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = LexcountColors.HairlineBorder)
                Row(modifier = Modifier.fillMaxWidth()) {
                    SummaryMetricCell(
                        label = if (stopFilterEnabled) "Filtered Word Count" else "Pages Processed",
                        value = if (stopFilterEnabled) {
                            String.format(Locale.US, "%,d", analysis.displayedTotalWords)
                        } else {
                            document.pageCount.toString()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCell(
                        label = "Stop Words Excluded",
                        value = if (stopFilterEnabled) {
                            String.format(Locale.US, "%,d", analysis.excludedStopWordsCount)
                        } else {
                            "Off"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = LexcountColors.HairlineBorder)
                SummaryMetricCell(
                    label = "Most Frequent Word",
                    value = analysis.mostFrequentWord?.let { "“${it.word}” (${it.frequency})" } ?: "—",
                    valueColor = LexcountColors.TerracottaPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Collapsible Top 10 Words Bar Chart
        if (topChartEntries.isNotEmpty()) {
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
                            .background(LexcountColors.AlabasterCard)
                            .clickable { showTopChart = !showTopChart }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("toggle_top_chart_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = null,
                                tint = LexcountColors.TerracottaPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Top ${topChartEntries.size} Most Frequent Words",
                                style = MaterialTheme.typography.titleSmall,
                                color = LexcountColors.InkPrimary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (showTopChart) "Hide Chart" else "Show Chart",
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.StoneMuted
                            )
                            Icon(
                                imageVector = if (showTopChart) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = LexcountColors.StoneMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showTopChart) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            topChartEntries.forEach { item ->
                                val fraction = (item.frequency.toFloat() / maxFrequency.toFloat())
                                    .coerceIn(0.05f, 1f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "#${item.rank}",
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = LexcountColors.StoneSubtle,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(26.dp)
                                    )
                                    Text(
                                        text = item.word,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LexcountColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(92.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(LexcountColors.BarTrackBg)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(fraction)
                                                .background(LexcountColors.TerracottaPrimary.copy(alpha = 0.85f))
                                        )
                                    }
                                    Text(
                                        text = "${item.frequency} (${String.format(Locale.US, "%.1f%%", item.percentageOfTotal)})",
                                        fontFamily = IbmPlexMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = LexcountColors.InkSecondary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(74.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search, Sort, Row Limit, & Tokenization Controls Card + Concordance Table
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Word Search Field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search for a word...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search words",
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
                            .testTag("concordance_search_input")
                    )

                    // Sort Mode & Row Limit Controls
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Sort Mode Segment
                        Row(
                            modifier = Modifier
                                .background(LexcountColors.HairlineBorder, RoundedCornerShape(4.dp))
                                .padding(2.dp)
                        ) {
                            val freqActive = sortBy == ConcordanceSortColumn.FREQUENCY
                            val freqArrow = if (freqActive) (if (sortDescending) " ↓" else " ↑") else ""
                            SegmentPillButton(
                                text = "Frequency$freqArrow",
                                selected = freqActive,
                                onClick = { toggleSort(ConcordanceSortColumn.FREQUENCY) },
                                testTag = "sort_frequency_button"
                            )
                            val alphaActive = sortBy == ConcordanceSortColumn.ALPHABETICAL
                            val alphaArrow = if (alphaActive) (if (!sortDescending) " A→Z" else " Z→A") else ""
                            SegmentPillButton(
                                text = "Alphabetical$alphaArrow",
                                selected = alphaActive,
                                onClick = { toggleSort(ConcordanceSortColumn.ALPHABETICAL) },
                                testTag = "sort_alphabetical_button"
                            )
                        }

                        // Display Limit Selector (10, 25, 50, 100, All)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Show:",
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.StoneMuted
                            )
                            Row(
                                modifier = Modifier
                                    .background(LexcountColors.HairlineBorder, RoundedCornerShape(4.dp))
                                    .padding(2.dp)
                            ) {
                                DisplayLimit.entries.forEach { limitOption ->
                                    val selected = displayLimit == limitOption
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                if (selected) LexcountColors.InkPrimary else Color.Transparent
                                            )
                                            .clickable { onChangeDisplayLimit(limitOption) }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                            .testTag("limit_${limitOption.label}")
                                    ) {
                                        Text(
                                            text = limitOption.label,
                                            fontFamily = IbmPlexMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = if (selected) Color.White else LexcountColors.StoneMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = LexcountColors.HairlineBorder)

                    // Tokenization & Stop Words Toggles
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onChangeOptions(options.copy(includeStopWords = !options.includeStopWords))
                                }
                                .testTag("toggle_stop_words_row")
                        ) {
                            Checkbox(
                                checked = !options.includeStopWords,
                                onCheckedChange = { exclude ->
                                    onChangeOptions(options.copy(includeStopWords = !exclude))
                                },
                                colors = CheckboxDefaults.colors(checkedColor = LexcountColors.TerracottaPrimary)
                            )
                            Text(
                                text = "Exclude common English words",
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.InkPrimary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onChangeOptions(options.copy(caseSensitive = !options.caseSensitive))
                                }
                                .testTag("toggle_case_sensitive_row")
                        ) {
                            Checkbox(
                                checked = options.caseSensitive,
                                onCheckedChange = {
                                    onChangeOptions(options.copy(caseSensitive = it))
                                },
                                colors = CheckboxDefaults.colors(checkedColor = LexcountColors.TerracottaPrimary)
                            )
                            Text(
                                text = "Case-Sensitive",
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.InkPrimary
                            )
                        }

                        // Hyphen Strategy Selector
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                        ) {
                            Text(
                                text = "Hyphenated words:",
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.StoneMuted
                            )
                            Row(
                                modifier = Modifier
                                    .background(LexcountColors.HairlineBorder, RoundedCornerShape(4.dp))
                                    .padding(2.dp)
                            ) {
                                SegmentPillButton(
                                    text = "Keep together",
                                    selected = options.hyphenStrategy == HyphenStrategy.PRESERVE,
                                    onClick = {
                                        onChangeOptions(options.copy(hyphenStrategy = HyphenStrategy.PRESERVE))
                                    },
                                    testTag = "hyphen_preserve_button"
                                )
                                SegmentPillButton(
                                    text = "Split words",
                                    selected = options.hyphenStrategy == HyphenStrategy.SPLIT,
                                    onClick = {
                                        onChangeOptions(options.copy(hyphenStrategy = HyphenStrategy.SPLIT))
                                    },
                                    testTag = "hyphen_split_button"
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = LexcountColors.HairlineBorder)

                // Table Column Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LexcountColors.AlabasterCard)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RANK",
                        style = MaterialTheme.typography.labelMedium,
                        color = LexcountColors.StoneMuted,
                        modifier = Modifier.width(44.dp)
                    )
                    Text(
                        text = "WORD",
                        style = MaterialTheme.typography.labelMedium,
                        color = LexcountColors.StoneMuted,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { toggleSort(ConcordanceSortColumn.ALPHABETICAL) }
                    )
                    Text(
                        text = "FREQ",
                        style = MaterialTheme.typography.labelMedium,
                        color = LexcountColors.StoneMuted,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .width(56.dp)
                            .clickable { toggleSort(ConcordanceSortColumn.FREQUENCY) }
                    )
                    Text(
                        text = "% OF TOTAL",
                        style = MaterialTheme.typography.labelMedium,
                        color = LexcountColors.StoneMuted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(86.dp)
                    )
                }
                HorizontalDivider(color = LexcountColors.HairlineBorder)

                if (filteredAndSortedEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No words found matching your search or filter settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LexcountColors.StoneSubtle
                        )
                    }
                } else {
                    filteredAndSortedEntries.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.rank.toString(),
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 12.sp,
                                color = LexcountColors.StoneSubtle,
                                modifier = Modifier.width(44.dp)
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.word,
                                    fontFamily = SourceSerifFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    color = LexcountColors.InkPrimary
                                )
                                if (entry.isStopWord) {
                                    Text(
                                        text = " · stop",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LexcountColors.StoneSubtle
                                    )
                                }
                            }
                            Text(
                                text = String.format(Locale.US, "%,d", entry.frequency),
                                fontFamily = IbmPlexMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = LexcountColors.InkPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(56.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f%%", entry.percentageOfTotal),
                                fontFamily = IbmPlexMonoFontFamily,
                                fontSize = 12.sp,
                                color = LexcountColors.StoneMuted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(86.dp)
                            )
                        }
                        HorizontalDivider(color = LexcountColors.BarTrackBg)
                    }
                }

                // Footer Metadata Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LexcountColors.AlabasterCard)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Showing ${filteredAndSortedEntries.size} of ${analysis.displayedUniqueWords} unique words",
                        style = MaterialTheme.typography.bodySmall,
                        color = LexcountColors.StoneMuted
                    )
                    Text(
                        text = "Words with equal counts are ordered alphabetically (A–Z)",
                        style = MaterialTheme.typography.labelSmall,
                        color = LexcountColors.StoneSubtle
                    )
                }
            }
        }
    }
}

@Composable
fun SummaryMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = LexcountColors.InkPrimary,
    subtitle: String? = null
) {
    Column(
        modifier = modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LexcountColors.StoneSubtle
        )
        Text(
            text = value,
            fontFamily = FrauncesFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LexcountColors.StoneMuted
            )
        }
    }
}

@Composable
fun SegmentPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) LexcountColors.ParchmentBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontSize = 12.sp,
            color = if (selected) LexcountColors.InkPrimary else LexcountColors.StoneMuted
        )
    }
}
