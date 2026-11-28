package com.example.ui.screens

import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.CodeFileType
import com.example.model.PinnedDrive
import com.example.ui.WorkspaceUiState
import com.example.ui.components.CodeSyntaxHighlighter
import com.example.ui.theme.CssBadgeColor
import com.example.ui.theme.HtmlBadgeColor
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeWorkspaceScreen(
    state: WorkspaceUiState,
    activeDrive: PinnedDrive?,
    fontSizeSp: Int,
    wordWrapEnabled: Boolean,
    onBack: () -> Unit,
    onCodeChange: (String) -> Unit,
    onFileNameChange: (String) -> Unit,
    onSaveToDrive: () -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onToggleWordWrap: () -> Unit,
    onRefreshPreview: () -> Unit,
    onCopiedToast: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Code, 1 = Preview
    var isEditing by remember { mutableStateOf(state.fileId == null) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }

    val badgeColor = if (state.fileType == CodeFileType.HTML) HtmlBadgeColor else CssBadgeColor

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("workspace_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back to files"
                        )
                    }
                },
                title = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = badgeColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = state.fileType.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = state.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (state.hasUnsavedChanges) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                        }
                        Text(
                            text = activeDrive?.let { "Drive: ${it.displayName}" } ?: "No Drive pinned",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Rename file")
                    }
                    Button(
                        onClick = onSaveToDrive,
                        enabled = !state.isSavingFile && !state.isLoadingFile,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_to_drive_button")
                    ) {
                        if (state.isSavingFile) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.CloudUpload,
                                contentDescription = "Save to Drive",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Toolbar: Mode + Font Size + Find + Copy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = isEditing,
                        onClick = { isEditing = !isEditing },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isEditing) Icons.Outlined.Edit else Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (isEditing) "Editing" else "Read") },
                        modifier = Modifier.testTag("toggle_edit_mode_chip")
                    )
                    IconButton(onClick = { showFindBar = !showFindBar }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Find in code")
                    }
                    IconButton(onClick = { onAdjustFontSize(-1) }) {
                        Icon(Icons.Outlined.TextDecrease, contentDescription = "Decrease font size")
                    }
                    IconButton(onClick = { onAdjustFontSize(1) }) {
                        Icon(Icons.Outlined.TextIncrease, contentDescription = "Increase font size")
                    }
                    IconButton(onClick = onToggleWordWrap) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.WrapText,
                            contentDescription = "Toggle word wrap",
                            tint = if (wordWrapEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(onClick = {
                    clipboard.setText(AnnotatedString(state.editedContent))
                    onCopiedToast()
                }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy code")
                }
            }

            AnimatedVisibility(visible = showFindBar) {
                val matchCount = remember(state.editedContent, findQuery) {
                    if (findQuery.isBlank()) 0
                    else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE)
                        .findAll(state.editedContent).count()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        placeholder = { Text("Find tag, selector, or text...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$matchCount hits",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.isLoadingFile) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Reading ${state.fileName} from Drive...")
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideLayout = maxWidth >= 840.dp

                    if (isWideLayout) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            CodePane(
                                code = state.editedContent,
                                fileType = state.fileType,
                                isEditing = isEditing,
                                fontSizeSp = fontSizeSp,
                                wordWrapEnabled = wordWrapEnabled,
                                onCodeChange = onCodeChange,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            VerticalDivider()
                            PreviewPane(
                                renderedHtml = state.renderedPreviewHtml,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                SegmentedButton(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    icon = { Icon(Icons.Outlined.Code, contentDescription = null) },
                                    modifier = Modifier.testTag("tab_code")
                                ) {
                                    Text("Code")
                                }
                                SegmentedButton(
                                    selected = selectedTab == 1,
                                    onClick = {
                                        onRefreshPreview()
                                        selectedTab = 1
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    icon = { Icon(Icons.Outlined.Preview, contentDescription = null) },
                                    modifier = Modifier.testTag("tab_preview")
                                ) {
                                    Text("Live Preview")
                                }
                            }

                            if (selectedTab == 0) {
                                CodePane(
                                    code = state.editedContent,
                                    fileType = state.fileType,
                                    isEditing = isEditing,
                                    fontSizeSp = fontSizeSp,
                                    wordWrapEnabled = wordWrapEnabled,
                                    onCodeChange = onCodeChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                            } else {
                                PreviewPane(
                                    renderedHtml = state.renderedPreviewHtml,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        var tempName by remember(state.fileName) { mutableStateOf(state.fileName) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    label = { Text("File name (.html or .css)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onFileNameChange(tempName)
                    showRenameDialog = false
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CodePane(
    code: String,
    fileType: CodeFileType,
    isEditing: Boolean,
    fontSizeSp: Int,
    wordWrapEnabled: Boolean,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val highlighted = remember(code, fileType, isDark) {
        CodeSyntaxHighlighter.highlight(code, fileType, isDark)
    }
    val lineCount = remember(code) { maxOf(1, code.count { it == '\n' } + 1) }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    val codeStyle = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 6).sp,
        color = MaterialTheme.colorScheme.onBackground
    )

    Column(modifier = modifier.background(MaterialTheme.colorScheme.background)) {
        if (isEditing) {
            val snippets = if (fileType == CodeFileType.HTML) {
                listOf("<div></div>", "<link rel=\"stylesheet\" href=\"styles.css\" />", "<p></p>", "<button></button>")
            } else {
                listOf("display: flex;", "padding: 16px;", "border-radius: 12px;", "color: #38bdf8;")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                snippets.forEach { snippet ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        onClick = { onCodeChange(code + "\n" + snippet) }
                    ) {
                        Text(
                            text = snippet,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll)
                .padding(vertical = 10.dp)
        ) {
            // Line Numbers Gutter
            Column(
                modifier = Modifier
                    .padding(start = 10.dp, end = 10.dp),
                horizontalAlignment = Alignment.End
            ) {
                for (line in 1..lineCount) {
                    Text(
                        text = line.toString(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 6).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (!wordWrapEnabled) Modifier.horizontalScroll(horizontalScroll) else Modifier
                    )
                    .padding(end = 14.dp)
            ) {
                if (isEditing) {
                    BasicTextField(
                        value = code,
                        onValueChange = onCodeChange,
                        textStyle = codeStyle,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_editor_textfield")
                    )
                } else {
                    Text(
                        text = highlighted,
                        style = codeStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_reader_text")
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewPane(
    renderedHtml: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(8.dp)
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), MaterialTheme.shapes.medium)
    ) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL(
                    null,
                    renderedHtml,
                    "text/html",
                    "utf-8",
                    null
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("html_css_webview")
        )
    }
}
