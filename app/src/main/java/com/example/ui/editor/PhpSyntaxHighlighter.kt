package com.example.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

enum class CodeLanguage(val badge: String) {
    PHP("PHP"),
    HTML("HTML"),
    CSS("CSS"),
    JAVASCRIPT("JS"),
    JSON("JSON"),
    SQL("SQL"),
    PLAIN("TEXT");

    companion object {
        fun fromFilePath(path: String?): CodeLanguage {
            val ext = path?.substringAfterLast('.', "")?.lowercase().orEmpty()
            return when (ext) {
                "php", "phtml", "inc" -> PHP
                "html", "htm", "xml", "svg" -> HTML
                "css", "scss", "less" -> CSS
                "js", "mjs", "cjs", "ts", "jsx", "tsx" -> JAVASCRIPT
                "json" -> JSON
                "sql" -> SQL
                else -> PLAIN
            }
        }
    }
}

/**
 * High-performance Compose [AnnotatedString] syntax highlighter powered by [SyntaxHighlightEngine].
 * Maps semantic [SyntaxToken]s to theme-aware [SpanStyle]s with LRU caching for smooth editing.
 */
object PhpSyntaxHighlighter {

    private const val MAX_HIGHLIGHT_LENGTH = 50_000
    private const val MAX_CACHE_ENTRIES = 16

    private data class CacheKey(
        val code: String,
        val language: CodeLanguage,
        val themeId: EditorThemeId,
        val searchQuery: String,
        val activeMatchRange: IntRange?,
        val bracketColorizerEnabled: Boolean,
        val activeBracketPair: Pair<Int, Int>?,
        val syntaxHighlightingEnabled: Boolean,
    )

    private val highlightCache = object : LinkedHashMap<CacheKey, AnnotatedString>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, AnnotatedString>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    fun highlight(
        code: String,
        language: CodeLanguage = CodeLanguage.PHP,
        searchQuery: String = "",
        activeMatchRange: IntRange? = null,
        theme: EditorThemePalette = EditorThemeRegistry.darkPlus,
        bracketColorizerEnabled: Boolean = true,
        activeBracketPair: Pair<Int, Int>? = null,
        syntaxHighlightingEnabled: Boolean = true,
    ): AnnotatedString {
        val key = CacheKey(
            code = code,
            language = language,
            themeId = theme.id,
            searchQuery = searchQuery,
            activeMatchRange = activeMatchRange,
            bracketColorizerEnabled = bracketColorizerEnabled,
            activeBracketPair = activeBracketPair,
            syntaxHighlightingEnabled = syntaxHighlightingEnabled,
        )
        synchronized(highlightCache) {
            highlightCache[key]?.let { return it }
        }

        val result = runCatching {
            buildHighlightedAnnotatedString(
                code = code,
                language = language,
                searchQuery = searchQuery,
                activeMatchRange = activeMatchRange,
                theme = theme,
                bracketColorizerEnabled = bracketColorizerEnabled,
                activeBracketPair = activeBracketPair,
                syntaxHighlightingEnabled = syntaxHighlightingEnabled,
            )
        }.getOrElse {
            buildAnnotatedString {
                append(code)
                addStyle(SpanStyle(color = theme.textPrimary), 0, code.length)
            }
        }

        synchronized(highlightCache) {
            highlightCache[key] = result
        }
        return result
    }

    private fun buildHighlightedAnnotatedString(
        code: String,
        language: CodeLanguage,
        searchQuery: String,
        activeMatchRange: IntRange?,
        theme: EditorThemePalette,
        bracketColorizerEnabled: Boolean,
        activeBracketPair: Pair<Int, Int>?,
        syntaxHighlightingEnabled: Boolean,
    ): AnnotatedString {
        if (!syntaxHighlightingEnabled || code.length > MAX_HIGHLIGHT_LENGTH || language == CodeLanguage.PLAIN) {
            return buildAnnotatedString {
                append(code)
                addStyle(SpanStyle(color = theme.textPrimary), 0, code.length)
                applySearchHighlights(code, searchQuery, activeMatchRange, theme)
            }
        }

        val tokens = SyntaxHighlightEngine.tokenize(code, language)

        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = theme.textPrimary), 0, code.length)

            for (token in tokens) {
                val start = token.range.first.coerceIn(0, code.length)
                val end = (token.range.last + 1).coerceIn(start, code.length)
                if (end > start) {
                    addStyle(styleForToken(token.type, theme), start, end)
                }
            }

            if (bracketColorizerEnabled) {
                applyBracketHighlights(code, activeBracketPair)
            }

            applySearchHighlights(code, searchQuery, activeMatchRange, theme)
        }
    }

    private fun styleForToken(type: SyntaxTokenType, t: EditorThemePalette): SpanStyle = when (type) {
        SyntaxTokenType.PHP_OPEN_TAG,
        SyntaxTokenType.PHP_CLOSE_TAG,
        -> SpanStyle(color = t.syntaxPhpTag, fontWeight = FontWeight.Bold)

        SyntaxTokenType.PHP_CONTROL_KEYWORD ->
            SpanStyle(color = t.syntaxControlKeyword, fontWeight = FontWeight.SemiBold)

        SyntaxTokenType.PHP_KEYWORD,
        SyntaxTokenType.JS_KEYWORD,
        SyntaxTokenType.SQL_KEYWORD,
        SyntaxTokenType.CSS_AT_RULE,
        -> SpanStyle(color = t.syntaxKeyword, fontWeight = FontWeight.SemiBold)

        SyntaxTokenType.PHP_TYPE ->
            SpanStyle(color = t.syntaxClass, fontWeight = FontWeight.Medium)

        SyntaxTokenType.PHP_VARIABLE ->
            SpanStyle(color = t.syntaxVariable)

        SyntaxTokenType.PHP_THIS ->
            SpanStyle(color = t.syntaxSuperglobal, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium)

        SyntaxTokenType.PHP_SUPERGLOBAL ->
            SpanStyle(color = t.syntaxSuperglobal, fontWeight = FontWeight.SemiBold)

        SyntaxTokenType.PHP_FUNCTION ->
            SpanStyle(color = t.syntaxFunction)

        SyntaxTokenType.PHP_PROPERTY ->
            SpanStyle(color = t.syntaxProperty)

        SyntaxTokenType.PHP_CLASS,
        SyntaxTokenType.CSS_SELECTOR,
        -> SpanStyle(color = t.syntaxClass, fontWeight = FontWeight.Medium)

        SyntaxTokenType.PHP_CONSTANT,
        SyntaxTokenType.CSS_COLOR,
        -> SpanStyle(color = t.syntaxConstant, fontWeight = FontWeight.Medium)

        SyntaxTokenType.PHP_ATTRIBUTE ->
            SpanStyle(color = t.syntaxPhpAttribute, fontWeight = FontWeight.Medium)

        SyntaxTokenType.STRING ->
            SpanStyle(color = t.syntaxString)

        SyntaxTokenType.STRING_ESCAPE ->
            SpanStyle(color = t.syntaxStringEscape, fontWeight = FontWeight.SemiBold)

        SyntaxTokenType.NUMBER ->
            SpanStyle(color = t.syntaxNumber)

        SyntaxTokenType.COMMENT ->
            SpanStyle(color = t.syntaxComment, fontStyle = FontStyle.Italic)

        SyntaxTokenType.DOCBLOCK_TAG ->
            SpanStyle(color = t.syntaxDocTag, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Normal)

        SyntaxTokenType.OPERATOR ->
            SpanStyle(color = t.syntaxOperator, fontWeight = FontWeight.Medium)

        SyntaxTokenType.HTML_DOCTYPE ->
            SpanStyle(color = t.syntaxComment, fontWeight = FontWeight.Medium)

        SyntaxTokenType.HTML_TAG ->
            SpanStyle(color = t.syntaxTag, fontWeight = FontWeight.SemiBold)

        SyntaxTokenType.HTML_ATTRIBUTE ->
            SpanStyle(color = t.syntaxAttribute)

        SyntaxTokenType.CSS_PROPERTY,
        SyntaxTokenType.JSON_KEY,
        -> SpanStyle(color = t.syntaxVariable)

        SyntaxTokenType.CSS_VARIABLE ->
            SpanStyle(color = t.syntaxSuperglobal)
    }

    private fun AnnotatedString.Builder.applyBracketHighlights(
        code: String,
        activeBracketPair: Pair<Int, Int>?,
    ) {
        val depthColors = listOf(
            com.example.ui.theme.BracketDepth0,
            com.example.ui.theme.BracketDepth1,
            com.example.ui.theme.BracketDepth2,
        )
        BracketPairAnalyzer.computeBracketDepths(code).forEach { (idx, depth) ->
            if (idx in code.indices) {
                addStyle(
                    SpanStyle(color = depthColors[depth % depthColors.size], fontWeight = FontWeight.Medium),
                    idx,
                    idx + 1,
                )
            }
        }
        if (activeBracketPair != null) {
            val (a, b) = activeBracketPair
            if (a in code.indices) {
                addStyle(
                    SpanStyle(background = com.example.ui.theme.BracketMatchHighlight, fontWeight = FontWeight.Bold),
                    a,
                    a + 1,
                )
            }
            if (b in code.indices) {
                addStyle(
                    SpanStyle(background = com.example.ui.theme.BracketMatchHighlight, fontWeight = FontWeight.Bold),
                    b,
                    b + 1,
                )
            }
        }
    }

    private fun AnnotatedString.Builder.applySearchHighlights(
        code: String,
        searchQuery: String,
        activeMatchRange: IntRange?,
        t: EditorThemePalette,
    ) {
        if (searchQuery.isNotEmpty()) {
            var startIndex = 0
            while (startIndex < code.length) {
                val found = code.indexOf(searchQuery, startIndex, ignoreCase = true)
                if (found < 0) break
                val end = (found + searchQuery.length).coerceAtMost(code.length)
                addStyle(SpanStyle(background = t.searchMatchBg), found, end)
                startIndex = end
            }
        }
        if (activeMatchRange != null && activeMatchRange.first >= 0 && activeMatchRange.last < code.length) {
            addStyle(
                SpanStyle(background = t.activeMatchBg, fontWeight = FontWeight.Bold),
                activeMatchRange.first,
                activeMatchRange.last + 1,
            )
        }
    }

    fun visualTransformation(
        language: CodeLanguage = CodeLanguage.PHP,
        searchQuery: String = "",
        activeMatchRange: IntRange? = null,
        theme: EditorThemePalette = EditorThemeRegistry.darkPlus,
        bracketColorizerEnabled: Boolean = true,
        activeBracketPair: Pair<Int, Int>? = null,
        syntaxHighlightingEnabled: Boolean = true,
    ): VisualTransformation = VisualTransformation { text ->
        TransformedText(
            highlight(
                code = text.text,
                language = language,
                searchQuery = searchQuery,
                activeMatchRange = activeMatchRange,
                theme = theme,
                bracketColorizerEnabled = bracketColorizerEnabled,
                activeBracketPair = activeBracketPair,
                syntaxHighlightingEnabled = syntaxHighlightingEnabled,
            ),
            OffsetMapping.Identity,
        )
    }
}
