package com.example

import com.example.auth.GoogleDriveAuthHelper
import com.example.data.DriveRepository
import com.example.model.CodeFileType
import com.example.model.DriveCodeFile
import com.example.model.DriveSourceType
import com.example.ui.components.CodeSyntaxHighlighter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriveCodeLogicTest {

    @Test
    fun fileTypeDetection_acceptsHtmlAndCssOnly() {
        assertEquals(CodeFileType.HTML, CodeFileType.fromFileName("index.html"))
        assertEquals(CodeFileType.HTML, CodeFileType.fromFileName("LANDING.HTM"))
        assertEquals(CodeFileType.CSS, CodeFileType.fromFileName("styles.css"))
        assertNull(CodeFileType.fromFileName("script.js"))
        assertNull(CodeFileType.fromFileName("notes.txt"))
    }

    @Test
    fun folderUrlParser_extractsDriveFolderId() {
        assertEquals(
            "1A2b3C4d5E6f",
            GoogleDriveAuthHelper.extractFolderIdFromInput(
                "https://drive.google.com/drive/folders/1A2b3C4d5E6f?usp=sharing"
            )
        )
        assertEquals(
            "9XyZ_folder",
            GoogleDriveAuthHelper.extractFolderIdFromInput(
                "https://drive.google.com/open?id=9XyZ_folder&authuser=0"
            )
        )
        assertEquals("root", GoogleDriveAuthHelper.extractFolderIdFromInput("My Drive"))
        assertEquals("rawFolder123", GoogleDriveAuthHelper.extractFolderIdFromInput("rawFolder123"))
    }

    @Test
    fun renderableHtml_injectsSiblingCssFromPinnedDrive() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val repo = DriveRepository(context)
        val html = """
            <html>
            <head><link rel="stylesheet" href="theme.css" /></head>
            <body><h1>Hello</h1></body>
            </html>
        """.trimIndent()
        val cssFile = DriveCodeFile(
            id = "css_1",
            name = "theme.css",
            type = CodeFileType.CSS,
            sizeBytes = 32L,
            modifiedTimeMillis = 1000L,
            mimeType = "text/css",
            sourceType = DriveSourceType.GOOGLE_DRIVE,
            parentLocationId = "root",
            content = "body { background: #0f172a; }"
        )

        val rendered = repo.buildRenderableHtmlWithDriveCss(
            htmlContent = html,
            availableFiles = listOf(cssFile),
            googleAccessToken = null
        )

        assertTrue(rendered.contains("data-drive-css=\"theme.css\""))
        assertTrue(rendered.contains("background: #0f172a;"))
    }

    @Test
    fun syntaxHighlighter_producesAnnotatedSpansForHtmlAndCss() {
        val htmlAnnotated = CodeSyntaxHighlighter.highlight("<div class=\"box\">Hi</div>", CodeFileType.HTML, true)
        assertTrue(htmlAnnotated.spanStyles.isNotEmpty())

        val cssAnnotated = CodeSyntaxHighlighter.highlight(".box { color: #38bdf8; }", CodeFileType.CSS, false)
        assertTrue(cssAnnotated.spanStyles.isNotEmpty())
    }
}
