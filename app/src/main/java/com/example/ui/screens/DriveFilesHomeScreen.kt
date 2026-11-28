package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CodeFileType
import com.example.model.DriveCodeFile
import com.example.model.DriveLoadState
import com.example.model.DriveSourceType
import com.example.model.FileFilter
import com.example.model.PinnedDrive
import com.example.ui.theme.CssBadgeColor
import com.example.ui.theme.HtmlBadgeColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveFilesHomeScreen(
    activeDrive: PinnedDrive?,
    files: List<DriveCodeFile>,
    htmlCount: Int,
    cssCount: Int,
    filter: FileFilter,
    searchQuery: String,
    loadState: DriveLoadState,
    onFilterChange: (FileFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onAuthorizeGoogle: () -> Unit,
    onOpenDriveSetup: () -> Unit,
    onOpenFile: (DriveCodeFile) -> Unit,
    onCreateNewFile: (fileName: String, type: CodeFileType) -> Unit,
    onImportLocalFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewFileDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero_drive_card") {
                PinnedDriveHeroCard(
                    activeDrive = activeDrive,
                    htmlCount = htmlCount,
                    cssCount = cssCount,
                    isLoading = loadState is DriveLoadState.Loading,
                    onRefresh = onRefresh,
                    onOpenDriveSetup = onOpenDriveSetup
                )
            }

            item(key = "quick_actions_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onImportLocalFile,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("import_file_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Import HTML/CSS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = { showNewFileDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("new_file_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Create New", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (activeDrive != null) {
                item(key = "search_and_filter") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search .html or .css files in Drive...") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Search, contentDescription = "Search files")
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("file_search_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = filter == FileFilter.ALL,
                                onClick = { onFilterChange(FileFilter.ALL) },
                                label = { Text("All (${htmlCount + cssCount})") },
                                modifier = Modifier.testTag("filter_all_chip")
                            )
                            FilterChip(
                                selected = filter == FileFilter.HTML,
                                onClick = { onFilterChange(FileFilter.HTML) },
                                label = { Text("HTML ($htmlCount)") },
                                modifier = Modifier.testTag("filter_html_chip")
                            )
                            FilterChip(
                                selected = filter == FileFilter.CSS,
                                onClick = { onFilterChange(FileFilter.CSS) },
                                label = { Text("CSS ($cssCount)") },
                                modifier = Modifier.testTag("filter_css_chip")
                            )
                        }
                    }
                }
            }

            when (loadState) {
                is DriveLoadState.Loading -> {
                    item(key = "loading_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Reading HTML & CSS files from ${activeDrive?.displayName ?: "Drive"}...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is DriveLoadState.Error -> {
                    item(key = "error_state") {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "Could not read pinned Drive",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    text = loadState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (loadState.needsAuth && activeDrive?.sourceType == DriveSourceType.GOOGLE_DRIVE) {
                                        Button(
                                            onClick = onAuthorizeGoogle,
                                            modifier = Modifier.testTag("reconnect_google_button")
                                        ) {
                                            Text("Reconnect Google Drive")
                                        }
                                    }
                                    OutlinedButton(onClick = onOpenDriveSetup) {
                                        Text("Switch Drive")
                                    }
                                }
                            }
                        }
                    }
                }

                DriveLoadState.Idle -> {
                    item(key = "no_drive_pinned") {
                        EmptyDrivePromptCard(
                            onOpenDriveSetup = onOpenDriveSetup,
                            onImportLocalFile = onImportLocalFile
                        )
                    }
                }

                DriveLoadState.Ready -> {
                    if (files.isEmpty()) {
                        item(key = "empty_files") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = "No HTML or CSS files found here yet",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Create a new .html/.css file or import one from your device to save it directly into '${activeDrive?.displayName}'.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = { showNewFileDialog = true }) {
                                        Icon(Icons.Outlined.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Create First HTML/CSS")
                                    }
                                }
                            }
                        }
                    } else {
                        items(files, key = { it.id }) { file ->
                            DriveFileRowCard(
                                file = file,
                                onClick = { onOpenFile(file) }
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showNewFileDialog = true },
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            text = { Text("New HTML / CSS") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("fab_new_file")
        )
    }

    if (showNewFileDialog) {
        NewCodeFileDialog(
            onDismiss = { showNewFileDialog = false },
            onCreate = { name, type ->
                showNewFileDialog = false
                onCreateNewFile(name, type)
            }
        )
    }
}

@Composable
private fun PinnedDriveHeroCard(
    activeDrive: PinnedDrive?,
    htmlCount: Int,
    cssCount: Int,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenDriveSetup: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Color(0xFF0F172A))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                shape = MaterialTheme.shapes.extraLarge
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_drive_hero),
            contentDescription = stringResource(id = R.string.hero_banner_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(0.32f)
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xE60B1120),
                            Color(0xB30F172A),
                            Color(0x660F172A)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (activeDrive != null) {
                        SuccessEmerald.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    },
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (activeDrive != null) Icons.Outlined.CloudDone else Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = if (activeDrive != null) SuccessEmerald else Color(0xFF38BDF8),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = when (activeDrive?.sourceType) {
                                DriveSourceType.GOOGLE_DRIVE -> "FIXED GOOGLE DRIVE"
                                DriveSourceType.DEVICE_FOLDER -> "FIXED DEVICE DRIVE"
                                null -> "NO DRIVE PINNED"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                if (activeDrive != null) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("refresh_drive_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = Color.White
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = activeDrive?.displayName ?: "Pin Your HTML & CSS Drive",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (activeDrive != null) {
                        activeDrive.accountEmail?.let { "Account: $it" }
                            ?: "Reading & saving directly in your fixed folder"
                    } else {
                        "Choose a Google Drive folder or device folder once — DriveCode reads & saves there every time."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(visible = activeDrive != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatBadge(label = "HTML", count = htmlCount, accent = HtmlBadgeColor)
                        StatBadge(label = "CSS", count = cssCount, accent = CssBadgeColor)
                    }
                }

                Button(
                    onClick = onOpenDriveSetup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF38BDF8),
                        contentColor = Color(0xFF082F49)
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pin_or_switch_drive_button")
                ) {
                    Icon(
                        imageVector = if (activeDrive == null) Icons.Outlined.CreateNewFolder else Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (activeDrive == null) "Fix a Drive" else "Switch Drive")
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, count: Int, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.22f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyDrivePromptCard(
    onOpenDriveSetup: () -> Unit,
    onImportLocalFile: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "How DriveCode Works",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "1. Fix any Google Drive folder or device Drive folder.\n2. DriveCode automatically loads all .html and .css files from that Drive.\n3. Read syntax-highlighted code, live-preview HTML+CSS, and save changes back to your Drive.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenDriveSetup,
                    modifier = Modifier.testTag("empty_fix_drive_button")
                ) {
                    Icon(Icons.Outlined.DriveFileMove, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Fix / Pin Drive")
                }
                OutlinedButton(onClick = onImportLocalFile) {
                    Text("Open a File")
                }
            }
        }
    }
}

@Composable
private fun DriveFileRowCard(
    file: DriveCodeFile,
    onClick: () -> Unit
) {
    val badgeColor = if (file.type == CodeFileType.HTML) HtmlBadgeColor else CssBadgeColor
    val badgeText = if (file.type == CodeFileType.HTML) "</>" else "{ }"
    val formattedSize = remember(file.sizeBytes) { formatByteSize(file.sizeBytes) }
    val formattedDate = remember(file.modifiedTimeMillis) { formatTimestamp(file.modifiedTimeMillis) }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = MaterialTheme.shapes.medium
            )
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("file_card_${file.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.14f))
                    .border(1.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    style = MaterialTheme.typography.titleSmall
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = file.type.displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor
                    )
                    Text(
                        text = "• $formattedSize • $formattedDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = if (file.type == CodeFileType.HTML) Icons.Outlined.Code else Icons.Outlined.Style,
                contentDescription = "Open ${file.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NewCodeFileDialog(
    onDismiss: () -> Unit,
    onCreate: (fileName: String, type: CodeFileType) -> Unit
) {
    var selectedType by remember { mutableStateOf(CodeFileType.HTML) }
    var fileName by remember { mutableStateOf("index.html") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create HTML or CSS File") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == CodeFileType.HTML,
                        onClick = {
                            selectedType = CodeFileType.HTML
                            if (fileName.endsWith(".css", ignoreCase = true)) {
                                fileName = fileName.substringBeforeLast('.') + ".html"
                            }
                        },
                        label = { Text("HTML (.html)") }
                    )
                    FilterChip(
                        selected = selectedType == CodeFileType.CSS,
                        onClick = {
                            selectedType = CodeFileType.CSS
                            if (fileName.endsWith(".html", ignoreCase = true) || fileName.endsWith(".htm", ignoreCase = true)) {
                                fileName = fileName.substringBeforeLast('.') + ".css"
                            }
                        },
                        label = { Text("CSS (.css)") }
                    )
                }
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_file_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(fileName, selectedType) },
                modifier = Modifier.testTag("confirm_create_file_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatByteSize(bytes: Long): String {
    return when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

private fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "Recent"
    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return fmt.format(Date(millis))
}
