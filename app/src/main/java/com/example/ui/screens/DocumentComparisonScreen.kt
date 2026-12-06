package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ArchivalDocument
import com.example.data.DocumentStatus
import com.example.domain.LexicalEngine
import com.example.domain.LexicalOptions
import com.example.domain.WordPresence
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LexcountColors
import com.example.ui.theme.SourceSerifFontFamily
import java.util.Locale

private enum class PresenceFilter(val label: String) {
    ALL("All Words"),
    BOTH("Shared Words"),
    ONLY_A("Only in Doc A"),
    ONLY_B("Only in Doc B")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentComparisonScreen(
    documents: List<ArchivalDocument>,
    options: LexicalOptions,
    onLoadSpecimens: () -> Unit,
    modifier: Modifier = Modifier
) {
    val analysedDocs = remember(documents) {
        documents.filter { it.status == DocumentStatus.ANALYSED && it.extractedText.isNotBlank() }
    }

    var docAId by remember(analysedDocs) {
        mutableStateOf(analysedDocs.firstOrNull()?.id.orEmpty())
    }
    var docBId by remember(analysedDocs) {
        mutableStateOf(
            analysedDocs.getOrNull(1)?.id ?: analysedDocs.firstOrNull()?.id.orEmpty()
        )
    }

    var filterPresence by remember { mutableStateOf(PresenceFilter.ALL) }
    var searchWord by remember { mutableStateOf("") }

    val selectedDocA = analysedDocs.find { it.id == docAId } ?: analysedDocs.firstOrNull()
    val selectedDocB = analysedDocs.find { it.id == docBId }
        ?: analysedDocs.getOrNull(1)
        ?: analysedDocs.firstOrNull()

    val comparisonResult = remember(selectedDocA, selectedDocB, options) {
        if (selectedDocA == null || selectedDocB == null) {
            null
        } else {
            val analysisA = LexicalEngine.analyzeTextFrequency(selectedDocA.extractedText, options)
            val analysisB = LexicalEngine.analyzeTextFrequency(selectedDocB.extractedText, options)
            LexicalEngine.compareDocuments(analysisA, analysisB)
        }
    }

    val filteredEntries by remember(comparisonResult, filterPresence, searchWord) {
        derivedStateOf {
            if (comparisonResult == null) return@derivedStateOf emptyList()
            var list = comparisonResult.entries
            list = when (filterPresence) {
                PresenceFilter.ALL -> list
                PresenceFilter.BOTH -> list.filter { it.presence == WordPresence.BOTH }
                PresenceFilter.ONLY_A -> list.filter { it.presence == WordPresence.ONLY_A }
                PresenceFilter.ONLY_B -> list.filter { it.presence == WordPresence.ONLY_B }
            }
            val q = searchWord.trim().lowercase(Locale.ROOT)
            if (q.isNotEmpty()) {
                list = list.filter { it.word.lowercase(Locale.ROOT).contains(q) }
            }
            list.take(50)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Compare Two Documents",
                    style = MaterialTheme.typography.displayMedium,
                    color = LexcountColors.InkPrimary
                )
                val docWord = if (analysedDocs.size == 1) "document" else "documents"
                Text(
                    text = "· ${analysedDocs.size} analysed $docWord",
                    style = MaterialTheme.typography.labelMedium,
                    color = LexcountColors.StoneMuted
                )
            }
            Text(
                text = "Compare word frequencies and shared vocabulary across two documents side by side.",
                style = MaterialTheme.typography.bodySmall,
                color = LexcountColors.StoneMuted
            )
        }

        if (analysedDocs.size < 2 || comparisonResult == null || selectedDocA == null || selectedDocB == null) {
            Surface(
                color = LexcountColors.AlabasterCard,
                border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                        contentDescription = null,
                        tint = LexcountColors.TerracottaDark,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "At Least Two Analysed Documents Needed",
                        style = MaterialTheme.typography.titleMedium,
                        color = LexcountColors.InkPrimary
                    )
                    Text(
                        text = "Upload and analyse a second document on the Shelf tab, or load the bundled sample documents below to compare two files immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LexcountColors.StoneMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onLoadSpecimens,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LexcountColors.TerracottaPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.testTag("compare_load_specimens_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Load Sample Documents")
                    }
                }
            }
        } else {
            // Document A & Document B Selectors Card
            Surface(
                color = LexcountColors.WarmSandSurface,
                border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DocumentDropdownSelector(
                        label = "Document A",
                        labelColor = LexcountColors.TerracottaDark,
                        selectedDoc = selectedDocA,
                        allDocs = analysedDocs,
                        onSelectDoc = { docAId = it.id },
                        testTag = "select_doc_a_dropdown"
                    )
                    DocumentDropdownSelector(
                        label = "Document B",
                        labelColor = LexcountColors.OxfordNavy,
                        selectedDoc = selectedDocB,
                        allDocs = analysedDocs,
                        onSelectDoc = { docBId = it.id },
                        testTag = "select_doc_b_dropdown"
                    )
                }
            }

            // 4-Metric Comparative Summary Strip
            Surface(
                color = LexcountColors.AlabasterCard,
                border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SummaryMetricCell(
                            label = "Shared Words",
                            value = comparisonResult.sharedVocabularyCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricCell(
                            label = "Only in Document A",
                            value = comparisonResult.onlyInACount.toString(),
                            valueColor = LexcountColors.TerracottaPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = LexcountColors.HairlineBorder)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SummaryMetricCell(
                            label = "Only in Document B",
                            value = comparisonResult.onlyInBCount.toString(),
                            valueColor = LexcountColors.OxfordNavy,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricCell(
                            label = "Vocabulary Overlap",
                            value = String.format(Locale.US, "%.1f%%", comparisonResult.jaccardSimilarity),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Comparative Filter & Table Card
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
                            value = searchWord,
                            onValueChange = { searchWord = it },
                            placeholder = { Text("Search comparative words...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search comparative words",
                                    tint = LexcountColors.StoneSubtle
                                )
                            },
                            trailingIcon = {
                                if (searchWord.isNotEmpty()) {
                                    IconButton(onClick = { searchWord = "" }) {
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
                                .testTag("comparison_search_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .background(LexcountColors.HairlineBorder, RoundedCornerShape(4.dp))
                                .padding(3.dp)
                        ) {
                            PresenceFilter.entries.forEach { tab ->
                                SegmentPillButton(
                                    text = tab.label,
                                    selected = filterPresence == tab,
                                    onClick = { filterPresence = tab },
                                    testTag = "filter_presence_${tab.name.lowercase()}"
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = LexcountColors.HairlineBorder)

                    // Table Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LexcountColors.AlabasterCard)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WORD",
                            style = MaterialTheme.typography.labelMedium,
                            color = LexcountColors.StoneMuted,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = "DOC A (%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = LexcountColors.TerracottaDark,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.95f)
                        )
                        Text(
                            text = "DOC B (%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = LexcountColors.OxfordNavy,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.95f)
                        )
                        Text(
                            text = "FOUND IN",
                            style = MaterialTheme.typography.labelMedium,
                            color = LexcountColors.StoneMuted,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    HorizontalDivider(color = LexcountColors.HairlineBorder)

                    if (filteredEntries.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching words in this comparison filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.StoneSubtle
                            )
                        }
                    } else {
                        filteredEntries.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.word,
                                    fontFamily = SourceSerifFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp,
                                    color = LexcountColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.1f)
                                )
                                Text(
                                    text = "${item.freqA} (${String.format(Locale.US, "%.1f%%", item.pctA)})",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = LexcountColors.TerracottaPrimary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.95f)
                                )
                                Text(
                                    text = "${item.freqB} (${String.format(Locale.US, "%.1f%%", item.pctB)})",
                                    fontFamily = IbmPlexMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = LexcountColors.OxfordNavy,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.95f)
                                )
                                val presenceLabel = when (item.presence) {
                                    WordPresence.BOTH -> "Both"
                                    WordPresence.ONLY_A -> "Doc A Only"
                                    WordPresence.ONLY_B -> "Doc B Only"
                                }
                                Text(
                                    text = presenceLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp,
                                    color = LexcountColors.StoneMuted,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                            HorizontalDivider(color = LexcountColors.BarTrackBg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentDropdownSelector(
    label: String,
    labelColor: Color,
    selectedDoc: ArchivalDocument,
    allDocs: List<ArchivalDocument>,
    onSelectDoc: (ArchivalDocument) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = labelColor
        )
        Box {
            Surface(
                color = LexcountColors.ParchmentBg,
                border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = true }
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedDoc.filename} (${selectedDoc.fileType.label})",
                        style = MaterialTheme.typography.titleSmall,
                        color = LexcountColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select document",
                        tint = LexcountColors.StoneMuted
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                allDocs.forEach { doc ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${doc.filename} (${doc.fileType.label})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectDoc(doc)
                        }
                    )
                }
            }
        }
    }
}
