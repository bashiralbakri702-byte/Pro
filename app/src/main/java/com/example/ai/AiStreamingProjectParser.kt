package com.example.ai

/**
 * Result of parsing an in-flight or completed streamed AI project response.
 */
data class StreamParseResult(
    val replyText: String,
    val project: GeneratedPhpProject?,
    val activeWritingFile: String? = null,
)

/**
 * Incrementally parses streamed AI project builder output using lightweight block delimiters:
 *
 *   [Concise Arabic/User-language explanation streamed immediately]
 *
 *   <<<PROJECT>>>
 *   NAME: اسم المشروع
 *   SUMMARY: وصف مختصر
 *   ENTRY: index.php
 *   <<<FILE: index.php>>>
 *   <?php ... ?>
 *   <<<END_FILE>>>
 *   <<<END_PROJECT>>>
 *
 * Works in real time on partial chunks so the UI displays both the explanation and
 * syntax-highlighted file code as each line is generated. Also falls back gracefully
 * to fenced code blocks if a model emits standard markdown code blocks on completion.
 */
object AiStreamingProjectParser {

    private const val PROJECT_TAG = "<<<PROJECT>>>"
    private const val END_PROJECT_TAG = "<<<END_PROJECT>>>"
    private const val FILE_OPEN_PREFIX = "<<<FILE:"
    private const val END_FILE_TAG = "<<<END_FILE>>>"

    private val fileHeaderRegex = Regex("""<<<FILE:\s*([^>\r\n]+?)>>>""")
    private val fencedBlockRegex = Regex("""```([a-zA-Z0-9_+-]*)\s*\r?\n([\s\S]*?)```""")

    fun parse(
        rawStream: String,
        isComplete: Boolean,
        allowMarkdownFallback: Boolean = true,
    ): StreamParseResult {
        if (rawStream.isBlank()) {
            return StreamParseResult(replyText = "", project = null, activeWritingFile = null)
        }

        val normalized = rawStream.replace("\r\n", "\n")
        val projectIdx = normalized.indexOf(PROJECT_TAG)
        val firstFileIdx = normalized.indexOf(FILE_OPEN_PREFIX)

        val splitIdx = when {
            projectIdx >= 0 -> projectIdx
            firstFileIdx >= 0 -> firstFileIdx
            else -> -1
        }

        if (splitIdx < 0) {
            val cleanReply = stripTrailingPartialMarker(normalized).trim()
            if (isComplete && allowMarkdownFallback) {
                val fallback = tryParseFencedMarkdownFallback(normalized)
                if (fallback != null) return fallback
            }
            return StreamParseResult(replyText = cleanReply, project = null, activeWritingFile = null)
        }

        val replyPart = normalized.substring(0, splitIdx).trim()
        val projectSection = normalized.substring(splitIdx)
        val cleanedSection = projectSection
            .removePrefix(PROJECT_TAG)
            .let { sec ->
                val endIdx = sec.indexOf(END_PROJECT_TAG)
                if (endIdx >= 0) sec.substring(0, endIdx) else sec
            }

        val fileMatches = fileHeaderRegex.findAll(cleanedSection).toList()
        val headerMetaBlock = if (fileMatches.isNotEmpty()) {
            cleanedSection.substring(0, fileMatches.first().range.first)
        } else {
            cleanedSection
        }

        var projectName = ""
        var projectSummary = ""
        var requestedEntry = ""

        headerMetaBlock.lineSequence().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("NAME:", ignoreCase = true) -> {
                    projectName = trimmed.substringAfter(":").trim()
                }
                trimmed.startsWith("SUMMARY:", ignoreCase = true) -> {
                    projectSummary = trimmed.substringAfter(":").trim()
                }
                trimmed.startsWith("ENTRY:", ignoreCase = true) -> {
                    requestedEntry = sanitizeFilePath(trimmed.substringAfter(":"))
                }
            }
        }

        val files = mutableListOf<GeneratedProjectFile>()
        var activeWritingFile: String? = null

        for (i in fileMatches.indices) {
            val match = fileMatches[i]
            val rawPath = sanitizeFilePath(match.groupValues[1])
            if (rawPath.isBlank()) continue

            val contentStart = match.range.last + 1
            val nextFileStart = if (i + 1 < fileMatches.size) fileMatches[i + 1].range.first else cleanedSection.length
            val rawBody = cleanedSection.substring(contentStart, nextFileStart)

            val endFileIdx = rawBody.indexOf(END_FILE_TAG)
            val isClosed = endFileIdx >= 0
            val fileContent = if (isClosed) {
                rawBody.substring(0, endFileIdx).trimStart('\n').trimEnd()
            } else {
                if (!isComplete) {
                    activeWritingFile = rawPath
                }
                stripTrailingPartialMarker(rawBody).trimStart('\n')
            }

            if (fileContent.isNotEmpty() || !isComplete) {
                files += GeneratedProjectFile(path = rawPath, content = fileContent)
            }
        }

        val finalProject = if (files.isNotEmpty()) {
            val resolvedName = projectName.ifBlank { "مشروع PHP تلقائي" }
            val resolvedEntry = requestedEntry.takeIf { e ->
                e.isNotBlank() && files.any { it.path.equals(e, ignoreCase = true) }
            } ?: files.firstOrNull { it.path.endsWith(".php", ignoreCase = true) }?.path
                ?: files.first().path

            GeneratedPhpProject(
                name = resolvedName,
                summary = projectSummary,
                entryFile = resolvedEntry,
                files = files,
            )
        } else {
            null
        }

        val effectiveReply = replyPart.ifBlank {
            if (finalProject != null) {
                if (isComplete) "تم إنشاء مشروع ${finalProject.name} بنجاح." else "جارٍ كتابة ملفات ${finalProject.name}..."
            } else {
                ""
            }
        }

        return StreamParseResult(
            replyText = effectiveReply,
            project = finalProject,
            activeWritingFile = if (isComplete) null else activeWritingFile,
        )
    }

    private fun tryParseFencedMarkdownFallback(text: String): StreamParseResult? {
        val blocks = fencedBlockRegex.findAll(text).toList()
        if (blocks.isEmpty()) return null

        val files = mutableListOf<GeneratedProjectFile>()
        val usedNames = mutableSetOf<String>()

        blocks.forEachIndexed { index, match ->
            val lang = match.groupValues[1].trim().lowercase()
            val body = match.groupValues[2].trimEnd()
            if (body.isBlank()) return@forEachIndexed

            val baseName = when (lang) {
                "php" -> if ("index.php" !in usedNames) "index.php" else "page_${index + 1}.php"
                "css" -> if ("style.css" !in usedNames) "style.css" else "style_${index + 1}.css"
                "js", "javascript" -> if ("app.js" !in usedNames) "app.js" else "script_${index + 1}.js"
                "html", "htm" -> if ("index.html" !in usedNames && "index.php" !in usedNames) "index.html" else "view_${index + 1}.html"
                "sql" -> "schema.sql"
                else -> if (body.contains("<?php")) "index.php" else "file_${index + 1}.txt"
            }
            usedNames += baseName
            files += GeneratedProjectFile(path = baseName, content = body)
        }

        val hasPhpOrHtml = files.any { it.path.endsWith(".php") || it.path.endsWith(".html") }
        if (!hasPhpOrHtml) return null

        val firstBlockStart = blocks.first().range.first
        val replyText = text.substring(0, firstBlockStart).trim()
            .ifBlank { "تم تجهيز ملفات المشروع بنجاح." }
        val entryFile = files.firstOrNull { it.path.endsWith(".php") }?.path ?: files.first().path

        return StreamParseResult(
            replyText = replyText,
            project = GeneratedPhpProject(
                name = "مشروع PHP تلقائي",
                summary = "مشروع PHP جاهز للتشغيل في البيئة المحلية",
                entryFile = entryFile,
                files = files,
            ),
            activeWritingFile = null,
        )
    }

    private fun sanitizeFilePath(raw: String): String {
        val segments = raw.trim()
            .replace("\u0000", "")
            .replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
        return segments.joinToString("/")
    }

    private fun stripTrailingPartialMarker(text: String): String {
        var idx = text.lastIndexOf('<')
        if (idx < 0 || text.length - idx > 20) return text
        while (idx > 0 && text[idx - 1] == '<') {
            idx--
        }
        val tail = text.substring(idx)
        val markerCandidates = listOf(PROJECT_TAG, END_PROJECT_TAG, FILE_OPEN_PREFIX, END_FILE_TAG)
        val isPartialMarker = markerCandidates.any { it.startsWith(tail) } || tail.startsWith("<<<")
        return if (isPartialMarker) text.substring(0, idx) else text
    }
}
