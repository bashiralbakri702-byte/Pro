package com.example.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.php.engine.PhpLexer
import com.example.php.engine.PhpParseException
import com.example.php.engine.PhpParser

enum class EditorExtensionId(
    val title: String,
    val publisher: String,
    val version: String,
    val description: String,
    val languageBadge: String,
    val itemCountLabel: String = "",
) {
    PHP_INTELEPHENSE(
        title = "PHP 8.3 Full Stdlib, PDO & SPL",
        publisher = "professional.php",
        version = "3.0.0",
        description = "مكتبة PHP 8.3 الكاملة: دوال المصفوفات والنصوص والتواريخ والملفات وPDO وSessions وRegex وJSON والأمان ومخطط الكلاسات",
        languageBadge = "PHP",
        itemCountLabel = "+115 دالة واختصار",
    ),
    HTML_EMMET_PACK(
        title = "HTML5 Complete Tags, ARIA & Emmet",
        publisher = "professional.web",
        version = "3.4.0",
        description = "جميع وسوم وخصائص HTML5 الدلالية والنماذج والوسائط وSEO وARIA وتوسيع اختصارات Emmet وفحص توازن الوسوم",
        languageBadge = "HTML",
        itemCountLabel = "+75 وسم وخاصية",
    ),
    CSS_INTELLISENSE(
        title = "CSS3 Full Properties, Grid, Flex & Glass",
        publisher = "professional.style",
        version = "2.6.0",
        description = "جميع خصائص CSS3 والـ Flexbox وGrid والمتحركات والمرشحات الزجاجية والمتغيرات المخصصة والاستعلامات المتجاوبة",
        languageBadge = "CSS",
        itemCountLabel = "+80 خاصية ودالة",
    ),
    JS_ES6_PACK(
        title = "JavaScript ESNext, DOM & Web APIs",
        publisher = "professional.js",
        version = "2.8.0",
        description = "دوال ES6+ الحديثة، Promises/Async، DOM، Fetch API، التخزين المحلي، الأحداث، ودوال المصفوفات والكائنات والـ Canvas",
        languageBadge = "JS",
        itemCountLabel = "+70 دالة وواجهة",
    ),
    JSON_SQL_PACK(
        title = "SQLite3 SQL & JSON Schema Suite",
        publisher = "professional.data",
        version = "2.3.0",
        description = "مدقق JSON صارم واستعلامات SQLite الكاملة: الجداول، العلاقات، الفهارس، الدوال التجميعية، التوقيت، وPRAGMA",
        languageBadge = "SQL/JSON",
        itemCountLabel = "+50 تعليمة ودالة",
    ),
    PHP_SECURITY_API_PACK(
        title = "PHP Auth, REST API & Security Kit",
        publisher = "professional.sec",
        version = "1.9.0",
        description = "حزمة جاهزة لبناء REST APIs والمصادقة وتشفير كلمات المرور وحماية CSRF/XSS ورفع الملفات والـ Routing",
        languageBadge = "API/SEC",
        itemCountLabel = "+25 اختصار أمان",
    ),
    BRACKET_COLORIZER(
        title = "Bracket Pair Colorizer & Scope",
        publisher = "professional.core",
        version = "1.6.0",
        description = "تلوين مستويات الأقواس المتداخلة وإبراز القوس المطابق عند المؤشر",
        languageBadge = "CORE",
        itemCountLabel = "تلوين ذكي",
    ),
}

enum class DiagnosticSeverity { ERROR, WARNING, INFO }

enum class LinterQuickFixKind {
    ADD_SEMICOLON,
    ADD_PHP_OPEN_TAG,
}

data class LinterQuickFix(
    val label: String,
    val kind: LinterQuickFixKind,
    val targetLine: Int,
)

data class EditorDiagnostic(
    val line: Int,
    val column: Int = 1,
    val message: String,
    val severity: DiagnosticSeverity,
    val source: String,
    val quickFix: LinterQuickFix? = null,
)

object LiveLinterQuickFixer {

    fun apply(value: TextFieldValue, fix: LinterQuickFix): TextFieldValue {
        return when (fix.kind) {
            LinterQuickFixKind.ADD_PHP_OPEN_TAG -> {
                val updated = "<?php\n" + value.text
                val nextCursor = (value.selection.start + 6).coerceIn(0, updated.length)
                TextFieldValue(updated, TextRange(nextCursor))
            }
            LinterQuickFixKind.ADD_SEMICOLON -> {
                val lines = value.text.split('\n').toMutableList()
                val idx = (fix.targetLine - 1).coerceIn(0, lines.lastIndex)
                val line = lines[idx]
                // Insert ';' before trailing single-line comment if present
                val commentIdx = findTrailingLineCommentStart(line)
                val updatedLine = if (commentIdx >= 0) {
                    val codePart = line.substring(0, commentIdx).trimEnd()
                    val trailingWs = line.substring(codePart.length, commentIdx)
                    if (codePart.endsWith(";")) line else "$codePart;$trailingWs${line.substring(commentIdx)}"
                } else {
                    val trimmedEnd = line.trimEnd()
                    if (trimmedEnd.endsWith(";")) line else "$trimmedEnd;"
                }
                lines[idx] = updatedLine
                val updatedText = lines.joinToString("\n")
                val lineStart = CodeEditorUtils.lineStartOffset(updatedText, idx + 1)
                val cursor = (lineStart + updatedLine.length).coerceIn(0, updatedText.length)
                TextFieldValue(updatedText, TextRange(cursor))
            }
        }
    }

    private fun findTrailingLineCommentStart(line: String): Int {
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inSingle) {
                if (c == '\\') { i += 2; continue }
                if (c == '\'') inSingle = false
                i++; continue
            }
            if (inDouble) {
                if (c == '\\') { i += 2; continue }
                if (c == '"') inDouble = false
                i++; continue
            }
            if (c == '\'') { inSingle = true; i++; continue }
            if (c == '"') { inDouble = true; i++; continue }
            if (c == '/' && line.getOrNull(i + 1) == '/') return i
            i++
        }
        return -1
    }
}

enum class SymbolKind(val badge: String) {
    CLASS("CLS"),
    FUNCTION("FN"),
    VARIABLE("VAR"),
    TAG("TAG"),
    SELECTOR("CSS"),
    TABLE("TBL"),
    KEY("KEY"),
}

data class DocumentSymbol(
    val name: String,
    val detail: String,
    val kind: SymbolKind,
    val lineNumber: Int,
)

object MultiLanguageLinter {

    private val HTML_VOID_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr", "!doctype",
    )

    fun analyze(
        code: String,
        language: CodeLanguage,
        enabledExtensions: Set<EditorExtensionId> = EditorExtensionId.entries.toSet(),
    ): List<EditorDiagnostic> {
        if (code.isBlank() || code.length > 45_000) return emptyList()
        return when (language) {
            CodeLanguage.PHP -> if (EditorExtensionId.PHP_INTELEPHENSE in enabledExtensions) lintPhp(code) else emptyList()
            CodeLanguage.HTML -> if (EditorExtensionId.HTML_EMMET_PACK in enabledExtensions) lintHtml(code) else emptyList()
            CodeLanguage.CSS -> if (EditorExtensionId.CSS_INTELLISENSE in enabledExtensions) lintCss(code) else emptyList()
            CodeLanguage.JAVASCRIPT -> if (EditorExtensionId.JS_ES6_PACK in enabledExtensions) lintJs(code) else emptyList()
            CodeLanguage.JSON -> if (EditorExtensionId.JSON_SQL_PACK in enabledExtensions) lintJson(code) else emptyList()
            CodeLanguage.SQL -> if (EditorExtensionId.JSON_SQL_PACK in enabledExtensions) lintSql(code) else emptyList()
            CodeLanguage.PLAIN -> emptyList()
        }
    }

    private fun lintPhp(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        val lines = code.lines()

        // 1. Real PHP Lexer & Parser syntax verification with exact line number
        val parseErr = runCatching {
            val tokens = PhpLexer(code, "editor.php").tokenize()
            PhpParser(tokens, "editor.php").parseProgram()
        }.exceptionOrNull()

        if (parseErr != null) {
            val rawMsg = parseErr.message ?: "خطأ في صياغة PHP"
            val lineNum = when (parseErr) {
                is PhpParseException -> parseErr.line.coerceAtLeast(1)
                else -> Regex("""line\s+(\d+)""", RegexOption.IGNORE_CASE)
                    .find(rawMsg)?.groupValues?.get(1)?.toIntOrNull() ?: 1
            }.coerceAtMost(lines.size.coerceAtLeast(1))

            val quickFix = inferPhpQuickFix(rawMsg, lineNum, lines)
            out += EditorDiagnostic(
                line = quickFix?.targetLine ?: lineNum,
                message = formatPhpParseError(rawMsg),
                severity = DiagnosticSeverity.ERROR,
                source = "PHP",
                quickFix = quickFix,
            )
        }

        // 2. Check missing <?php when raw PHP syntax appears outside tags
        if (!code.contains("<?") &&
            Regex("""^\s*(\$[a-zA-Z_]|function\s+|class\s+|echo\s+|return\s+)""", RegexOption.MULTILINE).containsMatchIn(code)
        ) {
            out += EditorDiagnostic(
                line = 1,
                message = "يبدو أن الملف يحتوي على كود PHP بدون وسم البداية <?php",
                severity = DiagnosticSeverity.WARNING,
                source = "PHP",
                quickFix = LinterQuickFix(
                    label = "+ <?php",
                    kind = LinterQuickFixKind.ADD_PHP_OPEN_TAG,
                    targetLine = 1,
                ),
            )
        }

        // 3. Extract PHP-only blocks (preserving line numbers) to run bracket & static checks safely
        val phpOnlyCode = extractPhpOnlyPreservingLines(code)
        if (out.none { it.severity == DiagnosticSeverity.ERROR } && phpOnlyCode.isNotBlank()) {
            out += checkBracketBalance(phpOnlyCode, "PHP", skipHtmlTags = true)
        }

        // 4. Warn on accidental assignment inside if/elseif/while condition: if ($x = 1)
        val assignInCondRegex = Regex("""\b(?:if|elseif|while)\s*\(\s*\$[a-zA-Z_][a-zA-Z0-9_]*\s*=(?!=)""")
        phpOnlyCode.lines().forEachIndexed { idx, lineText ->
            val trimmed = lineText.trim()
            if (!trimmed.startsWith("//") && !trimmed.startsWith("#") && !trimmed.startsWith("*") &&
                assignInCondRegex.containsMatchIn(trimmed)
            ) {
                out += EditorDiagnostic(
                    line = idx + 1,
                    message = "إسناد '=' داخل شرط if/while — هل تقصد المقارنة '==' أو '==='؟",
                    severity = DiagnosticSeverity.WARNING,
                    source = "PHP",
                )
            }
        }

        return out.distinctBy { it.line to it.message }.sortedBy { it.severity.ordinal }
    }

    private fun formatPhpParseError(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("expected ';'") -> "فاصلة منقوطة ';' مفقودة ($raw)"
            lower.contains("unterminated single-quoted string") -> "سلسلة نصية فردية '...' غير مغلقة"
            lower.contains("unterminated double-quoted string") -> "سلسلة نصية مزدوجة \"...\" غير مغلقة"
            lower.contains("unterminated block comment") -> "تعليق متعدد الأسطر /* */ غير مغلق"
            lower.contains("unterminated heredoc") -> "كتلة Heredoc غير مغلقة ($raw)"
            lower.contains("expected ')'") -> "قوس الإغلاق ')' مفقود ($raw)"
            lower.contains("expected '}'") -> "قوس الإغلاق '}' مفقود ($raw)"
            lower.contains("expected ']'") -> "قوس الإغلاق ']' مفقود ($raw)"
            lower.contains("unexpected token") -> "رمز نحوي غير متوقع ($raw)"
            lower.contains("unexpected character") -> "حرف غير صالح في PHP ($raw)"
            lower.contains("expected") -> "خطأ نحوي: $raw"
            else -> raw
        }
    }

    private fun inferPhpQuickFix(rawMsg: String, errorLine: Int, lines: List<String>): LinterQuickFix? {
        if (!rawMsg.contains("Expected ';'", ignoreCase = true)) return null
        // Often the parser detects missing ';' at the first token of the following statement line
        val targetLine = if (errorLine > 1) {
            var candidate = errorLine - 1
            while (candidate >= 1 && lines.getOrNull(candidate - 1)?.trim().isNullOrEmpty()) {
                candidate--
            }
            val prevTrimmed = lines.getOrNull(candidate - 1)?.trim().orEmpty()
            val looksIncomplete = prevTrimmed.isNotEmpty() &&
                !prevTrimmed.endsWith(";") &&
                !prevTrimmed.endsWith("{") &&
                !prevTrimmed.endsWith("}") &&
                !prevTrimmed.endsWith(":") &&
                !prevTrimmed.endsWith("?>") &&
                !prevTrimmed.startsWith("<?") &&
                !prevTrimmed.startsWith("//") &&
                !prevTrimmed.startsWith("#")
            if (looksIncomplete) candidate else errorLine
        } else {
            errorLine
        }
        return LinterQuickFix(
            label = "+ ;",
            kind = LinterQuickFixKind.ADD_SEMICOLON,
            targetLine = targetLine,
        )
    }

    /**
     * Masks out HTML segments outside `<?php ... ?>` / `<?= ... ?>` with spaces while preserving
     * newline characters so line numbers match the original file 1:1.
     */
    private fun extractPhpOnlyPreservingLines(code: String): String {
        if (!code.contains("<?")) return ""
        val sb = StringBuilder(code.length)
        var i = 0
        var inPhp = false
        while (i < code.length) {
            if (!inPhp) {
                val openIdx = code.indexOf("<?", i)
                if (openIdx < 0) {
                    for (k in i until code.length) sb.append(if (code[k] == '\n') '\n' else ' ')
                    break
                }
                for (k in i until openIdx) sb.append(if (code[k] == '\n') '\n' else ' ')
                val tagLen = when {
                    code.regionMatches(openIdx, "<?php", 0, 5, ignoreCase = true) -> 5
                    code.startsWith("<?=", openIdx) -> 3
                    else -> 2
                }
                repeat(tagLen) { sb.append(' ') }
                i = openIdx + tagLen
                inPhp = true
            } else {
                val c = code[i]
                val next = code.getOrNull(i + 1)
                if (c == '?' && next == '>') {
                    sb.append("  ")
                    i += 2
                    inPhp = false
                } else {
                    sb.append(c)
                    i++
                }
            }
        }
        return sb.toString()
    }

    private fun lintHtml(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        // Remove comments, script, and style bodies preserving line counts
        val cleaned = code
            .replace(Regex("""<!--[\s\S]*?-->""")) { m -> "\n".repeat(m.value.count { it == '\n' }) }
            .replace(Regex("""<script\b[^>]*>[\s\S]*?</script>""", RegexOption.IGNORE_CASE)) { m ->
                "\n".repeat(m.value.count { it == '\n' })
            }
            .replace(Regex("""<style\b[^>]*>[\s\S]*?</style>""", RegexOption.IGNORE_CASE)) { m ->
                "\n".repeat(m.value.count { it == '\n' })
            }

        val stack = ArrayDeque<Pair<String, Int>>()
        val tagRegex = Regex("""<(/?)([a-zA-Z!][a-zA-Z0-9-]*)([^>]*?)(/?)>""")
        for (m in tagRegex.findAll(cleaned)) {
            val isClosing = m.groupValues[1] == "/"
            val tagName = m.groupValues[2].lowercase()
            val selfClosing = m.groupValues[4] == "/"
            if (tagName in HTML_VOID_TAGS || selfClosing || tagName.startsWith("!")) continue
            val lineNum = cleaned.substring(0, m.range.first).count { it == '\n' } + 1

            if (!isClosing) {
                stack.addLast(tagName to lineNum)
            } else {
                if (stack.isEmpty()) {
                    out += EditorDiagnostic(
                        line = lineNum,
                        message = "وسم إغلاق </$tagName> بدون وسم فتح مطابق",
                        severity = DiagnosticSeverity.ERROR,
                        source = "HTML",
                    )
                } else if (stack.last().first == tagName) {
                    stack.removeLast()
                } else {
                    val expected = stack.last()
                    out += EditorDiagnostic(
                        line = lineNum,
                        message = "وسم الإغلاق </$tagName> لا يطابق <${expected.first}> المفتوح في السطر ${expected.second}",
                        severity = DiagnosticSeverity.ERROR,
                        source = "HTML",
                    )
                    // Recover stack if tag exists deeper
                    val idx = stack.indexOfLast { it.first == tagName }
                    if (idx >= 0) {
                        while (stack.size > idx) stack.removeLast()
                    }
                }
            }
        }
        while (stack.isNotEmpty()) {
            val (tag, line) = stack.removeLast()
            out += EditorDiagnostic(
                line = line,
                message = "الوسم <$tag> غير مغلق",
                severity = DiagnosticSeverity.WARNING,
                source = "HTML",
            )
        }
        return out.take(25)
    }

    private fun lintCss(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        val noComments = code.replace(Regex("""/\*[\s\S]*?\*/""")) { m -> "\n".repeat(m.value.count { it == '\n' }) }
        out += checkBracketBalance(noComments, "CSS")

        // Warn on property lines missing a trailing semicolon inside a block
        var depth = 0
        noComments.lines().forEachIndexed { idx, raw ->
            val line = raw.trim()
            val lineNum = idx + 1
            if (depth > 0 && line.contains(':') && !line.endsWith(";") && !line.endsWith("{") && !line.endsWith("}") && !line.startsWith("@")) {
                out += EditorDiagnostic(
                    line = lineNum,
                    message = "يُنصح بإنهاء خاصية CSS بفاصلة منقوطة ';'",
                    severity = DiagnosticSeverity.WARNING,
                    source = "CSS",
                )
            }
            depth += line.count { it == '{' } - line.count { it == '}' }
            if (depth < 0) depth = 0
        }
        return out.take(25)
    }

    private fun lintJs(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        out += checkBracketBalance(code, "JS")

        code.lines().forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
            if (Regex("""\bvar\s+[a-zA-Z_$]""").containsMatchIn(trimmed)) {
                out += EditorDiagnostic(
                    line = idx + 1,
                    message = "استخدم const أو let بدلاً من var وفق معيار ES6+",
                    severity = DiagnosticSeverity.INFO,
                    source = "JS",
                )
            }
        }
        return out.take(25)
    }

    private fun lintJson(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        out += checkBracketBalance(code, "JSON")

        // Detect trailing comma before } or ]
        Regex(""",\s*([}\]])""").findAll(code).forEach { m ->
            val lineNum = code.substring(0, m.range.first).count { it == '\n' } + 1
            out += EditorDiagnostic(
                line = lineNum,
                message = "فاصلة زائدة غير صالحة قبل '${m.groupValues[1]}' في ملف JSON",
                severity = DiagnosticSeverity.ERROR,
                source = "JSON",
            )
        }
        // Detect single-quoted strings in JSON
        Regex("""'(?:\\.|[^'\\])*'""").findAll(code).forEach { m ->
            val lineNum = code.substring(0, m.range.first).count { it == '\n' } + 1
            out += EditorDiagnostic(
                line = lineNum,
                message = "ملفات JSON تتطلب علامات تنصيص مزدوجة \"...\" بدلاً من الفردية",
                severity = DiagnosticSeverity.ERROR,
                source = "JSON",
            )
        }
        return out.take(20)
    }

    private fun lintSql(code: String): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        out += checkBracketBalance(code, "SQL")
        val trimmed = code.trim()
        if (trimmed.isNotEmpty() && !trimmed.endsWith(";") && !trimmed.startsWith("--")) {
            val lastLine = code.lines().size
            out += EditorDiagnostic(
                line = lastLine,
                message = "يفضل إنهاء استعلام SQL بفاصلة منقوطة ';'",
                severity = DiagnosticSeverity.INFO,
                source = "SQL",
            )
        }
        return out
    }

    private fun checkBracketBalance(
        code: String,
        source: String,
        skipHtmlTags: Boolean = false,
    ): List<EditorDiagnostic> {
        val out = mutableListOf<EditorDiagnostic>()
        val stack = ArrayDeque<Pair<Char, Int>>()
        var inSingle = false
        var inDouble = false
        var inLineComment = false
        var inBlockComment = false
        var line = 1

        var i = 0
        while (i < code.length) {
            val c = code[i]
            val next = code.getOrNull(i + 1)
            if (c == '\n') {
                line++
                inLineComment = false
                i++
                continue
            }
            if (inLineComment) {
                i++; continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false; i += 2
                } else i++
                continue
            }
            if (inSingle) {
                if (c == '\\') { i += 2; continue }
                if (c == '\'') inSingle = false
                i++; continue
            }
            if (inDouble) {
                if (c == '\\') { i += 2; continue }
                if (c == '"') inDouble = false
                i++; continue
            }

            if (c == '/' && next == '/') { inLineComment = true; i += 2; continue }
            if (c == '/' && next == '*') { inBlockComment = true; i += 2; continue }
            if (c == '-' && next == '-' && source == "SQL") { inLineComment = true; i += 2; continue }
            if (c == '\'' && !skipHtmlTags) { inSingle = true; i++; continue }
            if (c == '\'') { inSingle = true; i++; continue }
            if (c == '"') { inDouble = true; i++; continue }

            when (c) {
                '(', '{', '[' -> stack.addLast(c to line)
                ')', '}', ']' -> {
                    val expected = when (c) {
                        ')' -> '('
                        '}' -> '{'
                        else -> '['
                    }
                    if (stack.isEmpty() || stack.last().first != expected) {
                        out += EditorDiagnostic(
                            line = line,
                            message = "قوس إغلاق '$c' بدون قوس فتح مطابق",
                            severity = DiagnosticSeverity.ERROR,
                            source = source,
                        )
                    } else {
                        stack.removeLast()
                    }
                }
            }
            i++
        }

        if (inSingle || inDouble) {
            out += EditorDiagnostic(
                line = line,
                message = "سلسلة نصية غير مغلقة",
                severity = DiagnosticSeverity.ERROR,
                source = source,
            )
        }
        while (stack.isNotEmpty()) {
            val (ch, openLine) = stack.removeLast()
            out += EditorDiagnostic(
                line = openLine,
                message = "القوس '$ch' غير مغلق",
                severity = DiagnosticSeverity.ERROR,
                source = source,
            )
        }
        return out
    }
}

object DocumentOutlineExtractor {

    fun extract(code: String, language: CodeLanguage): List<DocumentSymbol> {
        if (code.isBlank() || code.length > 45_000) return emptyList()
        val symbols = mutableListOf<DocumentSymbol>()
        val lines = code.lines()

        when (language) {
            CodeLanguage.PHP -> {
                val clsRegex = Regex("""\b(?:class|interface|trait|enum)\s+([A-Za-z_][A-Za-z0-9_]*)""")
                val fnRegex = Regex("""\bfunction\s+([A-Za-z_][A-Za-z0-9_]*)\s*\(([^)]*)\)""")
                lines.forEachIndexed { idx, line ->
                    clsRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "Class / Type", SymbolKind.CLASS, idx + 1)
                    }
                    fnRegex.find(line)?.let {
                        symbols += DocumentSymbol(
                            name = "${it.groupValues[1]}(${it.groupValues[2].trim().take(24)})",
                            detail = "PHP Function",
                            kind = SymbolKind.FUNCTION,
                            lineNumber = idx + 1,
                        )
                    }
                }
            }
            CodeLanguage.HTML -> {
                val landmarkRegex = Regex("""<(header|nav|main|section|article|form|footer|table)\b([^>]*)>""", RegexOption.IGNORE_CASE)
                val idRegex = Regex("""id\s*=\s*["']([^"']+)["']""")
                val clsRegex = Regex("""class\s*=\s*["']([^"']+)["']""")
                lines.forEachIndexed { idx, line ->
                    landmarkRegex.find(line)?.let { m ->
                        val tag = m.groupValues[1].lowercase()
                        val attrs = m.groupValues[2]
                        val idVal = idRegex.find(attrs)?.groupValues?.get(1)
                        val clsVal = clsRegex.find(attrs)?.groupValues?.get(1)?.split(' ')?.firstOrNull()
                        val label = buildString {
                            append("<$tag>")
                            if (idVal != null) append("#$idVal")
                            else if (!clsVal.isNullOrBlank()) append(".$clsVal")
                        }
                        symbols += DocumentSymbol(label, "HTML Landmark", SymbolKind.TAG, idx + 1)
                    }
                }
            }
            CodeLanguage.CSS -> {
                val selRegex = Regex("""^\s*([.#@:][^{]+?)\s*\{""")
                lines.forEachIndexed { idx, line ->
                    selRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1].trim().take(40), "CSS Rule", SymbolKind.SELECTOR, idx + 1)
                    }
                }
            }
            CodeLanguage.JAVASCRIPT -> {
                val clsRegex = Regex("""\bclass\s+([A-Za-z_$][A-Za-z0-9_$]*)""")
                val fnRegex = Regex("""\b(?:async\s+)?function\s+([A-Za-z_$][A-Za-z0-9_$]*)\s*\(""")
                val arrowRegex = Regex("""\b(?:const|let)\s+([A-Za-z_$][A-Za-z0-9_$]*)\s*=\s*(?:async\s*)?\([^)]*\)\s*=>""")
                lines.forEachIndexed { idx, line ->
                    clsRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "ES6 Class", SymbolKind.CLASS, idx + 1)
                    }
                    fnRegex.find(line)?.let {
                        symbols += DocumentSymbol("${it.groupValues[1]}()", "Function", SymbolKind.FUNCTION, idx + 1)
                    }
                    arrowRegex.find(line)?.let {
                        symbols += DocumentSymbol("${it.groupValues[1]}()", "Arrow Function", SymbolKind.FUNCTION, idx + 1)
                    }
                }
            }
            CodeLanguage.JSON -> {
                val keyRegex = Regex("""^\s{0,4}"([^"]+)"\s*:""")
                lines.forEachIndexed { idx, line ->
                    keyRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "JSON Key", SymbolKind.KEY, idx + 1)
                    }
                }
            }
            CodeLanguage.SQL -> {
                val tblRegex = Regex("""CREATE\s+(?:TABLE|VIEW|INDEX)\s+(?:IF\s+NOT\s+EXISTS\s+)?["`]?([A-Za-z_][A-Za-z0-9_]*)""", RegexOption.IGNORE_CASE)
                lines.forEachIndexed { idx, line ->
                    tblRegex.find(line)?.let {
                        symbols += DocumentSymbol(it.groupValues[1], "SQLite Object", SymbolKind.TABLE, idx + 1)
                    }
                }
            }
            CodeLanguage.PLAIN -> Unit
        }
        return symbols
    }
}

object BracketPairAnalyzer {

    private val OPEN_TO_CLOSE = mapOf('(' to ')', '{' to '}', '[' to ']')
    private val CLOSE_TO_OPEN = mapOf(')' to '(', '}' to '{', ']' to '[')

    fun findMatchingBracket(text: String, cursorOffset: Int): Pair<Int, Int>? {
        if (text.isEmpty() || text.length > 45_000) return null
        val candidates = listOf(cursorOffset - 1, cursorOffset).filter { it in text.indices }
        for (pos in candidates) {
            val ch = text[pos]
            if (ch in OPEN_TO_CLOSE) {
                val target = OPEN_TO_CLOSE[ch] ?: continue
                var depth = 0
                for (i in pos until text.length) {
                    if (text[i] == ch) depth++
                    else if (text[i] == target) {
                        depth--
                        if (depth == 0) return pos to i
                    }
                }
            } else if (ch in CLOSE_TO_OPEN) {
                val target = CLOSE_TO_OPEN[ch] ?: continue
                var depth = 0
                for (i in pos downTo 0) {
                    if (text[i] == ch) depth++
                    else if (text[i] == target) {
                        depth--
                        if (depth == 0) return i to pos
                    }
                }
            }
        }
        return null
    }

    fun computeBracketDepths(text: String): List<Pair<Int, Int>> {
        if (text.length > 35_000) return emptyList()
        val out = mutableListOf<Pair<Int, Int>>()
        var depth = 0
        var inSingle = false
        var inDouble = false
        var inBacktick = false
        var inLineComment = false
        var inBlockComment = false
        var inHtmlComment = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val next = text.getOrNull(i + 1)
            if (inLineComment) {
                if (c == '\n') inLineComment = false
                i++; continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false; i += 2
                } else i++
                continue
            }
            if (inHtmlComment) {
                if (c == '-' && next == '-' && text.getOrNull(i + 2) == '>') {
                    inHtmlComment = false; i += 3
                } else i++
                continue
            }
            if (inSingle) {
                if (c == '\\') { i += 2; continue }
                if (c == '\'') inSingle = false
                i++; continue
            }
            if (inDouble) {
                if (c == '\\') { i += 2; continue }
                if (c == '"') inDouble = false
                i++; continue
            }
            if (inBacktick) {
                if (c == '\\') { i += 2; continue }
                if (c == '`') inBacktick = false
                i++; continue
            }
            if (c == '/' && next == '/') { inLineComment = true; i += 2; continue }
            if (c == '/' && next == '*') { inBlockComment = true; i += 2; continue }
            if (c == '<' && next == '!' && text.getOrNull(i + 2) == '-' && text.getOrNull(i + 3) == '-') {
                inHtmlComment = true; i += 4; continue
            }
            when (c) {
                '\'' -> inSingle = true
                '"' -> inDouble = true
                '`' -> inBacktick = true
                '(', '{', '[' -> {
                    out += i to (depth % 3)
                    depth++
                }
                ')', '}', ']' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    out += i to (depth % 3)
                }
            }
            i++
        }
        return out
    }
}

object LineEditOperations {

    fun moveCursorBy(value: TextFieldValue, delta: Int): TextFieldValue {
        val next = (value.selection.start + delta).coerceIn(0, value.text.length)
        return value.copy(selection = TextRange(next))
    }

    fun toggleLineComment(value: TextFieldValue, language: CodeLanguage): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = if (cursor <= 0) 0 else text.lastIndexOf('\n', cursor - 1).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd.coerceAtLeast(lineStart))
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val body = line.substring(indent.length)

        val newLine = when (language) {
            CodeLanguage.HTML -> {
                if (body.startsWith("<!-- ") && body.endsWith(" -->")) {
                    indent + body.removePrefix("<!-- ").removeSuffix(" -->")
                } else if (body.startsWith("<!--") && body.endsWith("-->")) {
                    indent + body.removePrefix("<!--").removeSuffix("-->")
                } else {
                    "$indent<!-- $body -->"
                }
            }
            CodeLanguage.CSS -> {
                if (body.startsWith("/* ") && body.endsWith(" */")) {
                    indent + body.removePrefix("/* ").removeSuffix(" */")
                } else {
                    "$indent/* $body */"
                }
            }
            CodeLanguage.SQL -> {
                if (body.startsWith("-- ")) indent + body.removePrefix("-- ")
                else if (body.startsWith("--")) indent + body.removePrefix("--")
                else "$indent-- $body"
            }
            else -> {
                if (body.startsWith("// ")) indent + body.removePrefix("// ")
                else if (body.startsWith("//")) indent + body.removePrefix("//")
                else "$indent// $body"
            }
        }

        val updated = text.substring(0, lineStart) + newLine + text.substring(lineEnd)
        val newCursor = (lineStart + newLine.length).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(newCursor))
    }

    fun duplicateCurrentLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = if (cursor <= 0) 0 else text.lastIndexOf('\n', cursor - 1).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd.coerceAtLeast(lineStart))
        val updated = text.substring(0, lineEnd) + "\n" + line + text.substring(lineEnd)
        val newCursor = (lineEnd + 1 + (cursor - lineStart)).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(newCursor))
    }

    fun moveCurrentLine(value: TextFieldValue, moveUp: Boolean): TextFieldValue {
        val lines = value.text.split('\n').toMutableList()
        if (lines.size <= 1) return value
        val cursor = value.selection.start.coerceIn(0, value.text.length)
        val pos = CodeEditorUtils.calculateCursorPosition(value.text, cursor)
        val idx = (pos.line - 1).coerceIn(0, lines.lastIndex)
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in lines.indices) return value

        val tmp = lines[idx]
        lines[idx] = lines[targetIdx]
        lines[targetIdx] = tmp

        val updated = lines.joinToString("\n")
        val targetStart = CodeEditorUtils.lineStartOffset(updated, targetIdx + 1)
        val newCursor = (targetStart + (pos.column - 1).coerceAtMost(lines[targetIdx].length)).coerceIn(0, updated.length)
        return TextFieldValue(updated, TextRange(newCursor))
    }

    fun deleteCurrentLine(value: TextFieldValue): TextFieldValue {
        val text = value.text
        if (text.isEmpty()) return value
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = if (cursor <= 0) 0 else text.lastIndexOf('\n', cursor - 1).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor)
        val updated = when {
            lineEnd >= lineStart -> text.removeRange(lineStart, lineEnd + 1)
            lineStart > 0 -> text.removeRange(lineStart - 1, text.length)
            else -> ""
        }
        return TextFieldValue(updated, TextRange(lineStart.coerceIn(0, updated.length)))
    }
}
