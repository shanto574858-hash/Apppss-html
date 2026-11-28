package com.example.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.DriveAuthOutcome
import com.example.auth.GoogleDriveAuthHelper
import com.example.data.DrivePreferencesRepository
import com.example.data.DriveRepository
import com.example.data.DriveUnauthorizedException
import com.example.model.CodeFileType
import com.example.model.DriveCodeFile
import com.example.model.DriveFolderNode
import com.example.model.DriveLoadState
import com.example.model.DriveSourceType
import com.example.model.FileFilter
import com.example.model.PinnedDrive
import com.example.ui.components.CodeSyntaxHighlighter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WorkspaceUiState(
    val fileId: String? = null,
    val fileName: String = "index.html",
    val fileType: CodeFileType = CodeFileType.HTML,
    val originalContent: String = "",
    val editedContent: String = "",
    val isLoadingFile: Boolean = false,
    val isSavingFile: Boolean = false,
    val renderedPreviewHtml: String = "",
    val errorMessage: String? = null,
    val isImportedUnsaved: Boolean = false
) {
    val hasUnsavedChanges: Boolean
        get() = isImportedUnsaved || fileId == null || editedContent != originalContent
}

class DriveCodeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = DrivePreferencesRepository(appContext)
    private val repository = DriveRepository(appContext)

    val activeDrive: StateFlow<PinnedDrive?> = prefs.activePinnedDrive
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val savedDrives: StateFlow<List<PinnedDrive>> = prefs.savedPinnedDrives
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val googleAccountEmail: StateFlow<String?> = prefs.googleAccountEmail
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val editorFontSizeSp: StateFlow<Int> = prefs.editorFontSizeSp
        .stateIn(viewModelScope, SharingStarted.Eagerly, 14)

    val wordWrapEnabled: StateFlow<Boolean> = prefs.wordWrapEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _allFiles = MutableStateFlow<List<DriveCodeFile>>(emptyList())
    private val _filter = MutableStateFlow(FileFilter.ALL)
    val filter: StateFlow<FileFilter> = _filter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredFiles: StateFlow<List<DriveCodeFile>> = combine(
        _allFiles,
        _filter,
        _searchQuery
    ) { files, currentFilter, query ->
        val trimmedQuery = query.trim()
        files.filter { file ->
            val matchesType = when (currentFilter) {
                FileFilter.ALL -> true
                FileFilter.HTML -> file.type == CodeFileType.HTML
                FileFilter.CSS -> file.type == CodeFileType.CSS
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                file.name.contains(trimmedQuery, ignoreCase = true)
            matchesType && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val htmlCount: StateFlow<Int> = _allFiles
        .combine(_filter) { files, _ -> files.count { it.type == CodeFileType.HTML } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val cssCount: StateFlow<Int> = _allFiles
        .combine(_filter) { files, _ -> files.count { it.type == CodeFileType.CSS } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _driveLoadState = MutableStateFlow<DriveLoadState>(DriveLoadState.Idle)
    val driveLoadState: StateFlow<DriveLoadState> = _driveLoadState.asStateFlow()

    private val _googleAccessToken = MutableStateFlow<String?>(null)
    val googleAccessToken: StateFlow<String?> = _googleAccessToken.asStateFlow()

    private val _pendingConsentIntent = MutableStateFlow<PendingIntent?>(null)
    val pendingConsentIntent: StateFlow<PendingIntent?> = _pendingConsentIntent.asStateFlow()

    private val _isAuthorizingGoogle = MutableStateFlow(false)
    val isAuthorizingGoogle: StateFlow<Boolean> = _isAuthorizingGoogle.asStateFlow()

    private val _driveFolders = MutableStateFlow<List<DriveFolderNode>>(emptyList())
    val driveFolders: StateFlow<List<DriveFolderNode>> = _driveFolders.asStateFlow()

    private val _folderBreadcrumbs = MutableStateFlow(
        listOf(DriveFolderNode(id = "root", name = "My Drive"))
    )
    val folderBreadcrumbs: StateFlow<List<DriveFolderNode>> = _folderBreadcrumbs.asStateFlow()

    private val _isLoadingFolders = MutableStateFlow(false)
    val isLoadingFolders: StateFlow<Boolean> = _isLoadingFolders.asStateFlow()

    private val _folderError = MutableStateFlow<String?>(null)
    val folderError: StateFlow<String?> = _folderError.asStateFlow()

    private val _workspace = MutableStateFlow(WorkspaceUiState())
    val workspace: StateFlow<WorkspaceUiState> = _workspace.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private var pendingAfterAuthAction: (() -> Unit)? = null

    init {
        viewModelScope.launch {
            activeDrive.collectLatest { drive ->
                if (drive == null) {
                    _allFiles.value = emptyList()
                    _driveLoadState.value = DriveLoadState.Idle
                } else {
                    refreshFilesFromActiveDrive()
                }
            }
        }
    }

    fun setFilter(filter: FileFilter) {
        _filter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun refreshFilesFromActiveDrive() {
        val drive = activeDrive.value ?: return
        viewModelScope.launch {
            _driveLoadState.value = DriveLoadState.Loading

            var token = _googleAccessToken.value
            if (drive.sourceType == DriveSourceType.GOOGLE_DRIVE && token.isNullOrBlank()) {
                when (val auth = GoogleDriveAuthHelper.authorizeDrive(appContext)) {
                    is DriveAuthOutcome.Authorized -> {
                        token = auth.accessToken
                        _googleAccessToken.value = token
                        fetchAndStoreUserEmail(token)
                    }
                    is DriveAuthOutcome.NeedsUserConsent -> {
                        _driveLoadState.value = DriveLoadState.Error(
                            message = "Google Drive authorization needed to read '${drive.displayName}'.",
                            needsAuth = true
                        )
                        return@launch
                    }
                    is DriveAuthOutcome.Failed -> {
                        _driveLoadState.value = DriveLoadState.Error(
                            message = auth.message,
                            needsAuth = true
                        )
                        return@launch
                    }
                }
            }

            repository.listFilesFromPinnedDrive(drive, token)
                .onSuccess { list ->
                    _allFiles.value = list
                    _driveLoadState.value = DriveLoadState.Ready
                }
                .onFailure { error ->
                    _driveLoadState.value = DriveLoadState.Error(
                        message = error.localizedMessage ?: "Failed to read files from pinned Drive.",
                        needsAuth = error is DriveUnauthorizedException
                    )
                }
        }
    }

    fun requestGoogleDriveAuthorization(onAuthorized: (() -> Unit)? = null) {
        pendingAfterAuthAction = onAuthorized
        viewModelScope.launch {
            _isAuthorizingGoogle.value = true
            when (val outcome = GoogleDriveAuthHelper.authorizeDrive(appContext)) {
                is DriveAuthOutcome.Authorized -> {
                    _googleAccessToken.value = outcome.accessToken
                    fetchAndStoreUserEmail(outcome.accessToken)
                    _isAuthorizingGoogle.value = false
                    loadGoogleDriveFolders("root")
                    refreshFilesFromActiveDrive()
                    pendingAfterAuthAction?.invoke()
                    pendingAfterAuthAction = null
                    _snackbar.tryEmit("Google Drive connected!")
                }
                is DriveAuthOutcome.NeedsUserConsent -> {
                    _isAuthorizingGoogle.value = false
                    _pendingConsentIntent.value = outcome.pendingIntent
                }
                is DriveAuthOutcome.Failed -> {
                    _isAuthorizingGoogle.value = false
                    _folderError.value = outcome.message
                    _snackbar.tryEmit(outcome.message)
                }
            }
        }
    }

    fun consumePendingConsentIntent() {
        _pendingConsentIntent.value = null
    }

    fun handleGoogleConsentResult(data: Intent?) {
        GoogleDriveAuthHelper.extractTokenFromResultIntent(appContext, data)
            .onSuccess { token ->
                _googleAccessToken.value = token
                _folderError.value = null
                viewModelScope.launch {
                    fetchAndStoreUserEmail(token)
                    loadGoogleDriveFolders("root")
                    refreshFilesFromActiveDrive()
                    pendingAfterAuthAction?.invoke()
                    pendingAfterAuthAction = null
                    _snackbar.tryEmit("Google Drive connected!")
                }
            }
            .onFailure { error ->
                _folderError.value = error.localizedMessage ?: "Google Drive sign-in cancelled."
                _snackbar.tryEmit(_folderError.value ?: "Authorization cancelled.")
            }
    }

    fun applyManualAccessToken(rawToken: String) {
        val clean = rawToken.trim().removePrefix("Bearer ").trim()
        if (clean.isEmpty()) return
        _googleAccessToken.value = clean
        _folderError.value = null
        viewModelScope.launch {
            fetchAndStoreUserEmail(clean)
            loadGoogleDriveFolders("root")
            refreshFilesFromActiveDrive()
            _snackbar.tryEmit("Access token applied.")
        }
    }

    private suspend fun fetchAndStoreUserEmail(token: String) {
        repository.fetchUserEmail(token).getOrNull()?.let { email ->
            prefs.setGoogleAccountEmail(email)
        }
    }

    fun loadGoogleDriveFolders(parentId: String = _folderBreadcrumbs.value.lastOrNull()?.id ?: "root") {
        val token = _googleAccessToken.value
        if (token.isNullOrBlank()) {
            _folderError.value = "Connect Google Drive first to browse folders."
            return
        }
        viewModelScope.launch {
            _isLoadingFolders.value = true
            _folderError.value = null
            repository.listGoogleDriveFolders(token, parentId)
                .onSuccess { folders ->
                    _driveFolders.value = folders
                }
                .onFailure { err ->
                    _folderError.value = err.localizedMessage ?: "Failed to load Drive folders."
                }
            _isLoadingFolders.value = false
        }
    }

    fun openGoogleFolderInBrowser(folder: DriveFolderNode) {
        val current = _folderBreadcrumbs.value
        if (current.lastOrNull()?.id != folder.id) {
            _folderBreadcrumbs.value = current + folder
        }
        loadGoogleDriveFolders(folder.id)
    }

    fun navigateBreadcrumbTo(index: Int) {
        val current = _folderBreadcrumbs.value
        if (index in current.indices) {
            val sliced = current.take(index + 1)
            _folderBreadcrumbs.value = sliced
            loadGoogleDriveFolders(sliced.last().id)
        }
    }

    fun pinGoogleDriveFolder(folder: DriveFolderNode) {
        viewModelScope.launch {
            val pinned = PinnedDrive(
                id = "gdrive_${folder.id}",
                sourceType = DriveSourceType.GOOGLE_DRIVE,
                locationId = folder.id,
                displayName = folder.name,
                accountEmail = googleAccountEmail.value
            )
            prefs.pinDrive(pinned)
            _snackbar.tryEmit("Pinned Google Drive: ${folder.name}")
        }
    }

    fun pinGoogleDriveByUrlOrId(rawInput: String, onSuccess: () -> Unit = {}) {
        val folderId = GoogleDriveAuthHelper.extractFolderIdFromInput(rawInput)
        val token = _googleAccessToken.value
        if (token.isNullOrBlank()) {
            requestGoogleDriveAuthorization {
                pinGoogleDriveByUrlOrId(folderId, onSuccess)
            }
            return
        }
        viewModelScope.launch {
            _isLoadingFolders.value = true
            repository.resolveGoogleDriveFolder(token, folderId)
                .onSuccess { resolved ->
                    val pinned = PinnedDrive(
                        id = "gdrive_${resolved.id}",
                        sourceType = DriveSourceType.GOOGLE_DRIVE,
                        locationId = resolved.id,
                        displayName = resolved.name,
                        accountEmail = googleAccountEmail.value
                    )
                    prefs.pinDrive(pinned)
                    _snackbar.tryEmit("Pinned Google Drive: ${resolved.name}")
                    onSuccess()
                }
                .onFailure { err ->
                    _folderError.value = err.localizedMessage ?: "Could not verify folder ID."
                    _snackbar.tryEmit(_folderError.value ?: "Folder lookup failed.")
                }
            _isLoadingFolders.value = false
        }
    }

    fun createAndPinGoogleDriveFolder(folderName: String, onSuccess: () -> Unit = {}) {
        val token = _googleAccessToken.value
        if (token.isNullOrBlank()) {
            requestGoogleDriveAuthorization {
                createAndPinGoogleDriveFolder(folderName, onSuccess)
            }
            return
        }
        val parentId = _folderBreadcrumbs.value.lastOrNull()?.id ?: "root"
        viewModelScope.launch {
            _isLoadingFolders.value = true
            repository.createAndPinGoogleFolder(token, folderName, parentId)
                .onSuccess { created ->
                    val pinned = PinnedDrive(
                        id = "gdrive_${created.id}",
                        sourceType = DriveSourceType.GOOGLE_DRIVE,
                        locationId = created.id,
                        displayName = created.name,
                        accountEmail = googleAccountEmail.value
                    )
                    prefs.pinDrive(pinned)
                    loadGoogleDriveFolders(parentId)
                    _snackbar.tryEmit("Created & pinned Drive folder: ${created.name}")
                    onSuccess()
                }
                .onFailure { err ->
                    _folderError.value = err.localizedMessage ?: "Could not create folder."
                    _snackbar.tryEmit(_folderError.value ?: "Folder creation failed.")
                }
            _isLoadingFolders.value = false
        }
    }

    fun pinDeviceFolderUri(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val doc = DocumentFile.fromTreeUri(appContext, treeUri)
        val displayName = doc?.name?.takeIf { it.isNotBlank() }
            ?: treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "Device Drive" }
            ?: "Device Drive"

        viewModelScope.launch {
            val pinned = PinnedDrive(
                id = "device_${treeUri.toString().hashCode()}",
                sourceType = DriveSourceType.DEVICE_FOLDER,
                locationId = treeUri.toString(),
                displayName = displayName
            )
            prefs.pinDrive(pinned)
            _snackbar.tryEmit("Pinned Device Drive: $displayName")
        }
    }

    fun switchToSavedDrive(drive: PinnedDrive) {
        viewModelScope.launch {
            prefs.pinDrive(drive)
            _snackbar.tryEmit("Switched Drive to: ${drive.displayName}")
        }
    }

    fun removeSavedDrive(drive: PinnedDrive) {
        viewModelScope.launch {
            prefs.removeSavedDrive(drive.id)
            _snackbar.tryEmit("Removed ${drive.displayName}")
        }
    }

    fun openFileFromDrive(file: DriveCodeFile, onOpened: () -> Unit) {
        viewModelScope.launch {
            _workspace.value = WorkspaceUiState(
                fileId = file.id,
                fileName = file.name,
                fileType = file.type,
                isLoadingFile = true
            )
            onOpened()

            repository.readFileContent(file, _googleAccessToken.value)
                .onSuccess { text ->
                    val renderable = buildPreviewHtml(text, file.type, file.name)
                    _workspace.value = WorkspaceUiState(
                        fileId = file.id,
                        fileName = file.name,
                        fileType = file.type,
                        originalContent = text,
                        editedContent = text,
                        isLoadingFile = false,
                        renderedPreviewHtml = renderable,
                        isImportedUnsaved = false
                    )
                }
                .onFailure { err ->
                    _workspace.update {
                        it.copy(
                            isLoadingFile = false,
                            errorMessage = err.localizedMessage ?: "Could not read file from Drive."
                        )
                    }
                }
        }
    }

    fun createNewFile(fileName: String, type: CodeFileType, onReady: () -> Unit) {
        val cleanName = fileName.trim().ifEmpty {
            if (type == CodeFileType.HTML) "index.html" else "styles.css"
        }.let { name ->
            if (CodeFileType.isSupportedFileName(name)) name else "$name.${type.extension}"
        }
        val starter = if (type == CodeFileType.HTML) {
            CodeSyntaxHighlighter.starterHtmlTemplate
        } else {
            CodeSyntaxHighlighter.starterCssTemplate
        }
        viewModelScope.launch {
            val preview = buildPreviewHtml(starter, type, cleanName)
            _workspace.value = WorkspaceUiState(
                fileId = null,
                fileName = cleanName,
                fileType = type,
                originalContent = "",
                editedContent = starter,
                isLoadingFile = false,
                renderedPreviewHtml = preview,
                isImportedUnsaved = true
            )
            onReady()
        }
    }

    fun importExternalFile(uri: Uri, onOpened: () -> Unit) {
        viewModelScope.launch {
            repository.readImportedUri(uri)
                .onSuccess { (name, text) ->
                    val type = CodeFileType.fromFileName(name) ?: CodeFileType.HTML
                    val preview = buildPreviewHtml(text, type, name)
                    _workspace.value = WorkspaceUiState(
                        fileId = null,
                        fileName = name,
                        fileType = type,
                        originalContent = text,
                        editedContent = text,
                        isLoadingFile = false,
                        renderedPreviewHtml = preview,
                        isImportedUnsaved = true
                    )
                    onOpened()
                    _snackbar.tryEmit("Imported '$name'. Tap Save to store it in your pinned Drive.")
                }
                .onFailure { err ->
                    _snackbar.tryEmit(err.localizedMessage ?: "Failed to open selected file.")
                }
        }
    }

    fun updateWorkspaceCode(newContent: String) {
        _workspace.update { current ->
            current.copy(editedContent = newContent, errorMessage = null)
        }
        refreshWorkspacePreview()
    }

    fun updateWorkspaceFileName(newName: String) {
        val detectedType = CodeFileType.fromFileName(newName) ?: _workspace.value.fileType
        _workspace.update { current ->
            current.copy(fileName = newName, fileType = detectedType)
        }
    }

    fun refreshWorkspacePreview() {
        val current = _workspace.value
        viewModelScope.launch {
            val preview = buildPreviewHtml(current.editedContent, current.fileType, current.fileName)
            _workspace.update { it.copy(renderedPreviewHtml = preview) }
        }
    }

    private suspend fun buildPreviewHtml(
        content: String,
        type: CodeFileType,
        fileName: String
    ): String {
        return when (type) {
            CodeFileType.HTML -> repository.buildRenderableHtmlWithDriveCss(
                htmlContent = content,
                availableFiles = _allFiles.value,
                googleAccessToken = _googleAccessToken.value
            )
            CodeFileType.CSS -> CodeSyntaxHighlighter.buildCssShowcaseHtml(content, fileName)
        }
    }

    fun saveWorkspaceToPinnedDrive(onNeedsDrivePin: () -> Unit) {
        val drive = activeDrive.value
        if (drive == null) {
            _snackbar.tryEmit("Please pin a Drive first before saving.")
            onNeedsDrivePin()
            return
        }
        val state = _workspace.value
        viewModelScope.launch {
            _workspace.update { it.copy(isSavingFile = true, errorMessage = null) }
            repository.saveFileToPinnedDrive(
                pinnedDrive = drive,
                fileName = state.fileName,
                content = state.editedContent,
                existingFileId = state.fileId,
                googleAccessToken = _googleAccessToken.value
            ).onSuccess { savedFile ->
                _workspace.update {
                    it.copy(
                        fileId = savedFile.id,
                        fileName = savedFile.name,
                        fileType = savedFile.type,
                        originalContent = state.editedContent,
                        isSavingFile = false,
                        isImportedUnsaved = false
                    )
                }
                refreshFilesFromActiveDrive()
                _snackbar.tryEmit("Saved '${savedFile.name}' to ${drive.displayName}")
            }.onFailure { err ->
                _workspace.update {
                    it.copy(
                        isSavingFile = false,
                        errorMessage = err.localizedMessage ?: "Failed to save to Drive."
                    )
                }
                _snackbar.tryEmit(err.localizedMessage ?: "Save failed.")
            }
        }
    }

    fun adjustFontSize(delta: Int) {
        viewModelScope.launch {
            prefs.setEditorFontSize(editorFontSizeSp.value + delta)
        }
    }

    fun toggleWordWrap() {
        viewModelScope.launch {
            prefs.setWordWrap(!wordWrapEnabled.value)
        }
    }
}
