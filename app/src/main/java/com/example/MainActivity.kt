package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.DriveCodeViewModel
import com.example.ui.screens.CodeWorkspaceScreen
import com.example.ui.screens.DriveFilesHomeScreen
import com.example.ui.screens.DriveSetupScreen
import com.example.ui.theme.DriveCodeTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object DriveSetupRoute

@Serializable
data object WorkspaceRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DriveCodeTheme {
                DriveCodeApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveCodeApp(viewModel: DriveCodeViewModel = viewModel()) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val activeDrive by viewModel.activeDrive.collectAsStateWithLifecycle()
    val savedDrives by viewModel.savedDrives.collectAsStateWithLifecycle()
    val files by viewModel.filteredFiles.collectAsStateWithLifecycle()
    val htmlCount by viewModel.htmlCount.collectAsStateWithLifecycle()
    val cssCount by viewModel.cssCount.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val driveLoadState by viewModel.driveLoadState.collectAsStateWithLifecycle()
    val googleAccessToken by viewModel.googleAccessToken.collectAsStateWithLifecycle()
    val googleAccountEmail by viewModel.googleAccountEmail.collectAsStateWithLifecycle()
    val isAuthorizingGoogle by viewModel.isAuthorizingGoogle.collectAsStateWithLifecycle()
    val driveFolders by viewModel.driveFolders.collectAsStateWithLifecycle()
    val breadcrumbs by viewModel.folderBreadcrumbs.collectAsStateWithLifecycle()
    val isLoadingFolders by viewModel.isLoadingFolders.collectAsStateWithLifecycle()
    val folderError by viewModel.folderError.collectAsStateWithLifecycle()
    val workspaceState by viewModel.workspace.collectAsStateWithLifecycle()
    val editorFontSizeSp by viewModel.editorFontSizeSp.collectAsStateWithLifecycle()
    val wordWrapEnabled by viewModel.wordWrapEnabled.collectAsStateWithLifecycle()
    val pendingConsentIntent by viewModel.pendingConsentIntent.collectAsStateWithLifecycle()

    // Google Drive OAuth Consent Launcher
    val googleConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleGoogleConsentResult(result.data)
    }

    // SAF Device / External Folder Picker (Pin Drive Folder)
    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.pinDeviceFolderUri(uri)
            navController.navigate(HomeRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // SAF Single HTML/CSS File Importer
    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importExternalFile(uri) {
                navController.navigate(WorkspaceRoute)
            }
        }
    }

    LaunchedEffect(pendingConsentIntent) {
        val intent = pendingConsentIntent ?: return@LaunchedEffect
        viewModel.consumePendingConsentIntent()
        googleConsentLauncher.launch(
            IntentSenderRequest.Builder(intent.intentSender).build()
        )
    }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isWorkspaceRoute = currentDestination?.hasRoute<WorkspaceRoute>() == true
    val isHomeRoute = currentDestination?.hasRoute<HomeRoute>() == true
    val isDriveSetupRoute = currentDestination?.hasRoute<DriveSetupRoute>() == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp && !isWorkspaceRoute

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isWorkspaceRoute) {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
            },
            bottomBar = {
                if (!isWorkspaceRoute && !useNavRail) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = isHomeRoute,
                            onClick = {
                                navController.navigate(HomeRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isHomeRoute) Icons.Filled.Folder else Icons.Outlined.Folder,
                                    contentDescription = stringResource(R.string.nav_files)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_files)) },
                            modifier = Modifier.testTag("nav_files_tab")
                        )
                        NavigationBarItem(
                            selected = isDriveSetupRoute,
                            onClick = {
                                navController.navigate(DriveSetupRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isDriveSetupRoute) Icons.Filled.Storage else Icons.Outlined.Storage,
                                    contentDescription = stringResource(R.string.nav_drives)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_drives)) },
                            modifier = Modifier.testTag("nav_drives_tab")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        NavigationRailItem(
                            selected = isHomeRoute,
                            onClick = {
                                navController.navigate(HomeRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isHomeRoute) Icons.Filled.Folder else Icons.Outlined.Folder,
                                    contentDescription = stringResource(R.string.nav_files)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_files)) }
                        )
                        NavigationRailItem(
                            selected = isDriveSetupRoute,
                            onClick = {
                                navController.navigate(DriveSetupRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (isDriveSetupRoute) Icons.Filled.Storage else Icons.Outlined.Storage,
                                    contentDescription = stringResource(R.string.nav_drives)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_drives)) }
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<HomeRoute> {
                        DriveFilesHomeScreen(
                            activeDrive = activeDrive,
                            files = files,
                            htmlCount = htmlCount,
                            cssCount = cssCount,
                            filter = filter,
                            searchQuery = searchQuery,
                            loadState = driveLoadState,
                            onFilterChange = viewModel::setFilter,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onRefresh = viewModel::refreshFilesFromActiveDrive,
                            onAuthorizeGoogle = { viewModel.requestGoogleDriveAuthorization() },
                            onOpenDriveSetup = { navController.navigate(DriveSetupRoute) },
                            onOpenFile = { file ->
                                viewModel.openFileFromDrive(file) {
                                    navController.navigate(WorkspaceRoute)
                                }
                            },
                            onCreateNewFile = { name, type ->
                                viewModel.createNewFile(name, type) {
                                    navController.navigate(WorkspaceRoute)
                                }
                            },
                            onImportLocalFile = {
                                importFileLauncher.launch(
                                    arrayOf("text/html", "text/css", "text/plain", "*/*")
                                )
                            }
                        )
                    }

                    composable<DriveSetupRoute> {
                        DriveSetupScreen(
                            activeDrive = activeDrive,
                            savedDrives = savedDrives,
                            isGoogleConnected = !googleAccessToken.isNullOrBlank(),
                            googleEmail = googleAccountEmail,
                            isAuthorizingGoogle = isAuthorizingGoogle,
                            folders = driveFolders,
                            breadcrumbs = breadcrumbs,
                            isLoadingFolders = isLoadingFolders,
                            folderError = folderError,
                            onConnectGoogleDrive = { viewModel.requestGoogleDriveAuthorization() },
                            onApplyManualToken = viewModel::applyManualAccessToken,
                            onRefreshFolders = { viewModel.loadGoogleDriveFolders() },
                            onOpenFolder = viewModel::openGoogleFolderInBrowser,
                            onBreadcrumbClick = viewModel::navigateBreadcrumbTo,
                            onPinGoogleFolder = { folder ->
                                viewModel.pinGoogleDriveFolder(folder)
                                navController.navigate(HomeRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onPinGoogleFolderByUrlOrId = { input ->
                                viewModel.pinGoogleDriveByUrlOrId(input) {
                                    navController.navigate(HomeRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            onCreateAndPinGoogleFolder = { name ->
                                viewModel.createAndPinGoogleDriveFolder(name) {
                                    navController.navigate(HomeRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            onPickDeviceFolder = { openFolderLauncher.launch(null) },
                            onActivateSavedDrive = { drive ->
                                viewModel.switchToSavedDrive(drive)
                                navController.navigate(HomeRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onRemoveSavedDrive = viewModel::removeSavedDrive
                        )
                    }

                    composable<WorkspaceRoute> {
                        CodeWorkspaceScreen(
                            state = workspaceState,
                            activeDrive = activeDrive,
                            fontSizeSp = editorFontSizeSp,
                            wordWrapEnabled = wordWrapEnabled,
                            onBack = { navController.popBackStack() },
                            onCodeChange = viewModel::updateWorkspaceCode,
                            onFileNameChange = viewModel::updateWorkspaceFileName,
                            onSaveToDrive = {
                                viewModel.saveWorkspaceToPinnedDrive {
                                    navController.navigate(DriveSetupRoute)
                                }
                            },
                            onAdjustFontSize = viewModel::adjustFontSize,
                            onToggleWordWrap = viewModel::toggleWordWrap,
                            onRefreshPreview = viewModel::refreshWorkspacePreview,
                            onCopiedToast = {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Code copied to clipboard")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
