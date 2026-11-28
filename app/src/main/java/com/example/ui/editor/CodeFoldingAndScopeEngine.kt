package com.example.ui.editor

/**
 * Advanced Find & Replace engine supporting Case-Sensitive (Aa) and Regex (.*) matching
 * without ever throwing on incomplete/invalid regex patterns typed interactively.
 */
object AdvancedSearchEngine {

    data class SearchResult(
        val matches: List<IntRange>,
        val regexError: String? = null,
    )

    fun findMatches(
        text: String,
        query: String,
        caseSensitive: Boolean = false,
        useRegex: Boolean = false,
    ): SearchResult {
        if (query.isEmpty() || text.isEmpty()) return SearchResult(emptyList())

        if (!useRegex) {
            val matches = mutableListOf<IntRange>()
            var idx = 0
            while (idx <= text.length - query.length) {
                val found = text.indexOf(query, startIndex = idx, ignoreCase = !caseSensitive)
                if (found < 0) break
                val endExclusive = found + query.length
                matches += found until endExclusive
                idx = endExclusive
            }
            return SearchResult(matches)
        }

        val regex = try {
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(query, options)
        } catch (e: Exception) {
            return SearchResult(
                matches = emptyList(),
                regexError = "تعبير نمطي غير مكتمل: ${e.message?.substringBefore('\n') ?: "صيغة غير صالحة"}",
            )
        }

        val matches = mutableListOf<IntRange>()
        var cursor = 0
        var guard = 0
        while (cursor <= text.length && guard < 10_000) {
            guard++
            val result = regex.find(text, startIndex = cursor) ?: break
            val range = result.range
            if (!range.isEmpty()) {
                matches += range
                cursor = range.last + 1
            } else {
                // Prevent infinite loop on zero-length matches such as ^ or .*
                cursor = result.range.first + 1
            }
        }
        return SearchResult(matches)
    }

    fun replaceSingle(
        text: String,
        range: IntRange,
        replacement: String,
    ): Pair<String, Int> {
        if (range.first < 0 || range.last >= text.length || range.first > range.last) {
            return text to 0
        }
        val updated = text.replaceRange(range.first, range.last + 1, replacement)
        val nextCursor = (range.first + replacement.length).coerceIn(0, updated.length)
        return updated to nextCursor
    }

    fun replaceAll(
        text: String,
        query: String,
        replacement: String,
        caseSensitive: Boolean = false,
        useRegex: Boolean = false,
    ): String {
        if (query.isEmpty() || text.isEmpty()) return text
        if (!useRegex) {
            return text.replace(query, replacement, ignoreCase = !caseSensitive)
        }
        val regex = try {
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(query, options)
        } catch (_: Exception) {
            return text
        }
        return try {
            regex.replace(text, replacement)
        } catch (_: Exception) {
            text
        }
    }
}

enum class ScopeKind(val badge: String) {
    CLASS("C"),
    INTERFACE("I"),
    TRAIT("T"),
    FUNCTION("fn"),
    METHOD("m"),
    SELECTOR("#"),
    TAG("<>"),
}

data class ScopeSymbol(
    val name: String,
    val kind: ScopeKind,
    val startLine: Int,
    val endLine: Int,
)

/**
 * Extracts hierarchical symbols (classes, traits, interfaces, functions, methods, CSS rules, HTML landmarks)
 * with exact line spans so the Sticky Scope Breadcrumbs bar tracks the user's cursor in real time.
 */
object ScopeBreadcrumbAnalyzer {

    private val phpClassRegex = Regex("""^\s*(?:(?:abstract|final|readonly)\s+)?(class|interface|trait)\s+([A-Za-z_][A-Za-z0-9_]*)""")
    private val phpFuncRegex = Regex("""^\s*(?:(?:public|protected|private|static|final|abstract)\s+)*function\s+&?\s*([A-Za-z_][A-Za-z0-9_]*)\s*\(""")
    private val jsClassRegex = Regex("""^\s*(?:export\s+(?:default\s+)?)?class\s+([A-Za-z_$][A-Za-z0-9_$]*)""")
    private val jsFuncRegex = Regex("""^\s*(?:export\s+(?:default\s+)?)?(?:async\s+)?function\s+([A-Za-z_$][A-Za-z0-9_$]*)\s*\(""")
    private val jsArrowRegex = Regex("""^\s*(?:export\s+)?(?:const|let|var)\s+([A-Za-z_$][A-Za-z0-9_$]*)\s*=\s*(?:async\s+)?(?:\([^)]*\)|[A-Za-z_$][A-Za-z0-9_$]*)\s*=>""")
    private val cssSelectorRegex = Regex("""^\s*([.#@A-Za-z][^{;]{0,60}?)\s*\{""")
    private val htmlLandmarkRegex = Regex("""<\s*(header|nav|main|section|article|aside|form|footer|table|script|style)\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val idAttrRegex = Regex("""id\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val classAttrRegex = Regex("""class\s*=\s*["']([^"'\s]+)""", RegexOption.IGNORE_CASE)

    fun extractSymbols(text: String, language: CodeLanguage): List<ScopeSymbol> {
        if (text.isBlank()) return emptyList()
        val lines = text.split('\n')
        return when (language) {
            CodeLanguage.PHP, CodeLanguage.JAVASCRIPT, CodeLanguage.CSS -> extractBraceScopedSymbols(lines, language)
            CodeLanguage.HTML -> extractHtmlLandmarks(lines)
            else -> emptyList()
        }
    }

    fun enclosingScopeAtLine(text: String, oneBasedLine: Int, language: CodeLanguage): List<ScopeSymbol> {
        val symbols = extractSymbols(text, language)
        return symbols
            .filter { oneBasedLine in it.startLine..it.endLine }
            .sortedWith(compareBy<ScopeSymbol> { it.startLine }.thenByDescending { it.endLine - it.startLine })
    }

    private fun extractBraceScopedSymbols(lines: List<String>, language: CodeLanguage): List<ScopeSymbol> {
        val results = mutableListOf<ScopeSymbol>()
        data class OpenScope(val name: String, val kind: ScopeKind, val startLine: Int, val openBraceDepth: Int)
        val stack = ArrayDeque<OpenScope>()
        var braceDepth = 0

        lines.forEachIndexed { idx, rawLine ->
            val lineNum = idx + 1
            val trimmed = rawLine.trim()
            val isComment = trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*") || trimmed.startsWith("#")

            if (!isComment) {
                val detected: Pair<String, ScopeKind>? = when (language) {
                    CodeLanguage.PHP -> {
                        val cls = phpClassRegex.find(rawLine)
                        if (cls != null) {
                            val kind = when (cls.groupValues[1].lowercase()) {
                                "interface" -> ScopeKind.INTERFACE
                                "trait" -> ScopeKind.TRAIT
                                else -> ScopeKind.CLASS
                            }
                            cls.groupValues[2] to kind
                        } else {
                            val fn = phpFuncRegex.find(rawLine)
                            if (fn != null) {
                                val inClass = stack.any { it.kind == ScopeKind.CLASS || it.kind == ScopeKind.TRAIT || it.kind == ScopeKind.INTERFACE }
                                "${fn.groupValues[1]}()" to (if (inClass) ScopeKind.METHOD else ScopeKind.FUNCTION)
                            } else {
                                null
                            }
                        }
                    }
                    CodeLanguage.JAVASCRIPT -> {
                        val cls = jsClassRegex.find(rawLine)
                        val fn = jsFuncRegex.find(rawLine) ?: jsArrowRegex.find(rawLine)
                        when {
                            cls != null -> cls.groupValues[1] to ScopeKind.CLASS
                            fn != null -> "${fn.groupValues[1]}()" to ScopeKind.FUNCTION
                            else -> null
                        }
                    }
                    CodeLanguage.CSS -> {
                        val sel = cssSelectorRegex.find(rawLine)
                        if (sel != null) {
                            sel.groupValues[1].trim().take(32) to ScopeKind.SELECTOR
                        } else {
                            null
                        }
                    }
                    else -> null
                }

                val opens = countCharOutsideStrings(rawLine, '{')
                val closes = countCharOutsideStrings(rawLine, '}')

                if (detected != null) {
                    if (opens > 0) {
                        val targetDepth = braceDepth
                        stack.addLast(OpenScope(detected.first, detected.second, lineNum, targetDepth))
                    } else {
                        // Brace may appear on next line or single-line declaration
                        val nextHasBrace = lines.getOrNull(idx + 1)?.contains('{') == true
                        if (nextHasBrace) {
                            stack.addLast(OpenScope(detected.first, detected.second, lineNum, braceDepth))
                        } else {
                            results += ScopeSymbol(detected.first, detected.second, lineNum, lineNum)
                        }
                    }
                }

                braceDepth = (braceDepth + opens - closes).coerceAtLeast(0)
                while (stack.isNotEmpty() && closes > 0 && braceDepth <= stack.last().openBraceDepth) {
                    val closed = stack.removeLast()
                    results += ScopeSymbol(closed.name, closed.kind, closed.startLine, lineNum)
                }
            }
        }

        // Unclosed scopes extend to EOF
        while (stack.isNotEmpty()) {
            val open = stack.removeLast()
            results += ScopeSymbol(open.name, open.kind, open.startLine, lines.size)
        }

        return results.sortedBy { it.startLine }
    }

    private fun extractHtmlLandmarks(lines: List<String>): List<ScopeSymbol> {
        val results = mutableListOf<ScopeSymbol>()
        data class OpenTag(val tag: String, val label: String, val startLine: Int)
        val stack = ArrayDeque<OpenTag>()

        lines.forEachIndexed { idx, line ->
            val lineNum = idx + 1
            htmlLandmarkRegex.findAll(line).forEach { m ->
                val tag = m.groupValues[1].lowercase()
                val attrs = m.groupValues[2]
                val id = idAttrRegex.find(attrs)?.groupValues?.get(1)
                val cls = classAttrRegex.find(attrs)?.groupValues?.get(1)
                val label = when {
                    !id.isNullOrBlank() -> "<$tag#$id>"
                    !cls.isNullOrBlank() -> "<$tag.$cls>"
                    else -> "<$tag>"
                }
                val selfClosing = line.contains("</$tag>", ignoreCase = true)
                if (selfClosing) {
                    results += ScopeSymbol(label, ScopeKind.TAG, lineNum, lineNum)
                } else {
                    stack.addLast(OpenTag(tag, label, lineNum))
                }
            }
            val closeRegex = Regex("""</\s*(header|nav|main|section|article|aside|form|footer|table|script|style)\s*>""", RegexOption.IGNORE_CASE)
            closeRegex.findAll(line).forEach { m ->
                val tag = m.groupValues[1].lowercase()
                val matchIdx = stack.indexOfLast { it.tag == tag }
                if (matchIdx >= 0) {
                    val opened = stack.removeAt(matchIdx)
                    if (opened.startLine < lineNum) {
                        results += ScopeSymbol(opened.label, ScopeKind.TAG, opened.startLine, lineNum)
                    }
                }
            }
        }
        while (stack.isNotEmpty()) {
            val open = stack.removeLast()
            results += ScopeSymbol(open.label, ScopeKind.TAG, open.startLine, lines.size)
        }
        return results.sortedBy { it.startLine }
    }

    internal fun countCharOutsideStrings(line: String, target: Char): Int {
        var count = 0
        var inSingle = false
        var inDouble = false
        var escaped = false
        for (i in line.indices) {
            val ch = line[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && (inSingle || inDouble)) {
                escaped = true
                continue
            }
            if (ch == '\'' && !inDouble) {
                inSingle = !inSingle
                continue
            }
            if (ch == '"' && !inSingle) {
                inDouble = !inDouble
                continue
            }
            if (!inSingle && !inDouble) {
                if (ch == '/' && i + 1 < line.length && line[i + 1] == '/') break
                if (ch == target) count++
            }
        }
        return count
    }
}

data class FoldableRegion(
    val startLine: Int, // 1-based inclusive
    val endLine: Int,   // 1-based inclusive, always > startLine
    val label: String,
) {
    val hiddenLineCount: Int get() = (endLine - startLine).coerceAtLeast(1)
}

data class CodeFoldProjection(
    val visibleText: String,
    val visibleLineToRealLine: List<Int>,
    val foldedStartToRegion: Map<Int, FoldableRegion>,
    val activeFoldRegions: List<FoldableRegion>,
) {
    fun realLineToVisibleIndex(realLine: Int): Int {
        val exact = visibleLineToRealLine.indexOf(realLine)
        if (exact >= 0) return exact
        // If inside a folded region, snap to its folded header line
        val idx = visibleLineToRealLine.indexOfLast { it <= realLine }
        return idx.coerceAtLeast(0)
    }
}

/**
 * Safe Code Folding Engine:
 * - Detects multi-line foldable blocks ({ ... } and multi-line HTML <tag>...</tag>).
 * - Projects visible folded text with compact inline fold markers.
 * - Reconstructs the COMPLETE source text when the user edits around folded blocks,
 *   guaranteeing folded lines are NEVER lost on edit, save, or PHP execution.
 */
object CodeFoldingEngine {

    private const val FOLD_MARKER_PREFIX = "  /* ⋯ +"
    private const val FOLD_MARKER_SUFFIX = " */"
    private val htmlOpenTagRegex = Regex("""<\s*([A-Za-z][A-Za-z0-9-]*)\b[^/>]*>""")
    private val htmlCloseTagRegex = Regex("""</\s*([A-Za-z][A-Za-z0-9-]*)\s*>""")
    private val voidHtmlTags = setOf("br", "hr", "img", "input", "meta", "link", "area", "base", "col", "embed", "source", "track", "wbr")

    fun foldMarkerFor(hiddenLines: Int): String = "$FOLD_MARKER_PREFIX$hiddenLines أسطر$FOLD_MARKER_SUFFIX"

    fun detectFoldableRegions(text: String, language: CodeLanguage): List<FoldableRegion> {
        if (text.isBlank()) return emptyList()
        val lines = text.split('\n')
        if (lines.size < 2) return emptyList()

        val braceRegions = detectBraceRegions(lines)
        val tagRegions = if (language == CodeLanguage.HTML || language == CodeLanguage.PHP) {
            detectHtmlTagRegions(lines)
        } else {
            emptyList()
        }

        // Deduplicate by startLine, preferring wider meaningful span
        return (braceRegions + tagRegions)
            .filter { it.endLine > it.startLine }
            .groupBy { it.startLine }
            .values
            .map { candidates -> candidates.maxBy { it.endLine - it.startLine } }
            .sortedBy { it.startLine }
    }

    private fun detectBraceRegions(lines: List<String>): List<FoldableRegion> {
        val stack = ArrayDeque<Pair<Int, String>>() // (1-based startLine, preview label)
        val regions = mutableListOf<FoldableRegion>()

        lines.forEachIndexed { idx, line ->
            val lineNum = idx + 1
            val trimmed = line.trim()
            if (trimmed.startsWith("//") || trimmed.startsWith("#")) return@forEachIndexed

            val opens = ScopeBreadcrumbAnalyzer.countCharOutsideStrings(line, '{')
            val closes = ScopeBreadcrumbAnalyzer.countCharOutsideStrings(line, '}')

            repeat(opens) {
                stack.addLast(lineNum to trimmed.take(36))
            }
            repeat(closes) {
                if (stack.isNotEmpty()) {
                    val (startLine, label) = stack.removeLast()
                    if (lineNum > startLine) {
                        regions += FoldableRegion(startLine = startLine, endLine = lineNum, label = label)
                    }
                }
            }
        }
        return regions
    }

    private fun detectHtmlTagRegions(lines: List<String>): List<FoldableRegion> {
        val stack = ArrayDeque<Triple<String, Int, String>>()
        val regions = mutableListOf<FoldableRegion>()

        lines.forEachIndexed { idx, line ->
            val lineNum = idx + 1
            htmlOpenTagRegex.findAll(line).forEach { match ->
                val tag = match.groupValues[1].lowercase()
                if (tag !in voidHtmlTags && !match.value.endsWith("/>")) {
                    val closedSameLine = Regex("</\\s*$tag\\s*>", RegexOption.IGNORE_CASE).containsMatchIn(line.substring(match.range.last + 1))
                    if (!closedSameLine) {
                        stack.addLast(Triple(tag, lineNum, "<$tag>"))
                    }
                }
            }
            htmlCloseTagRegex.findAll(line).forEach { match ->
                val tag = match.groupValues[1].lowercase()
                val matchIdx = stack.indexOfLast { it.first == tag }
                if (matchIdx >= 0) {
                    val (_, startLine, label) = stack.removeAt(matchIdx)
                    if (lineNum > startLine + 1) {
                        regions += FoldableRegion(startLine = startLine, endLine = lineNum, label = label)
                    }
                }
            }
        }
        return regions
    }

    fun project(
        fullText: String,
        collapsedStartLines: Set<Int>,
        language: CodeLanguage,
    ): CodeFoldProjection {
        val lines = fullText.split('\n')
        if (collapsedStartLines.isEmpty()) {
            return CodeFoldProjection(
                visibleText = fullText,
                visibleLineToRealLine = List(lines.size) { it + 1 },
                foldedStartToRegion = emptyMap(),
                activeFoldRegions = emptyList(),
            )
        }

        val allRegions = detectFoldableRegions(fullText, language)
        val regionByStart = allRegions.associateBy { it.startLine }

        // Select valid outer non-overlapping collapsed regions
        val activeRegions = mutableListOf<FoldableRegion>()
        val foldedByStart = linkedMapOf<Int, FoldableRegion>()
        var skipUntilLine = -1

        for (lineNum in 1..lines.size) {
            if (lineNum <= skipUntilLine) continue
            if (lineNum in collapsedStartLines) {
                val region = regionByStart[lineNum]
                if (region != null && region.endLine <= lines.size) {
                    activeRegions += region
                    foldedByStart[lineNum] = region
                    skipUntilLine = region.endLine
                }
            }
        }

        if (activeRegions.isEmpty()) {
            return CodeFoldProjection(
                visibleText = fullText,
                visibleLineToRealLine = List(lines.size) { it + 1 },
                foldedStartToRegion = emptyMap(),
                activeFoldRegions = emptyList(),
            )
        }

        val visibleLines = mutableListOf<String>()
        val lineMap = mutableListOf<Int>()
        var lineIdx = 0
        while (lineIdx < lines.size) {
            val lineNum = lineIdx + 1
            val region = foldedByStart[lineNum]
            if (region != null) {
                visibleLines += lines[lineIdx] + foldMarkerFor(region.hiddenLineCount)
                lineMap += lineNum
                lineIdx = region.endLine // jumps past region.endLine (1-based) to next 0-based index
            } else {
                visibleLines += lines[lineIdx]
                lineMap += lineNum
                lineIdx++
            }
        }

        return CodeFoldProjection(
            visibleText = visibleLines.joinToString("\n"),
            visibleLineToRealLine = lineMap,
            foldedStartToRegion = foldedByStart,
            activeFoldRegions = activeRegions,
        )
    }

    /**
     * Safely merges user edits made in the folded [editedVisibleText] back into [originalFullText]
     * so hidden folded lines are preserved intact and never deleted on edit/save/run.
     */
    fun mergeEditedVisibleText(
        originalFullText: String,
        previousProjection: CodeFoldProjection,
        editedVisibleText: String,
    ): String {
        if (previousProjection.activeFoldRegions.isEmpty()) return editedVisibleText

        val originalLines = originalFullText.split('\n')
        val editedLines = editedVisibleText.split('\n')

        // Build ordered queue of (markerToken, hiddenSlice) for each active folded region
        data class FoldPayload(
            val marker: String,
            val originalHeader: String,
            val hiddenLines: List<String>,
        )

        val payloads = previousProjection.activeFoldRegions.map { region ->
            val headerIdx = (region.startLine - 1).coerceIn(0, originalLines.lastIndex)
            val hiddenStart = region.startLine.coerceAtMost(originalLines.size)
            val hiddenEndExclusive = region.endLine.coerceAtMost(originalLines.size)
            FoldPayload(
                marker = foldMarkerFor(region.hiddenLineCount),
                originalHeader = originalLines[headerIdx],
                hiddenLines = if (hiddenStart < hiddenEndExclusive) {
                    originalLines.subList(hiddenStart, hiddenEndExclusive)
                } else {
                    emptyList()
                },
            )
        }

        var nextPayloadIdx = 0
        val reconstructed = ArrayList<String>(originalLines.size + 8)

        for (editedLine in editedLines) {
            if (nextPayloadIdx < payloads.size) {
                val payload = payloads[nextPayloadIdx]
                val markerIndex = editedLine.indexOf(payload.marker)
                if (markerIndex >= 0) {
                    val cleanHeader = editedLine.removeRange(markerIndex, markerIndex + payload.marker.length)
                    reconstructed += cleanHeader
                    reconstructed.addAll(payload.hiddenLines)
                    nextPayloadIdx++
                    continue
                }
            }
            reconstructed += editedLine
        }

        // Safety net: if user backspaced into a fold marker so it wasn't matched literally,
        // never silently drop hidden blocks — fall back to preserving original lines safely.
        if (nextPayloadIdx < payloads.size) {
            // Re-scan remaining payloads by matching original header prefix or appending safely
            val remaining = payloads.subList(nextPayloadIdx, payloads.size)
            for (payload in remaining) {
                val cleanPrefix = payload.originalHeader.trimEnd()
                val matchIdx = reconstructed.indexOfFirst { it.startsWith(cleanPrefix) }
                if (matchIdx >= 0) {
                    val stripped = reconstructed[matchIdx].substringBefore(FOLD_MARKER_PREFIX)
                    reconstructed[matchIdx] = stripped
                    reconstructed.addAll(matchIdx + 1, payload.hiddenLines)
                } else {
                    reconstructed.addAll(payload.hiddenLines)
                }
            }
        }

        return reconstructed.joinToString("\n")
    }
}
