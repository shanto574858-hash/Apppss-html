package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.model.CodeFileType
import com.example.model.DriveCodeFile
import com.example.model.DriveFolderNode
import com.example.model.DriveSourceType
import com.example.model.PinnedDrive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class DriveUnauthorizedException(message: String) : Exception(message)

class DriveRepository(
    private val context: Context,
    private val driveApi: GoogleDriveApi = GoogleDriveApi.create()
) {

    suspend fun fetchUserEmail(accessToken: String): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val response = driveApi.getUserInfo(authorization = "Bearer $accessToken")
            if (response.isSuccessful) {
                response.body()?.email
            } else {
                null
            }
        }
    }

    suspend fun listGoogleDriveFolders(
        accessToken: String,
        parentFolderId: String = "root"
    ): Result<List<DriveFolderNode>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeParent = sanitizeDriveId(parentFolderId)
            val query = "'$safeParent' in parents and mimeType = 'application/vnd.google-apps.folder' and trashed = false"
            val response = driveApi.listFiles(
                authorization = "Bearer $accessToken",
                query = query,
                orderBy = "name asc"
            )
            if (response.code() == 401 || response.code() == 403) {
                throw DriveUnauthorizedException("Google Drive authorization expired or missing. Please reconnect.")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Google Drive folder list failed (${response.code()}): ${response.message()}")
            }
            response.body()?.files.orEmpty().map { dto ->
                DriveFolderNode(
                    id = dto.id,
                    name = dto.name,
                    modifiedTimeMillis = parseIsoTimestamp(dto.modifiedTime)
                )
            }
        }
    }

    suspend fun resolveGoogleDriveFolder(
        accessToken: String,
        folderId: String
    ): Result<DriveFolderNode> = withContext(Dispatchers.IO) {
        runCatching {
            if (folderId.equals("root", ignoreCase = true)) {
                return@runCatching DriveFolderNode(id = "root", name = "My Drive (Root)")
            }
            val response = driveApi.getFileMetadata(
                authorization = "Bearer $accessToken",
                fileId = folderId
            )
            if (response.code() == 401 || response.code() == 403) {
                throw DriveUnauthorizedException("Google Drive authorization required.")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Folder not found or inaccessible (${response.code()}).")
            }
            val body = response.body()
                ?: throw IllegalStateException("Empty folder metadata from Google Drive.")
            DriveFolderNode(
                id = body.id,
                name = body.name,
                modifiedTimeMillis = parseIsoTimestamp(body.modifiedTime)
            )
        }
    }

    suspend fun createAndPinGoogleFolder(
        accessToken: String,
        folderName: String,
        parentFolderId: String = "root"
    ): Result<DriveFolderNode> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = folderName.trim().ifEmpty { "DriveCode_Files" }
            val parents = if (parentFolderId.isBlank()) listOf("root") else listOf(parentFolderId)
            val response = driveApi.createFolder(
                authorization = "Bearer $accessToken",
                body = DriveCreateFolderBody(name = cleanName, parents = parents)
            )
            if (response.code() == 401 || response.code() == 403) {
                throw DriveUnauthorizedException("Google Drive authorization expired.")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Could not create Drive folder (${response.code()}).")
            }
            val dto = response.body() ?: throw IllegalStateException("Empty folder response.")
            DriveFolderNode(
                id = dto.id,
                name = dto.name,
                modifiedTimeMillis = parseIsoTimestamp(dto.modifiedTime)
            )
        }
    }

    suspend fun listFilesFromPinnedDrive(
        pinnedDrive: PinnedDrive,
        googleAccessToken: String?
    ): Result<List<DriveCodeFile>> = withContext(Dispatchers.IO) {
        runCatching {
            when (pinnedDrive.sourceType) {
                DriveSourceType.GOOGLE_DRIVE -> {
                    val token = googleAccessToken?.takeIf { it.isNotBlank() }
                        ?: throw DriveUnauthorizedException("Connect your Google Drive account to read files from this Drive.")
                    listFilesFromGoogleDrive(token, pinnedDrive.locationId)
                }
                DriveSourceType.DEVICE_FOLDER -> {
                    listFilesFromDeviceFolder(pinnedDrive.locationId)
                }
            }
        }
    }

    private suspend fun listFilesFromGoogleDrive(
        accessToken: String,
        folderId: String
    ): List<DriveCodeFile> {
        val safeParent = sanitizeDriveId(folderId)
        val query = "'$safeParent' in parents and trashed = false and mimeType != 'application/vnd.google-apps.folder'"
        val response = driveApi.listFiles(
            authorization = "Bearer $accessToken",
            query = query
        )
        if (response.code() == 401 || response.code() == 403) {
            throw DriveUnauthorizedException("Google Drive session expired. Please reconnect.")
        }
        if (!response.isSuccessful) {
            throw IllegalStateException("Failed to read Google Drive (${response.code()}): ${response.message()}")
        }
        return response.body()?.files.orEmpty().mapNotNull { dto ->
            val type = CodeFileType.fromFileName(dto.name) ?: return@mapNotNull null
            DriveCodeFile(
                id = dto.id,
                name = dto.name,
                type = type,
                sizeBytes = dto.size?.toLongOrNull() ?: 0L,
                modifiedTimeMillis = parseIsoTimestamp(dto.modifiedTime),
                mimeType = dto.mimeType ?: type.mimeType,
                sourceType = DriveSourceType.GOOGLE_DRIVE,
                parentLocationId = folderId
            )
        }
    }

    private fun listFilesFromDeviceFolder(treeUriString: String): List<DriveCodeFile> {
        val treeUri = Uri.parse(treeUriString)
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Pinned device Drive folder is no longer accessible. Please re-pin it.")
        if (!rootDoc.exists() || !rootDoc.canRead()) {
            throw IllegalStateException("Permission lost for pinned device Drive folder. Please re-pin it.")
        }

        return rootDoc.listFiles()
            .asSequence()
            .filter { it.isFile }
            .mapNotNull { doc ->
                val name = doc.name ?: return@mapNotNull null
                val type = CodeFileType.fromFileName(name) ?: return@mapNotNull null
                DriveCodeFile(
                    id = doc.uri.toString(),
                    name = name,
                    type = type,
                    sizeBytes = doc.length(),
                    modifiedTimeMillis = doc.lastModified(),
                    mimeType = doc.type ?: type.mimeType,
                    sourceType = DriveSourceType.DEVICE_FOLDER,
                    parentLocationId = treeUriString
                )
            }
            .sortedByDescending { it.modifiedTimeMillis }
            .toList()
    }

    suspend fun readFileContent(
        file: DriveCodeFile,
        googleAccessToken: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            when (file.sourceType) {
                DriveSourceType.GOOGLE_DRIVE -> {
                    val token = googleAccessToken?.takeIf { it.isNotBlank() }
                        ?: throw DriveUnauthorizedException("Google Drive authorization required to read file.")
                    val response = driveApi.downloadFileContent(
                        authorization = "Bearer $token",
                        fileId = file.id
                    )
                    if (response.code() == 401 || response.code() == 403) {
                        throw DriveUnauthorizedException("Google Drive session expired. Reconnect to read.")
                    }
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Unable to download '${file.name}' (${response.code()}).")
                    }
                    response.body()?.string() ?: ""
                }
                DriveSourceType.DEVICE_FOLDER -> {
                    val uri = Uri.parse(file.id)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw IllegalStateException("Unable to open '${file.name}' from device Drive.")
                }
            }
        }
    }

    suspend fun saveFileToPinnedDrive(
        pinnedDrive: PinnedDrive,
        fileName: String,
        content: String,
        existingFileId: String?,
        googleAccessToken: String?
    ): Result<DriveCodeFile> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedName = ensureHtmlOrCssExtension(fileName)
            val fileType = CodeFileType.fromFileName(normalizedName) ?: CodeFileType.HTML

            when (pinnedDrive.sourceType) {
                DriveSourceType.GOOGLE_DRIVE -> {
                    val token = googleAccessToken?.takeIf { it.isNotBlank() }
                        ?: throw DriveUnauthorizedException("Connect your Google Drive account to save files.")
                    saveToGoogleDrive(
                        accessToken = token,
                        folderId = pinnedDrive.locationId,
                        fileName = normalizedName,
                        fileType = fileType,
                        content = content,
                        existingFileId = existingFileId
                    )
                }
                DriveSourceType.DEVICE_FOLDER -> {
                    saveToDeviceFolder(
                        treeUriString = pinnedDrive.locationId,
                        fileName = normalizedName,
                        fileType = fileType,
                        content = content,
                        existingUriString = existingFileId
                    )
                }
            }
        }
    }

    private suspend fun saveToGoogleDrive(
        accessToken: String,
        folderId: String,
        fileName: String,
        fileType: CodeFileType,
        content: String,
        existingFileId: String?
    ): DriveCodeFile {
        val mediaType = fileType.mimeType.toMediaType()
        if (!existingFileId.isNullOrBlank()) {
            val mediaBody = content.toRequestBody(mediaType)
            val response = driveApi.updateFileMedia(
                authorization = "Bearer $accessToken",
                fileId = existingFileId,
                body = mediaBody
            )
            if (response.code() == 401 || response.code() == 403) {
                throw DriveUnauthorizedException("Google Drive authorization expired.")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to save '$fileName' to Google Drive (${response.code()}).")
            }
            val dto = response.body()!!
            return DriveCodeFile(
                id = dto.id,
                name = dto.name,
                type = fileType,
                sizeBytes = dto.size?.toLongOrNull() ?: content.toByteArray().size.toLong(),
                modifiedTimeMillis = parseIsoTimestamp(dto.modifiedTime),
                mimeType = dto.mimeType ?: fileType.mimeType,
                sourceType = DriveSourceType.GOOGLE_DRIVE,
                parentLocationId = folderId,
                content = content
            )
        } else {
            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", fileType.mimeType)
                if (folderId.isNotBlank() && !folderId.equals("root", ignoreCase = true)) {
                    put("parents", JSONArray().put(folderId))
                }
            }.toString()

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .addPart(content.toRequestBody("${fileType.mimeType}; charset=utf-8".toMediaType()))
                .build()

            val response = driveApi.createFileMultipart(
                authorization = "Bearer $accessToken",
                multipartRelatedBody = multipartBody
            )
            if (response.code() == 401 || response.code() == 403) {
                throw DriveUnauthorizedException("Google Drive authorization expired.")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to upload '$fileName' to Google Drive (${response.code()}).")
            }
            val dto = response.body()!!
            return DriveCodeFile(
                id = dto.id,
                name = dto.name,
                type = fileType,
                sizeBytes = dto.size?.toLongOrNull() ?: content.toByteArray().size.toLong(),
                modifiedTimeMillis = parseIsoTimestamp(dto.modifiedTime),
                mimeType = dto.mimeType ?: fileType.mimeType,
                sourceType = DriveSourceType.GOOGLE_DRIVE,
                parentLocationId = folderId,
                content = content
            )
        }
    }

    private fun saveToDeviceFolder(
        treeUriString: String,
        fileName: String,
        fileType: CodeFileType,
        content: String,
        existingUriString: String?
    ): DriveCodeFile {
        val treeUri = Uri.parse(treeUriString)
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Pinned device Drive folder is unavailable.")

        val targetDoc = existingUriString?.let { uriStr ->
            DocumentFile.fromSingleUri(context, Uri.parse(uriStr))?.takeIf { it.exists() }
        } ?: rootDoc.findFile(fileName)
            ?: rootDoc.createFile(fileType.mimeType, fileName)
            ?: throw IllegalStateException("Unable to create '$fileName' inside pinned folder.")

        context.contentResolver.openOutputStream(targetDoc.uri, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: throw IllegalStateException("Failed to write '$fileName' to pinned folder.")

        return DriveCodeFile(
            id = targetDoc.uri.toString(),
            name = targetDoc.name ?: fileName,
            type = fileType,
            sizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
            modifiedTimeMillis = System.currentTimeMillis(),
            mimeType = fileType.mimeType,
            sourceType = DriveSourceType.DEVICE_FOLDER,
            parentLocationId = treeUriString,
            content = content
        )
    }

    suspend fun readImportedUri(uri: Uri): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(uri) ?: "imported.html"
            if (!CodeFileType.isSupportedFileName(fileName)) {
                throw IllegalArgumentException("Only .html, .htm, and .css files are supported (got '$fileName').")
            }
            val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: throw IllegalStateException("Cannot read selected file.")
            fileName to text
        }
    }

    /**
     * Reads any linked CSS files from the same pinned Drive and injects them inline for live WebView rendering.
     */
    suspend fun buildRenderableHtmlWithDriveCss(
        htmlContent: String,
        availableFiles: List<DriveCodeFile>,
        googleAccessToken: String?
    ): String = withContext(Dispatchers.IO) {
        val cssFiles = availableFiles.filter { it.type == CodeFileType.CSS }
        if (cssFiles.isEmpty()) return@withContext htmlContent

        val linkedHrefs = Regex(
            """<link[^>]+href\s*=\s*["']([^"']+\.css(?:\?[^"']*)?)["'][^>]*>""",
            RegexOption.IGNORE_CASE
        ).findAll(htmlContent)
            .map { match ->
                match.groupValues[1].substringAfterLast('/').substringBefore('?').trim()
            }
            .toSet()

        val targetCssFiles = if (linkedHrefs.isNotEmpty()) {
            cssFiles.filter { css -> linkedHrefs.any { it.equals(css.name, ignoreCase = true) } }
        } else {
            emptyList()
        }

        if (targetCssFiles.isEmpty()) return@withContext htmlContent

        val injectedStyles = buildString {
            targetCssFiles.forEach { cssFile ->
                val cssText = cssFile.content ?: readFileContent(cssFile, googleAccessToken).getOrNull()
                if (!cssText.isNullOrBlank()) {
                    append("\n<style data-drive-css=\"")
                    append(cssFile.name)
                    append("\">\n")
                    append(cssText)
                    append("\n</style>\n")
                }
            }
        }

        if (injectedStyles.isBlank()) return@withContext htmlContent

        val headCloseIdx = htmlContent.indexOf("</head>", ignoreCase = true)
        if (headCloseIdx != -1) {
            htmlContent.substring(0, headCloseIdx) + injectedStyles + htmlContent.substring(headCloseIdx)
        } else {
            injectedStyles + htmlContent
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun ensureHtmlOrCssExtension(rawName: String): String {
        val trimmed = rawName.trim().ifEmpty { "untitled.html" }
        return if (CodeFileType.isSupportedFileName(trimmed)) trimmed else "$trimmed.html"
    }

    private fun sanitizeDriveId(id: String): String {
        return id.replace("'", "\\'").trim().ifEmpty { "root" }
    }

    private fun parseIsoTimestamp(iso: String?): Long {
        if (iso.isNullOrBlank()) return System.currentTimeMillis()
        val normalized = iso.substringBefore('.').removeSuffix("Z")
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(normalized)?.time ?: System.currentTimeMillis()
        }.getOrDefault(System.currentTimeMillis())
    }
}
