package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.model.CodeFileType
import com.example.ui.theme.SyntaxAttrDark
import com.example.ui.theme.SyntaxAttrLight
import com.example.ui.theme.SyntaxCommentDark
import com.example.ui.theme.SyntaxCommentLight
import com.example.ui.theme.SyntaxCssPropDark
import com.example.ui.theme.SyntaxCssPropLight
import com.example.ui.theme.SyntaxCssSelectorDark
import com.example.ui.theme.SyntaxCssSelectorLight
import com.example.ui.theme.SyntaxStringDark
import com.example.ui.theme.SyntaxStringLight
import com.example.ui.theme.SyntaxTagDark
import com.example.ui.theme.SyntaxTagLight

object CodeSyntaxHighlighter {

    fun highlight(
        code: String,
        type: CodeFileType,
        isDark: Boolean
    ): AnnotatedString {
        if (code.length > 50_000) {
            return AnnotatedString(code)
        }
        return when (type) {
            CodeFileType.HTML -> highlightHtml(code, isDark)
            CodeFileType.CSS -> highlightCss(code, isDark)
        }
    }

    private fun highlightHtml(code: String, isDark: Boolean): AnnotatedString {
        val tagColor = if (isDark) SyntaxTagDark else SyntaxTagLight
        val attrColor = if (isDark) SyntaxAttrDark else SyntaxAttrLight
        val strColor = if (isDark) SyntaxStringDark else SyntaxStringLight
        val commentColor = if (isDark) SyntaxCommentDark else SyntaxCommentLight

        return buildAnnotatedString {
            append(code)

            // HTML Comments <!-- ... -->
            Regex("<!--([\\s\\S]*?)-->").findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = commentColor, fontStyle = FontStyle.Italic),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // HTML Tags </?tagName
            Regex("</?[a-zA-Z0-9!-]+").findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Closing angle brackets
            Regex("/?>").findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Attributes inside tags (word=)
            Regex("\\s([a-zA-Z-:]+)(?=\\s*=)").findAll(code).forEach { match ->
                val group = match.groups[1] ?: return@forEach
                addStyle(
                    SpanStyle(color = attrColor),
                    group.range.first,
                    group.range.last + 1
                )
            }

            // Quoted strings
            Regex("\"[^\"]*\"|'[^']*'").findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = strColor),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }
    }

    private fun highlightCss(code: String, isDark: Boolean): AnnotatedString {
        val selectorColor = if (isDark) SyntaxCssSelectorDark else SyntaxCssSelectorLight
        val propColor = if (isDark) SyntaxCssPropDark else SyntaxCssPropLight
        val strColor = if (isDark) SyntaxStringDark else SyntaxStringLight
        val commentColor = if (isDark) SyntaxCommentDark else SyntaxCommentLight
        val valueAccent = if (isDark) SyntaxAttrDark else SyntaxAttrLight

        return buildAnnotatedString {
            append(code)

            // Selectors before '{'
            Regex("([^{}\\n]+)(?=\\s*\\{)").findAll(code).forEach { match ->
                val group = match.groups[1] ?: return@forEach
                addStyle(
                    SpanStyle(color = selectorColor, fontWeight = FontWeight.SemiBold),
                    group.range.first,
                    group.range.last + 1
                )
            }

            // CSS Properties before ':'
            Regex("([a-zA-Z-]+)(?=\\s*:)").findAll(code).forEach { match ->
                val group = match.groups[1] ?: return@forEach
                addStyle(
                    SpanStyle(color = propColor),
                    group.range.first,
                    group.range.last + 1
                )
            }

            // Hex colors and numeric units
            Regex("#[0-9a-fA-F]{3,8}|\\b\\d+(?:\\.\\d+)?(?:px|rem|em|%|vh|vw|deg|s|ms)?\\b")
                .findAll(code)
                .forEach { match ->
                    addStyle(
                        SpanStyle(color = valueAccent),
                        match.range.first,
                        match.range.last + 1
                    )
                }

            // Strings
            Regex("\"[^\"]*\"|'[^']*'").findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = strColor),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Comments /* ... */
            Regex("/\\*[\\s\\S]*?\\*/").findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = commentColor, fontStyle = FontStyle.Italic),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }
    }

    fun buildCssShowcaseHtml(cssContent: String, cssFileName: String): String {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$cssFileName Preview</title>
              <style>
                body { font-family: system-ui, sans-serif; margin: 16px; }
                .dc-preview-banner { font-size: 12px; opacity: 0.7; margin-bottom: 14px; }
              </style>
              <style>
                $cssContent
              </style>
            </head>
            <body>
              <div class="dc-preview-banner">Live CSS Preview: <strong>$cssFileName</strong></div>
              <header>
                <h1>Heading One Showcase</h1>
                <p class="subtitle">Paragraph text, <a href="#">inline links</a>, and <code>code</code> elements styled by your CSS.</p>
              </header>
              <main>
                <section class="card container box">
                  <h2>Card / Container Component</h2>
                  <p>Testing margins, padding, typography, borders, and surface colors defined in <strong>$cssFileName</strong>.</p>
                  <button class="btn primary">Primary Action</button>
                  <button class="btn secondary">Secondary</button>
                </section>
                <ul>
                  <li>Navigation or List Item 1</li>
                  <li>Navigation or List Item 2</li>
                  <li>Navigation or List Item 3</li>
                </ul>
              </main>
            </body>
            </html>
        """.trimIndent()
    }

    val starterHtmlTemplate = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>DriveCode Page</title>
          <link rel="stylesheet" href="styles.css" />
        </head>
        <body>
          <main class="card">
            <h1>Hello from DriveCode</h1>
            <p>Edit this HTML file and save it directly to your pinned Drive.</p>
            <button class="btn">Explore</button>
          </main>
        </body>
        </html>
    """.trimIndent()

    val starterCssTemplate = """
        * {
          box-sizing: border-box;
        }

        body {
          margin: 0;
          padding: 24px;
          font-family: system-ui, -apple-system, sans-serif;
          background: #0f172a;
          color: #f8fafc;
        }

        .card {
          max-width: 520px;
          margin: 0 auto;
          padding: 24px;
          border-radius: 16px;
          background: #1e293b;
          border: 1px solid #334155;
        }

        .btn {
          margin-top: 12px;
          padding: 10px 18px;
          border: none;
          border-radius: 10px;
          background: #0ea5e9;
          color: #082f49;
          font-weight: 700;
        }
    """.trimIndent()
}
