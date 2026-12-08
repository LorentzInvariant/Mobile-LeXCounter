package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ArchivalDocument
import com.example.data.DocumentFileType
import com.example.data.DocumentStatus
import com.example.ui.ProcessingStage
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.IbmPlexMonoFontFamily
import com.example.ui.theme.LexcountColors
import com.example.ui.theme.SourceSerifFontFamily
import com.example.util.AppCheckStatusTracker
import com.example.util.DocumentExportAndFileUtils
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentShelfScreen(
    documents: List<ArchivalDocument>,
    activeDocument: ArchivalDocument?,
    processingDocId: String?,
    processingStage: ProcessingStage,
    processingPageProgress: String? = null,
    uploadError: String?,
    onSelectDocument: (String) -> Unit,
    onRemoveDocument: (String) -> Unit,
    onAnalyseDocument: (ArchivalDocument) -> Unit,
    onBrowseFilesClick: () -> Unit,
    onReplaceFileClick: () -> Unit,
    onScanCameraClick: () -> Unit,
    onCreateDirectTextDocument: (title: String, text: String, isHandwritten: Boolean) -> Unit,
    onLoadSpecimens: () -> Unit,
    onDismissError: () -> Unit,
    onOpenConcordance: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedPreview by remember { mutableStateOf(false) }
    var showDirectTextModal by remember { mutableStateOf(false) }
    var showDiagnosticsDetail by remember { mutableStateOf(false) }
    val appCheckDiagnostics by AppCheckStatusTracker.diagnostics.collectAsStateWithLifecycle()
    var pdfFirstPageBitmap by remember(activeDocument?.id, activeDocument?.localFilePath) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(activeDocument?.id, activeDocument?.localFilePath) {
        if (activeDocument?.fileType == DocumentFileType.PDF && !activeDocument.localFilePath.isNullOrBlank()) {
            pdfFirstPageBitmap = DocumentExportAndFileUtils.renderFirstPdfPagePreview(activeDocument.localFilePath)
        } else {
            pdfFirstPageBitmap = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Archival Hero Banner Card + On-Device OCR & App Check Diagnostics Badge
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = LexcountColors.AlabasterCard,
            border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Image(
                    painter = painterResource(id = R.drawable.img_archival_banner_1796542895954),
                    contentDescription = stringResource(R.string.cd_archival_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
                )
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Document Word-Frequency Analyser",
                        style = MaterialTheme.typography.displayMedium,
                        color = LexcountColors.InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Upload an image or PDF of printed or handwritten text, scan a physical page with your camera, or paste manuscript text directly to extract its words and rank them by frequency.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LexcountColors.StoneMuted
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = LexcountColors.ParchmentBg,
                        border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDiagnosticsDetail = !showDiagnosticsDetail }
                            .testTag("app_check_diagnostics_badge")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (appCheckDiagnostics.isHealthy) {
                                            Icons.Default.CheckCircle
                                        } else {
                                            Icons.Default.ErrorOutline
                                        },
                                        contentDescription = "OCR Attestation Status",
                                        tint = if (appCheckDiagnostics.isHealthy) {
                                            LexcountColors.ForestSuccess
                                        } else {
                                            LexcountColors.ErrorIcon
                                        },
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "OCR Attestation: ${appCheckDiagnostics.modeLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LexcountColors.InkPrimary
                                    )
                                }
                                Text(
                                    text = appCheckDiagnostics.environmentLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LexcountColors.TerracottaDark
                                )
                            }

                            AnimatedVisibility(visible = showDiagnosticsDetail) {
                                Column(modifier = Modifier.padding(top = 6.dp)) {
                                    HorizontalDivider(color = LexcountColors.HairlineBorder)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = appCheckDiagnostics.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LexcountColors.StoneMuted
                                    )
                                    Text(
                                        text = "Package: ${appCheckDiagnostics.packageName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LexcountColors.StoneSubtle,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Validation Error Alert Banner
        AnimatedVisibility(visible = !uploadError.isNullOrBlank()) {
            Surface(
                color = LexcountColors.ErrorBg,
                border = BorderStroke(1.dp, LexcountColors.ErrorBorder),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Error",
                            tint = LexcountColors.ErrorIcon,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = uploadError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = LexcountColors.ErrorText
                        )
                    }
                    TextButton(
                        onClick = onDismissError,
                        modifier = Modifier.testTag("dismiss_error_button")
                    ) {
                        Text(
                            text = "Dismiss",
                            fontFamily = IbmPlexMonoFontFamily,
                            fontSize = 11.sp,
                            color = LexcountColors.ErrorText
                        )
                    }
                }
            }
        }

        // Primary Document Input & Capture Actions Card
        Surface(
            color = LexcountColors.AlabasterCard,
            border = BorderStroke(1.dp, LexcountColors.DashedBorder),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.UploadFile,
                    contentDescription = "Add Document",
                    tint = LexcountColors.TerracottaDark,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Add Printed or Handwritten Document",
                    style = MaterialTheme.typography.titleMedium,
                    color = LexcountColors.InkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Supports JPG, JPEG, PNG, PDF, Camera Page Scans, and Direct Text",
                    style = MaterialTheme.typography.labelMedium,
                    color = LexcountColors.StoneMuted
                )
                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onBrowseFilesClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LexcountColors.TerracottaPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.testTag("browse_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.btn_browse_files), fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = onScanCameraClick,
                        border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = LexcountColors.ParchmentBg,
                            contentColor = LexcountColors.InkPrimary
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.testTag("scan_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = LexcountColors.TerracottaPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.btn_scan_camera), fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { showDirectTextModal = true },
                        border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = LexcountColors.ParchmentBg,
                            contentColor = LexcountColors.InkPrimary
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.testTag("paste_text_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditNote,
                            contentDescription = null,
                            tint = LexcountColors.OxfordNavy,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.btn_paste_text), fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = onLoadSpecimens,
                        border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = LexcountColors.ParchmentBg,
                            contentColor = LexcountColors.TerracottaDark
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.testTag("load_specimens_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.btn_load_specimens), fontSize = 12.sp)
                    }
                }
            }
        }

        // Your Documents Shelf List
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
                        text = "Your Documents (${documents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = LexcountColors.StoneMuted
                    )
                    Text(
                        text = "Tap to select",
                        style = MaterialTheme.typography.labelSmall,
                        color = LexcountColors.StoneSubtle
                    )
                }
                HorizontalDivider(color = LexcountColors.HairlineBorder)

                if (documents.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No documents in corpus yet. Browse files, scan a page, or load sample documents above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LexcountColors.StoneSubtle
                        )
                    }
                } else {
                    documents.forEachIndexed { index, doc ->
                        val isSelected = doc.id == activeDocument?.id
                        val isProcessing = processingDocId == doc.id

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) LexcountColors.WarmSandSurface else Color.Transparent
                                )
                                .clickable { onSelectDocument(doc.id) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("doc_item_${doc.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when (doc.fileType) {
                                        DocumentFileType.PDF -> Icons.Default.Description
                                        DocumentFileType.TEXT -> Icons.Default.EditNote
                                        else -> Icons.Default.Image
                                    },
                                    contentDescription = doc.fileType.label,
                                    tint = when (doc.fileType) {
                                        DocumentFileType.PDF -> LexcountColors.TerracottaPrimary
                                        DocumentFileType.TEXT -> LexcountColors.TerracottaDark
                                        else -> LexcountColors.OxfordNavy
                                    },
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.filename,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LexcountColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val statusText = when {
                                        isProcessing -> "Processing..."
                                        doc.status == DocumentStatus.ANALYSED -> "Done (${doc.pageCount}p)"
                                        doc.status == DocumentStatus.ERROR -> "Error"
                                        else -> "Ready to Analyse"
                                    }
                                    Text(
                                        text = "${doc.fileType.label} · ${DocumentExportAndFileUtils.formatFileSize(doc.fileSizeBytes)} · $statusText",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LexcountColors.StoneMuted
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onRemoveDocument(doc.id) },
                                modifier = Modifier.testTag("remove_doc_${doc.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove ${doc.filename}",
                                    tint = LexcountColors.StoneSubtle,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (index < documents.lastIndex) {
                            HorizontalDivider(color = LexcountColors.HairlineBorder)
                        }
                    }
                }
            }
        }

        // Selected Document Inspector & 4-Stage OCR Analyser Card
        if (activeDocument != null) {
            Surface(
                color = LexcountColors.AlabasterCard,
                border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SELECTED FILE · ${activeDocument.fileType.label} · ${DocumentExportAndFileUtils.formatFileSize(activeDocument.fileSizeBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = LexcountColors.StoneMuted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = activeDocument.filename,
                                style = MaterialTheme.typography.headlineMedium,
                                color = LexcountColors.InkPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { expandedPreview = !expandedPreview },
                            border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = LexcountColors.ParchmentBg,
                                contentColor = LexcountColors.InkPrimary
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.testTag("toggle_preview_button")
                        ) {
                            Icon(
                                imageVector = if (expandedPreview) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (expandedPreview) "Collapse Preview" else "Expand Preview",
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = onReplaceFileClick,
                            border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = LexcountColors.ParchmentBg,
                                contentColor = LexcountColors.StoneMuted
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.testTag("replace_file_button")
                        ) {
                            Text(text = "Replace File", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = LexcountColors.HairlineBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Document Preview Container
                    Surface(
                        color = LexcountColors.ParchmentBg,
                        border = BorderStroke(1.dp, LexcountColors.HairlineBorder),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Document Preview",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LexcountColors.StoneSubtle
                                )
                                Text(
                                    text = activeDocument.sourceDescription,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LexcountColors.StoneSubtle
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = LexcountColors.HairlineBorder)
                            Spacer(modifier = Modifier.height(10.dp))

                            val localFile = activeDocument.localFilePath?.let { File(it) }
                            if (localFile != null && localFile.exists() && activeDocument.fileType != DocumentFileType.PDF) {
                                AsyncImage(
                                    model = localFile,
                                    contentDescription = "Preview of ${activeDocument.filename}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = if (expandedPreview) 380.dp else 180.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(LexcountColors.WarmSandSurface)
                                )
                            } else if (pdfFirstPageBitmap != null) {
                                Image(
                                    bitmap = pdfFirstPageBitmap!!.asImageBitmap(),
                                    contentDescription = "PDF Page 1 Preview of ${activeDocument.filename}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = if (expandedPreview) 380.dp else 180.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White)
                                )
                            } else {
                                val previewText = if (expandedPreview) {
                                    activeDocument.pages.joinToString("\n\n")
                                } else {
                                    activeDocument.pages.firstOrNull()
                                        ?: "Document ready. Tap \"Analyse Document\" below to extract text and count word frequencies."
                                }
                                Text(
                                    text = previewText,
                                    fontFamily = SourceSerifFontFamily,
                                    fontSize = 14.sp,
                                    lineHeight = 21.sp,
                                    color = LexcountColors.InkSecondary,
                                    maxLines = if (expandedPreview) Int.MAX_VALUE else 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 4-Stage Processing Indicator
                    if (processingDocId == activeDocument.id && processingStage != ProcessingStage.IDLE) {
                        Spacer(modifier = Modifier.height(12.dp))
                        ProcessingStagesCard(
                            currentStage = processingStage,
                            pageProgressDetail = processingPageProgress
                        )
                    }

                    // Error Message if Document Analysis Failed
                    if (activeDocument.status == DocumentStatus.ERROR && !activeDocument.errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = LexcountColors.ErrorBg,
                            border = BorderStroke(1.dp, LexcountColors.ErrorBorder),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Error: ${activeDocument.errorMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.ErrorText,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = LexcountColors.HairlineBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Status & Action Footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (activeDocument.status == DocumentStatus.ANALYSED) {
                                val pageWord = if (activeDocument.pageCount == 1) "page" else "pages"
                                val uncertainNote = if (activeDocument.uncertainSegments.isNotEmpty()) {
                                    " · ${activeDocument.uncertainSegments.size} uncertain word(s)"
                                } else ""
                                Text(
                                    text = "Status: Analysed · ${activeDocument.pageCount} $pageWord$uncertainNote",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LexcountColors.ForestSuccess,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Text(
                                    text = "Status: Ready to Analyse",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LexcountColors.TerracottaPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onAnalyseDocument(activeDocument) },
                            enabled = processingDocId != activeDocument.id,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LexcountColors.TerracottaPrimary,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analyse_document_button")
                        ) {
                            val label = when {
                                processingDocId == activeDocument.id -> stringResource(R.string.btn_analysing)
                                activeDocument.status == DocumentStatus.ANALYSED -> stringResource(R.string.btn_analyse_again)
                                else -> stringResource(R.string.btn_analyse_document)
                            }
                            Text(text = label, fontSize = 12.sp)
                        }

                        if (activeDocument.status == DocumentStatus.ANALYSED) {
                            OutlinedButton(
                                onClick = onOpenConcordance,
                                border = BorderStroke(1.dp, LexcountColors.InkPrimary),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = LexcountColors.InkPrimary,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.testTag("open_concordance_button")
                            ) {
                                Text(text = "Results", fontSize = 12.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDirectTextModal) {
        DirectTextEntryDialog(
            onDismiss = { showDirectTextModal = false },
            onConfirm = { title, text, isHandwritten ->
                showDirectTextModal = false
                onCreateDirectTextDocument(title, text, isHandwritten)
            }
        )
    }
}

@Composable
private fun ProcessingStagesCard(
    currentStage: ProcessingStage,
    pageProgressDetail: String? = null
) {
    val stages = listOf(
        ProcessingStage.READING,
        ProcessingStage.EXTRACTING,
        ProcessingStage.IDENTIFYING,
        ProcessingStage.CALCULATING
    )
    val activeIdx = stages.indexOf(currentStage).coerceAtLeast(0)

    Surface(
        color = LexcountColors.ParchmentBg,
        border = BorderStroke(1.dp, LexcountColors.StrongBorder),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = LexcountColors.TerracottaPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Processing Document...",
                        style = MaterialTheme.typography.titleSmall,
                        color = LexcountColors.TerracottaPrimary
                    )
                }
                Text(
                    text = "Step ${activeIdx + 1} of 4",
                    style = MaterialTheme.typography.labelMedium,
                    color = LexcountColors.StoneMuted
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            stages.forEachIndexed { idx, stage ->
                val isDone = idx < activeIdx
                val isCurrent = idx == activeIdx
                val bgColor = when {
                    isCurrent -> LexcountColors.TerracottaPrimary.copy(alpha = 0.08f)
                    isDone -> LexcountColors.WarmSandSurface
                    else -> LexcountColors.ParchmentBg
                }
                val borderColor = when {
                    isCurrent -> LexcountColors.TerracottaPrimary
                    isDone -> LexcountColors.StrongBorder
                    else -> LexcountColors.HairlineBorder
                }

                val displayDetail = if (stage == ProcessingStage.EXTRACTING && !pageProgressDetail.isNullOrBlank()) {
                    pageProgressDetail
                } else {
                    stage.detail
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                        .background(bgColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stage.stepNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCurrent) LexcountColors.TerracottaPrimary else LexcountColors.StoneSubtle
                        )
                        Column {
                            Text(
                                text = stage.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = LexcountColors.InkPrimary
                            )
                            Text(
                                text = displayDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = LexcountColors.StoneMuted
                            )
                        }
                    }

                    if (isDone) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Completed",
                            tint = LexcountColors.ForestSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (isCurrent) {
                        CircularProgressIndicator(
                            color = LexcountColors.TerracottaPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectTextEntryDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, text: String, isHandwritten: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("Archival_Transcription_Folio.txt") }
    var text by remember { mutableStateOf("") }
    var isHandwritten by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = LexcountColors.ParchmentBg,
            border = BorderStroke(1.dp, LexcountColors.StrongBorder),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Paste or Type Manuscript Text",
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 19.sp,
                    color = LexcountColors.InkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Enter diplomatic transcription text directly. You can include [word?] or [illegible] annotations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LexcountColors.StoneMuted
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title / Filename") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_text_title_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Verbatim Manuscript Text") },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_text_body_input")
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { isHandwritten = !isHandwritten }
                ) {
                    Checkbox(
                        checked = isHandwritten,
                        onCheckedChange = { isHandwritten = it },
                        colors = CheckboxDefaults.colors(checkedColor = LexcountColors.TerracottaPrimary)
                    )
                    Text(
                        text = "Mark as handwritten source manuscript",
                        style = MaterialTheme.typography.bodySmall,
                        color = LexcountColors.InkPrimary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = LexcountColors.StoneMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(title, text, isHandwritten) },
                        enabled = text.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LexcountColors.TerracottaPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.testTag("confirm_direct_text_button")
                    ) {
                        Text("Save & Analyse")
                    }
                }
            }
        }
    }
}
