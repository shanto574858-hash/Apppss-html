package com.example.model

import kotlinx.serialization.Serializable

@Serializable
enum class DriveSourceType {
    GOOGLE_DRIVE,
    DEVICE_FOLDER
}

enum class CodeFileType(val displayLabel: String, val extension: String, val mimeType: String) {
    HTML("HTML", "html", "text/html"),
    CSS("CSS", "css", "text/css");

    companion object {
        fun fromFileName(fileName: String): CodeFileType? {
            val lower = fileName.trim().lowercase()
            return when {
                lower.endsWith(".html") || lower.endsWith(".htm") -> HTML
                lower.endsWith(".css") -> CSS
                else -> null
            }
        }

        fun isSupportedFileName(fileName: String): Boolean = fromFileName(fileName) != null
    }
}

@Serializable
data class PinnedDrive(
    val id: String,
    val sourceType: DriveSourceType,
    val locationId: String,
    val displayName: String,
    val accountEmail: String? = null,
    val pinnedAtMillis: Long = System.currentTimeMillis()
)

data class DriveCodeFile(
    val id: String,
    val name: String,
    val type: CodeFileType,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val mimeType: String,
    val sourceType: DriveSourceType,
    val parentLocationId: String,
    val content: String? = null
)

data class DriveFolderNode(
    val id: String,
    val name: String,
    val modifiedTimeMillis: Long = 0L
)

enum class FileFilter {
    ALL,
    HTML,
    CSS
}

sealed interface DriveLoadState {
    data object Idle : DriveLoadState
    data object Loading : DriveLoadState
    data object Ready : DriveLoadState
    data class Error(val message: String, val needsAuth: Boolean = false) : DriveLoadState
}
