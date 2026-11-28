package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DriveFolderNode
import com.example.model.DriveSourceType
import com.example.model.PinnedDrive
import com.example.ui.theme.SuccessEmerald

@Composable
fun DriveSetupScreen(
    activeDrive: PinnedDrive?,
    savedDrives: List<PinnedDrive>,
    isGoogleConnected: Boolean,
    googleEmail: String?,
    isAuthorizingGoogle: Boolean,
    folders: List<DriveFolderNode>,
    breadcrumbs: List<DriveFolderNode>,
    isLoadingFolders: Boolean,
    folderError: String?,
    onConnectGoogleDrive: () -> Unit,
    onApplyManualToken: (String) -> Unit,
    onRefreshFolders: () -> Unit,
    onOpenFolder: (DriveFolderNode) -> Unit,
    onBreadcrumbClick: (Int) -> Unit,
    onPinGoogleFolder: (DriveFolderNode) -> Unit,
    onPinGoogleFolderByUrlOrId: (String) -> Unit,
    onCreateAndPinGoogleFolder: (String) -> Unit,
    onPickDeviceFolder: () -> Unit,
    onActivateSavedDrive: (PinnedDrive) -> Unit,
    onRemoveSavedDrive: (PinnedDrive) -> Unit,
    modifier: Modifier = Modifier
) {
    var folderUrlOrId by remember { mutableStateOf("") }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showTokenOption by remember { mutableStateOf(false) }
    var manualTokenInput by remember { mutableStateOf("") }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Fix / Pin Your Drive",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Select any Google Drive folder or Device Drive folder. DriveCode locks onto that Drive to read and save your HTML & CSS files.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Section 1: Google Drive Cloud
            item(key = "google_drive_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            MaterialTheme.shapes.large
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Cloud,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column {
                                    Text(
                                        text = "Google Drive (Cloud)",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = if (isGoogleConnected) {
                                            googleEmail ?: "Connected to Google Drive"
                                        } else {
                                            "Authorize to browse, read & save HTML/CSS"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isGoogleConnected) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onConnectGoogleDrive,
                                enabled = !isAuthorizingGoogle,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("connect_google_drive_button")
                            ) {
                                if (isAuthorizingGoogle) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (isGoogleConnected) "Reconnect Account" else "Connect Google Drive")
                            }

                            if (isGoogleConnected) {
                                OutlinedButton(
                                    onClick = { showCreateFolderDialog = true },
                                    modifier = Modifier.testTag("create_drive_folder_button")
                                ) {
                                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("New Folder")
                                }
                            }
                        }

                        // Paste Drive Folder URL / ID
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = folderUrlOrId,
                                onValueChange = { folderUrlOrId = it },
                                label = { Text("Google Drive Folder Link or ID") },
                                placeholder = { Text("Paste Drive folder URL, ID, or 'root'") },
                                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("drive_folder_url_input")
                            )
                            Button(
                                onClick = {
                                    if (folderUrlOrId.isNotBlank()) {
                                        onPinGoogleFolderByUrlOrId(folderUrlOrId)
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pin_folder_url_button")
                            ) {
                                Text("Pin")
                            }
                        }

                        // Folder Browser when connected
                        AnimatedVisibility(visible = isGoogleConnected) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    breadcrumbs.forEachIndexed { index, node ->
                                        TextButton(onClick = { onBreadcrumbClick(index) }) {
                                            Text(
                                                text = node.name,
                                                fontWeight = if (index == breadcrumbs.lastIndex) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                        if (index < breadcrumbs.lastIndex) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                val currentFolder = breadcrumbs.last()
                                OutlinedButton(
                                    onClick = { onPinGoogleFolder(currentFolder) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pin_current_google_folder_button")
                                ) {
                                    Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Fix / Pin '${currentFolder.name}' as Active Drive")
                                }

                                if (isLoadingFolders) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                } else if (folders.isEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "No subfolders inside '${currentFolder.name}'.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        TextButton(onClick = onRefreshFolders) {
                                            Text("Reload")
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        folders.forEach { folder ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                                    .clickable { onOpenFolder(folder) }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Folder,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = folder.name,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                TextButton(onClick = { onPinGoogleFolder(folder) }) {
                                                    Text("Pin")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!folderError.isNullOrBlank()) {
                            Text(
                                text = folderError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        // Optional direct OAuth token entry for headless/emulator testing
                        TextButton(
                            onClick = { showTokenOption = !showTokenOption },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (showTokenOption) "Hide OAuth Bearer Token Input" else "Have an OAuth Bearer Token? Enter manually",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        AnimatedVisibility(visible = showTokenOption) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = manualTokenInput,
                                    onValueChange = { manualTokenInput = it },
                                    label = { Text("OAuth Access Token") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    onApplyManualToken(manualTokenInput)
                                    manualTokenInput = ""
                                }) {
                                    Text("Use")
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Device / External Storage Drive (SAF)
            item(key = "device_drive_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            MaterialTheme.shapes.large
                        )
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
                                imageVector = Icons.Outlined.SdStorage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "Device / External Drive Folder",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Fix any internal, SD Card, or mounted Drive folder via Android Storage Access",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = onPickDeviceFolder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("pick_device_folder_button")
                        ) {
                            Icon(Icons.Outlined.Folder, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Select & Fix Device Folder")
                        }
                    }
                }
            }

            // Section 3: Saved / Bookmarked Fixed Drives
            if (savedDrives.isNotEmpty()) {
                item(key = "saved_drives_header") {
                    Text(
                        text = "Saved Fixed Drives",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(savedDrives, key = { it.id }) { drive ->
                    val isActive = activeDrive?.id == drive.id
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                },
                                shape = MaterialTheme.shapes.medium
                            )
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onActivateSavedDrive(drive) }
                            .testTag("saved_drive_${drive.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (drive.sourceType == DriveSourceType.GOOGLE_DRIVE) {
                                    Icons.Outlined.Cloud
                                } else {
                                    Icons.Outlined.SdStorage
                                },
                                contentDescription = null,
                                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = drive.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (drive.sourceType == DriveSourceType.GOOGLE_DRIVE) {
                                        "Google Drive • ID: ${drive.locationId.take(16)}"
                                    } else {
                                        "Device Drive Folder"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Active Drive",
                                    tint = SuccessEmerald
                                )
                            } else {
                                TextButton(onClick = { onActivateSavedDrive(drive) }) {
                                    Text("Use")
                                }
                            }

                            IconButton(onClick = { onRemoveSavedDrive(drive) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove saved drive ${drive.displayName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        var newFolderName by remember { mutableStateOf("DriveCode_HTML_CSS") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("Create & Pin Google Drive Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    showCreateFolderDialog = false
                    onCreateAndPinGoogleFolder(newFolderName)
                }) {
                    Text("Create & Pin")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
