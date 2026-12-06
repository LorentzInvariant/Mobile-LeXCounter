package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ArchivalDocument
import com.example.domain.LexicalEngine
import com.example.ui.LexcountViewModel
import com.example.ui.WorkspaceTab
import com.example.ui.screens.ConcordanceScreen
import com.example.ui.screens.DocumentComparisonScreen
import com.example.ui.screens.DocumentShelfScreen
import com.example.ui.screens.ExtractedTextScreen
import com.example.ui.screens.FrequencyDistributionScreen
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.LexcountColors
import com.example.ui.theme.LexcountTheme
import com.example.util.DocumentExportAndFileUtils
import com.example.util.configureAppCheck
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            LexcountTheme {
                val context = LocalContext.current
                val viewModel: LexcountViewModel = viewModel(
                    factory = LexcountViewModel.provideFactory(context)
                )
                LexcountApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun LexcountApp(viewModel: LexcountViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val activeDocument by viewModel.activeDocument.collectAsStateWithLifecycle()
    val activeAnalysis by viewModel.activeAnalysis.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val processingDocId by viewModel.processingDocId.collectAsStateWithLifecycle()
    val processingStage by viewModel.processingStage.collectAsStateWithLifecycle()
    val uploadError by viewModel.uploadError.collectAsStateWithLifecycle()
    val statusBannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val lexicalOptions by viewModel.lexicalOptions.collectAsStateWithLifecycle()
    val displayLimit by viewModel.displayLimit.collectAsStateWithLifecycle()

    var copiedTable by remember { mutableStateOf(false) }
    var copiedText by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    // BackHandler returns to Shelf tab when on secondary workspace tabs
    BackHandler(enabled = selectedTab != WorkspaceTab.SHELF) {
        viewModel.selectTab(WorkspaceTab.SHELF)
    }

    // Gallery Image Picker Launcher (JPEG, PNG)
    val pickGalleryImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importFileFromUri(context = context, uri = uri)
        }
    }

    // Replace Active Image Launcher
    val replaceImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importFileFromUri(
                context = context,
                uri = uri,
                replaceTargetId = activeDocument.id
            )
        }
    }

    // Camera Capture Launcher
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            viewModel.importCameraScan(context = context, cameraFile = file)
        }
    }

    // Camera Permission Launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = DocumentExportAndFileUtils.createCameraCaptureFile(context)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            viewModel.showStatusMessage("Camera permission is required to scan physical pages.")
        }
    }

    fun launchGalleryPicker() {
        pickGalleryImageLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun launchReplaceImagePicker() {
        replaceImageLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun launchCameraScan() {
        val hasCameraPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPerm) {
            val (file, uri) = DocumentExportAndFileUtils.createCameraCaptureFile(context)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = LexcountColors.ParchmentBg,
            topBar = {
                LexcountTopHeader(
                    documents = documents,
                    activeDocument = activeDocument,
                    onSelectDocument = { viewModel.selectDocument(it) },
                    onQuickUploadClick = {
                        viewModel.selectTab(WorkspaceTab.SHELF)
                        launchGalleryPicker()
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    LexcountBottomNavigationBar(
                        selectedTab = selectedTab,
                        onSelectTab = { viewModel.selectTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    LexcountSideNavigationRail(
                        selectedTab = selectedTab,
                        onSelectTab = { viewModel.selectTab(it) }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 980.dp)
                    ) {
                        // Transient Confirmation Toast Banner
                        AnimatedVisibility(
                            visible = !statusBannerMessage.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                color = LexcountColors.InkPrimary,
                                contentColor = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("status_toast_banner"),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF4ADE80),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = statusBannerMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Active Workspace Tab Content
                        when (selectedTab) {
                            WorkspaceTab.SHELF -> {
                                DocumentShelfScreen(
                                    documents = documents,
                                    activeDocument = activeDocument,
                                    processingDocId = processingDocId,
                                    processingStage = processingStage,
                                    uploadError = uploadError,
                                    onSelectDocument = { viewModel.selectDocument(it) },
                                    onRemoveDocument = { viewModel.removeDocument(it) },
                                    onAnalyseDocument = { viewModel.analyseDocument(it) },
                                    onBrowseFilesClick = { launchGalleryPicker() },
                                    onReplaceFileClick = { launchReplaceImagePicker() },
                                    onScanCameraClick = { launchCameraScan() },
                                    onCreateDirectTextDocument = { title, text, isHandwritten ->
                                        viewModel.createDirectTextDocument(title, text, isHandwritten)
                                    },
                                    onLoadSpecimens = { viewModel.restoreSampleSpecimens() },
                                    onDismissError = { viewModel.clearUploadError() },
                                    onOpenConcordance = {
                                        viewModel.selectTab(WorkspaceTab.CONCORDANCE)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            WorkspaceTab.CONCORDANCE -> {
                                ConcordanceScreen(
                                    document = activeDocument,
                                    analysis = activeAnalysis,
                                    options = lexicalOptions,
                                    onChangeOptions = { viewModel.updateLexicalOptions(it) },
                                    displayLimit = displayLimit,
                                    onChangeDisplayLimit = { viewModel.updateDisplayLimit(it) },
                                    onExportCsv = {
                                        DocumentExportAndFileUtils.exportAndShareCsv(
                                            context = context,
                                            analysis = activeAnalysis,
                                            doc = activeDocument
                                        )
                                    },
                                    onExportTxt = {
                                        DocumentExportAndFileUtils.exportAndShareTxt(
                                            context = context,
                                            doc = activeDocument
                                        )
                                    },
                                    onExportPdf = {
                                        DocumentExportAndFileUtils.exportAndSharePdfReport(
                                            context = context,
                                            doc = activeDocument,
                                            analysis = activeAnalysis,
                                            options = lexicalOptions,
                                            displayLimit = displayLimit
                                        )
                                    },
                                    onCopyTable = {
                                        val tsv = LexicalEngine.formatFrequencyTableClipboard(
                                            analysis = activeAnalysis,
                                            limit = displayLimit
                                        )
                                        DocumentExportAndFileUtils.copyToClipboard(
                                            context = context,
                                            label = "Lexcount Frequency Table",
                                            text = tsv
                                        )
                                        copiedTable = true
                                        viewModel.showStatusMessage("Copied frequency table to clipboard.")
                                        scope.launch {
                                            delay(2000)
                                            copiedTable = false
                                        }
                                    },
                                    copiedTable = copiedTable,
                                    onViewExtractedText = {
                                        viewModel.selectTab(WorkspaceTab.TRANSCRIPT)
                                    },
                                    onAnalyseAnotherPage = {
                                        viewModel.selectTab(WorkspaceTab.SHELF)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            WorkspaceTab.TRANSCRIPT -> {
                                ExtractedTextScreen(
                                    document = activeDocument,
                                    onCopyFullText = {
                                        DocumentExportAndFileUtils.copyToClipboard(
                                            context = context,
                                            label = "Lexcount Extracted Text",
                                            text = activeDocument.extractedText
                                        )
                                        copiedText = true
                                        viewModel.showStatusMessage("Copied verbatim extracted text to clipboard.")
                                        scope.launch {
                                            delay(2000)
                                            copiedText = false
                                        }
                                    },
                                    copiedText = copiedText,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            WorkspaceTab.DISTRIBUTION -> {
                                FrequencyDistributionScreen(
                                    analysis = activeAnalysis,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            WorkspaceTab.COMPARE -> {
                                DocumentComparisonScreen(
                                    documents = documents,
                                    options = lexicalOptions,
                                    onLoadSpecimens = { viewModel.restoreSampleSpecimens() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LexcountTopHeader(
    documents: List<ArchivalDocument>,
    activeDocument: ArchivalDocument,
    onSelectDocument: (String) -> Unit,
    onQuickUploadClick: () -> Unit
) {
    var switcherExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LexcountColors.ParchmentBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Brand Title
            Text(
                text = "LeXCounter",
                fontFamily = FrauncesFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                color = LexcountColors.InkPrimary
            )

            // Active Document Quick Switcher Pill + Upload Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    Surface(
                        color = LexcountColors.WarmSandSurface,
                        border = BorderStroke(1.dp, LexcountColors.StrongBorder),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .widthIn(max = 190.dp)
                            .clickable { switcherExpanded = true }
                            .testTag("header_document_switcher")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeDocument.filename,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = LexcountColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Switch active document",
                                tint = LexcountColors.StoneMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = switcherExpanded,
                        onDismissRequest = { switcherExpanded = false }
                    ) {
                        documents.forEach { doc ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${doc.filename} (${doc.fileType.label})",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                onClick = {
                                    switcherExpanded = false
                                    onSelectDocument(doc.id)
                                }
                            )
                        }
                    }
                }

                Surface(
                    color = LexcountColors.InkPrimary,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .clickable { onQuickUploadClick() }
                        .testTag("header_upload_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Upload Document",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Upload",
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = LexcountColors.HairlineBorder)
    }
}

private fun tabIcons(tab: WorkspaceTab): Pair<ImageVector, ImageVector> {
    return when (tab) {
        WorkspaceTab.SHELF -> Icons.Filled.FolderOpen to Icons.Outlined.FolderOpen
        WorkspaceTab.CONCORDANCE -> Icons.Filled.FormatListNumbered to Icons.Outlined.FormatListNumbered
        WorkspaceTab.TRANSCRIPT -> Icons.Filled.Description to Icons.Outlined.Description
        WorkspaceTab.DISTRIBUTION -> Icons.Filled.BarChart to Icons.Outlined.BarChart
        WorkspaceTab.COMPARE -> Icons.AutoMirrored.Filled.CompareArrows to Icons.AutoMirrored.Outlined.CompareArrows
    }
}

@Composable
private fun LexcountBottomNavigationBar(
    selectedTab: WorkspaceTab,
    onSelectTab: (WorkspaceTab) -> Unit
) {
    Column {
        HorizontalDivider(color = LexcountColors.HairlineBorder)
        NavigationBar(
            containerColor = LexcountColors.WarmSandSurface,
            contentColor = LexcountColors.InkPrimary,
            tonalElevation = 0.dp
        ) {
            WorkspaceTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val (filledIcon, outlinedIcon) = tabIcons(tab)

                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Icon(
                            imageVector = if (isSelected) filledIcon else outlinedIcon,
                            contentDescription = tab.title
                        )
                    },
                    label = {
                        Text(
                            text = tab.title,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = LexcountColors.TerracottaPrimary,
                        selectedTextColor = LexcountColors.InkPrimary,
                        indicatorColor = LexcountColors.TerracottaPrimary.copy(alpha = 0.14f),
                        unselectedIconColor = LexcountColors.StoneMuted,
                        unselectedTextColor = LexcountColors.StoneMuted
                    ),
                    modifier = Modifier.testTag(tab.testTag)
                )
            }
        }
    }
}

@Composable
private fun LexcountSideNavigationRail(
    selectedTab: WorkspaceTab,
    onSelectTab: (WorkspaceTab) -> Unit
) {
    NavigationRail(
        containerColor = LexcountColors.WarmSandSurface,
        contentColor = LexcountColors.InkPrimary
    ) {
        WorkspaceTab.entries.forEach { tab ->
            val isSelected = selectedTab == tab
            val (filledIcon, outlinedIcon) = tabIcons(tab)

            NavigationRailItem(
                selected = isSelected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) filledIcon else outlinedIcon,
                        contentDescription = tab.title
                    )
                },
                label = {
                    Text(text = tab.title, fontSize = 11.sp)
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = LexcountColors.TerracottaPrimary,
                    selectedTextColor = LexcountColors.InkPrimary,
                    indicatorColor = LexcountColors.TerracottaPrimary.copy(alpha = 0.14f),
                    unselectedIconColor = LexcountColors.StoneMuted,
                    unselectedTextColor = LexcountColors.StoneMuted
                ),
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}
