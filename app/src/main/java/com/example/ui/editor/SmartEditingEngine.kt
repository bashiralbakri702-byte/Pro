package com.example.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

data class SymbolOccurrenceResult(
    val symbol: String,
    val ranges: List<IntRange>,
    val isPhpVariable: Boolean,
)

data class SmartRenameResult(
    val updatedText: String,
    val replacedCount: Int,
    val newCursorOffset: Int,
)

/**
 * Smart editing operations for mobile coding:
 * 1. Auto-close brackets/quotes/backticks & skip-over closing delimiters.
 * 2. Selection wrapping when typing or inserting a pair delimiter around selected text.
 * 3. HTML/XML tag auto-closing when typing '>' after an opening tag.
 * 4. Cursor symbol detection, all-occurrences highlighting, and whole-file Smart Rename.
 */
object SmartEditingEngine {

    private val PAIR_OPEN_TO_CLOSE = mapOf(
        '(' to ')',
        '{' to '}',
        '[' to ']',
        '"' to '"',
        '\'' to '\'',
        '`' to '`',
    )

    private val CLOSING_DELIMITERS = setOf(')', '}', ']', '"', '\'', '`')

    private val HTML_VOID_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr",
    )

    /**
     * Enhances single-character edits on top of the base auto-indent handler:
     * - Wraps selected text if user types an opening pair character over a non-empty selection.
     * - Skips over an existing closing bracket/quote instead of duplicating it.
     * - Auto-closes opening brackets/quotes and non-void HTML tags.
     */
    fun processSmartEdit(
        previous: TextFieldValue,
        next: TextFieldValue,
        language: CodeLanguage,
        autoClosePairs: Boolean,
    ): TextFieldValue {
        if (!autoClosePairs) return next

        val prevText = previous.text
        val nextText = next.text

        // Case 1: Selection wrap — user had selected text and typed a single pair opener
        val prevSelStart = previous.selection.min.coerceIn(0, prevText.length)
        val prevSelEnd = previous.selection.max.coerceIn(prevSelStart, prevText.length)
        if (prevSelEnd > prevSelStart) {
            val expectedLenAfterSingleCharReplace = prevText.length - (prevSelEnd - prevSelStart) + 1
            if (nextText.length == expectedLenAfterSingleCharReplace &&
                next.selection.collapsed &&
                next.selection.start == prevSelStart + 1 &&
                prevSelStart < nextText.length
            ) {
                val typedChar = nextText[prevSelStart]
                val closeChar = PAIR_OPEN_TO_CLOSE[typedChar]
                if (closeChar != null) {
                    val selectedSlice = prevText.substring(prevSelStart, prevSelEnd)
                    val wrapped = prevText.substring(0, prevSelStart) +
                        typedChar + selectedSlice + closeChar +
                        prevText.substring(prevSelEnd)
                    // Keep the original text selected inside the pair
                    return TextFieldValue(
                        text = wrapped,
                        selection = TextRange(prevSelStart + 1, prevSelEnd + 1),
                    )
                }
            }
            return next
        }

        // Case 2: Single character inserted at collapsed cursor
        if (!previous.selection.collapsed || !next.selection.collapsed) return next
        if (nextText.length != prevText.length + 1) return next
        val cursor = next.selection.start.coerceIn(0, nextText.length)
        if (cursor <= 0 || cursor != previous.selection.start + 1) return next

        val inserted = nextText[cursor - 1]
        val charAfter = nextText.getOrNull(cursor)

        // 2a. Skip-over existing closing delimiter
        if (inserted in CLOSING_DELIMITERS && charAfter == inserted) {
            // Avoid skipping if user is typing a quote right after an escape '\'
            val prevChar = nextText.getOrNull(cursor - 2)
            if (prevChar != '\\') {
                val collapsed = nextText.removeRange(cursor - 1, cursor)
                return TextFieldValue(collapsed, TextRange(cursor.coerceIn(0, collapsed.length)))
            }
        }

        // 2b. Auto-close bracket or quote
        val closer = PAIR_OPEN_TO_CLOSE[inserted]
        if (closer != null) {
            val prevChar = nextText.getOrNull(cursor - 2)
            val isQuote = inserted == '"' || inserted == '\'' || inserted == '`'
            val shouldClose = when {
                prevChar == '\\' -> false
                isQuote && prevChar != null && (prevChar.isLetterOrDigit() || prevChar == '_') -> false
                charAfter != null && (charAfter.isLetterOrDigit() || charAfter == '_') -> false
                else -> true
            }
            if (shouldClose) {
                val updated = nextText.substring(0, cursor) + closer + nextText.substring(cursor)
                return TextFieldValue(updated, TextRange(cursor))
            }
        }

        // 2c. Auto-close HTML tag when typing '>' in HTML or PHP templates
        if (inserted == '>' && (language == CodeLanguage.HTML || language == CodeLanguage.PHP)) {
            val closedTag = tryAutoCloseHtmlTag(nextText, cursor)
            if (closedTag != null) return closedTag
        }

        return next
    }

    /**
     * Wraps the currently selected range with [open]/[close], or inserts [open]+[close] at cursor
     * placing the cursor between them.
     */
    fun wrapOrInsertPair(value: TextFieldValue, open: String, close: String): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(start, text.length)
        return if (end > start) {
            val selected = text.substring(start, end)
            val updated = text.substring(0, start) + open + selected + close + text.substring(end)
            TextFieldValue(
                text = updated,
                selection = TextRange(start + open.length, start + open.length + selected.length),
            )
        } else {
            val updated = text.substring(0, start) + open + close + text.substring(end)
            TextFieldValue(
                text = updated,
                selection = TextRange((start + open.length).coerceIn(0, updated.length)),
            )
        }
    }

    private fun tryAutoCloseHtmlTag(text: String, cursorAfterGt: Int): TextFieldValue? {
        if (cursorAfterGt < 3) return null
        // Ignore self-closing '/>' or PHP '?>' or arrow '->' or '=>'
        val charBeforeGt = text[cursorAfterGt - 2]
        if (charBeforeGt == '/' || charBeforeGt == '?' || charBeforeGt == '-' || charBeforeGt == '=') {
            return null
        }

        // Search backwards up to 160 chars for the matching '<'
        val searchStart = (cursorAfterGt - 160).coerceAtLeast(0)
        val openLt = text.lastIndexOf('<', cursorAfterGt - 2)
        if (openLt < searchStart) return null

        val insideTag = text.substring(openLt + 1, cursorAfterGt - 1)
        if (insideTag.isEmpty() || insideTag.startsWith("/") || insideTag.startsWith("!") || insideTag.startsWith("?")) {
            return null
        }
        // Reject if another '>' occurred between '<' and cursor
        if (insideTag.contains('>')) return null

        val tagName = insideTag.takeWhile { it.isLetterOrDigit() || it == '-' || it == ':' }
        if (tagName.isEmpty() || !tagName.first().isLetter()) return null
        if (tagName.lowercase() in HTML_VOID_TAGS) return null

        val closing = "</$tagName>"
        // Don't double-insert if the closing tag is already immediately after cursor
        if (text.regionMatches(cursorAfterGt, closing, 0, closing.length, ignoreCase = true)) {
            return null
        }

        val updated = text.substring(0, cursorAfterGt) + closing + text.substring(cursorAfterGt)
        return TextFieldValue(updated, TextRange(cursorAfterGt))
    }

    /**
     * Extracts the `$variable` or identifier token currently touching [cursorOffset]
     * and returns all whole-token occurrences in [text].
     */
    fun findOccurrencesAtCursor(
        text: String,
        cursorOffset: Int,
        language: CodeLanguage,
    ): SymbolOccurrenceResult? {
        if (text.isEmpty()) return null
        val safeCursor = cursorOffset.coerceIn(0, text.length)

        // Probe either the char at cursor or just before cursor
        val anchor = when {
            safeCursor < text.length && isIdentChar(text[safeCursor]) -> safeCursor
            safeCursor > 0 && isIdentChar(text[safeCursor - 1]) -> safeCursor - 1
            else -> return null
        }

        var start = anchor
        while (start > 0 && isIdentChar(text[start - 1])) start--
        // Include leading '$' for PHP variables
        val hasDollar = start > 0 && text[start - 1] == '$'
        if (hasDollar) start--

        var end = anchor + 1
        while (end < text.length && isIdentChar(text[end])) end++

        val token = text.substring(start, end)
        val isPhpVar = token.startsWith("$") && token.length >= 2 && (token[1].isLetter() || token[1] == '_')
        val isValidIdent = !token.startsWith("$") && token.length >= 2 && (token[0].isLetter() || token[0] == '_')

        if (!isPhpVar && !isValidIdent) return null
        // Skip very short common noise words if not a PHP variable
        if (!isPhpVar && language == CodeLanguage.PHP && token in SKIP_PHP_NOISE) return null

        val ranges = findAllWholeTokenRanges(text, token, isPhpVar)
        if (ranges.isEmpty()) return null

        return SymbolOccurrenceResult(
            symbol = token,
            ranges = ranges,
            isPhpVariable = isPhpVar,
        )
    }

    fun findAllWholeTokenRanges(text: String, token: String, isPhpVariable: Boolean): List<IntRange> {
        if (token.isEmpty() || text.isEmpty()) return emptyList()
        val matches = mutableListOf<IntRange>()
        var idx = text.indexOf(token, 0)
        while (idx >= 0) {
            val endExclusive = idx + token.length
            val leftOk = idx == 0 || (!isIdentChar(text[idx - 1]) && (isPhpVariable || text[idx - 1] != '$'))
            val rightOk = endExclusive >= text.length || !isIdentChar(text[endExclusive])
            if (leftOk && rightOk) {
                matches += idx until endExclusive
            }
            idx = text.indexOf(token, idx + 1)
        }
        return matches
    }

    /**
     * Replaces all whole-token occurrences of [oldSymbol] with [newSymbol] safely.
     * Automatically preserves leading `$` if renaming a PHP variable and user omitted it.
     */
    fun renameAllOccurrences(
        text: String,
        oldSymbol: String,
        rawNewSymbol: String,
        currentCursor: Int,
    ): SmartRenameResult? {
        val trimmedNew = rawNewSymbol.trim()
        if (oldSymbol.isEmpty() || trimmedNew.isEmpty()) return null
        val isPhpVar = oldSymbol.startsWith("$")
        val normalizedNew = if (isPhpVar && !trimmedNew.startsWith("$")) "$$trimmedNew" else trimmedNew

        // Validate identifier syntax
        val identBody = if (isPhpVar) normalizedNew.drop(1) else normalizedNew
        if (identBody.isEmpty() || !(identBody[0].isLetter() || identBody[0] == '_')) return null
        if (identBody.any { !isIdentChar(it) }) return null
        if (normalizedNew == oldSymbol) return null

        val ranges = findAllWholeTokenRanges(text, oldSymbol, isPhpVar)
        if (ranges.isEmpty()) return null

        val sb = StringBuilder(text.length + (normalizedNew.length - oldSymbol.length) * ranges.size)
        var lastPos = 0
        var adjustedCursor = currentCursor.coerceIn(0, text.length)
        val delta = normalizedNew.length - oldSymbol.length

        for (range in ranges) {
            sb.append(text, lastPos, range.first)
            sb.append(normalizedNew)
            if (range.first < currentCursor) {
                adjustedCursor += delta
            }
            lastPos = range.last + 1
        }
        sb.append(text, lastPos, text.length)
        val resultText = sb.toString()
        return SmartRenameResult(
            updatedText = resultText,
            replacedCount = ranges.size,
            newCursorOffset = adjustedCursor.coerceIn(0, resultText.length),
        )
    }

    private fun isIdentChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'

    private val SKIP_PHP_NOISE = setOf(
        "if", "as", "or", "do", "in", "to", "of", "on", "is", "by", "at", "an",
    )
}
