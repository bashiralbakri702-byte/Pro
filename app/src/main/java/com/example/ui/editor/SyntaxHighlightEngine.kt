package com.example.ui.editor

/**
 * Semantic token categories produced by [SyntaxHighlightEngine].
 * Designed for accurate, context-aware highlighting of PHP 8.x (including mixed HTML/CSS/JS),
 * HTML5, CSS3, JavaScript, JSON, and SQL without overlapping-pass corruption.
 */
enum class SyntaxTokenType {
    PHP_OPEN_TAG,
    PHP_CLOSE_TAG,
    PHP_CONTROL_KEYWORD,
    PHP_KEYWORD,
    PHP_TYPE,
    PHP_VARIABLE,
    PHP_THIS,
    PHP_SUPERGLOBAL,
    PHP_FUNCTION,
    PHP_PROPERTY,
    PHP_CLASS,
    PHP_CONSTANT,
    PHP_ATTRIBUTE,
    STRING,
    STRING_ESCAPE,
    NUMBER,
    COMMENT,
    DOCBLOCK_TAG,
    OPERATOR,
    HTML_DOCTYPE,
    HTML_TAG,
    HTML_ATTRIBUTE,
    CSS_AT_RULE,
    CSS_SELECTOR,
    CSS_PROPERTY,
    CSS_VARIABLE,
    CSS_COLOR,
    JS_KEYWORD,
    JSON_KEY,
    SQL_KEYWORD,
}

data class SyntaxToken(
    val type: SyntaxTokenType,
    val range: IntRange,
)

/**
 * Context-aware, single-pass Regex tokenization engine for the code editor.
 *
 * Key properties:
 * - Splits mixed PHP/HTML files into true PHP islands (`<?php`, `<?=`, `<?` ... `?>`) and HTML
 *   segments, respecting PHP strings, comments, and heredocs/nowdocs so `?>` inside a string
 *   never terminates a PHP block prematurely.
 * - Uses single-pass ordered alternation Regexes with numbered capturing groups (compatible with
 *   Android API 24+) so comments never corrupt URLs inside strings (e.g. `"https://example.com"`),
 *   and apostrophes inside comments never start runaway strings.
 * - Sub-tokenizes double-quoted strings and heredocs for escapes (`\n`, `\"`) and interpolated
 *   variables (`$var`, `{$obj->prop}`, `${name}`), while keeping single-quoted strings and
 *   nowdocs literal per PHP semantics.
 */
object SyntaxHighlightEngine {

    private val PHP_CONTROL_KEYWORDS = setOf(
        "if", "else", "elseif", "endif",
        "while", "endwhile", "do",
        "for", "endfor", "foreach", "endforeach", "as",
        "switch", "case", "default", "endswitch", "match",
        "break", "continue", "return", "yield", "from", "goto",
        "try", "catch", "finally", "throw",
        "echo", "print", "require", "require_once", "include", "include_once",
        "declare", "die", "exit",
    )

    private val PHP_DECLARATION_KEYWORDS = setOf(
        "function", "fn", "class", "interface", "trait", "enum",
        "namespace", "use", "extends", "implements",
        "public", "private", "protected", "static", "abstract", "final", "readonly",
        "const", "var", "new", "clone", "instanceof", "insteadof",
        "global", "isset", "unset", "empty", "list", "eval",
        "true", "false", "null", "and", "or", "xor",
    )

    private val PHP_TYPES = setOf(
        "string", "int", "integer", "float", "double", "bool", "boolean",
        "array", "object", "callable", "iterable", "void", "mixed", "never",
        "self", "parent",
    )

    private val PHP_BUILTIN_CLASSES = setOf(
        "PDO", "PDOStatement", "PDOException", "SQLite3", "SQLite3Result",
        "Exception", "Error", "Throwable", "RuntimeException", "InvalidArgumentException",
        "LogicException", "DateTime", "DateTimeImmutable", "DateInterval", "DateTimeZone",
        "stdClass", "Closure", "Generator", "ArrayObject", "SplFileInfo",
        "BackedEnum", "UnitEnum", "Stringable", "JsonSerializable",
    )

    private val PHP_SUPERGLOBALS = setOf(
        "\$_GET", "\$_POST", "\$_SERVER", "\$_SESSION", "\$_COOKIE",
        "\$_FILES", "\$_REQUEST", "\$_ENV", "\$GLOBALS",
    )

    private val PHP_MAGIC_CONSTANTS = setOf(
        "__DIR__", "__FILE__", "__LINE__", "__FUNCTION__",
        "__CLASS__", "__TRAIT__", "__METHOD__", "__NAMESPACE__",
    )

    private val JS_KEYWORDS = setOf(
        "const", "let", "var", "function", "return", "if", "else", "for", "while", "do",
        "switch", "case", "default", "break", "continue", "async", "await", "try", "catch",
        "finally", "throw", "new", "class", "extends", "import", "export", "from", "as",
        "true", "false", "null", "undefined", "typeof", "instanceof", "in", "of", "this",
        "super", "static", "get", "set", "delete", "void", "yield",
    )

    private val JS_GLOBALS = setOf(
        "fetch", "document", "window", "console", "Promise", "Array", "Object",
        "JSON", "localStorage", "sessionStorage", "Math", "Date", "Map", "Set", "RegExp",
    )

    private val SQL_KEYWORDS = setOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE",
        "CREATE", "ALTER", "DROP", "TABLE", "INDEX", "VIEW", "TRIGGER", "IF", "NOT", "EXISTS",
        "PRIMARY", "FOREIGN", "REFERENCES", "KEY", "AUTOINCREMENT", "INTEGER", "INT", "TEXT",
        "VARCHAR", "REAL", "NUMERIC", "BLOB", "BOOLEAN", "DATETIME", "TIMESTAMP", "NULL",
        "DEFAULT", "UNIQUE", "CHECK", "CONSTRAINT", "ORDER", "GROUP", "HAVING", "BY",
        "ASC", "DESC", "LIMIT", "OFFSET", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "CROSS",
        "ON", "AND", "OR", "IN", "BETWEEN", "LIKE", "GLOB", "IS", "AS", "DISTINCT", "UNION",
        "ALL", "CASE", "WHEN", "THEN", "ELSE", "END", "COUNT", "SUM", "AVG", "MIN", "MAX",
        "COALESCE", "CURRENT_TIMESTAMP", "PRAGMA", "BEGIN", "COMMIT", "ROLLBACK", "TRANSACTION",
    )

    // Group indices for phpMasterRegex (1-based, API 24+ compatible)
    private const val PHP_GRP_DOCBLOCK = 1
    private const val PHP_GRP_BLOCK_COMMENT = 2
    private const val PHP_GRP_ATTRIBUTE = 3
    private const val PHP_GRP_LINE_COMMENT = 4
    private const val PHP_GRP_HEREDOC = 5 // uses inner groups 6 (quote) & 7 (label)
    private const val PHP_GRP_DSTRING = 8
    private const val PHP_GRP_SSTRING = 9
    private const val PHP_GRP_BSTRING = 10
    private const val PHP_GRP_VARIABLE = 11
    private const val PHP_GRP_NUMBER = 12
    private const val PHP_GRP_OPERATOR = 13
    private const val PHP_GRP_IDENT = 14

    // Master single-pass PHP body regex. Order of alternatives defines precedence.
    private val phpMasterRegex = Regex(
        buildString {
            // 1. DocBlock comment /** ... */
            append("""(/\*\*[\s\S]*?(?:\*/|$))|""")
            // 2. Block comment /* ... */
            append("""(/\*[\s\S]*?(?:\*/|$))|""")
            // 3. PHP 8 Attribute #[...] (must precede # line comments!)
            append("""(#\[[^\]]*(?:\]|$))|""")
            // 4. Line comment // ... or # ...
            append("""((?://|#)[^\n]*)|""")
            // 5. Heredoc / Nowdoc <<<EOT ... EOT (group 6 = quote, group 7 = label)
            append("""(<<<[ \t]*(['"]?)([a-zA-Z_][a-zA-Z0-9_]*)\6[ \t]*\r?\n[\s\S]*?\r?\n[ \t]*\7\b)|""")
            // 8. Double-quoted string
            append("""("(?:\\.|[^"\\])*(?:"|$))|""")
            // 9. Single-quoted string
            append("""('(?:\\.|[^'\\])*(?:'|$))|""")
            // 10. Backtick shell execution string
            append("""(`(?:\\.|[^`\\])*(?:`|$))|""")
            // 11. Variable ($foo, $_GET, $this)
            append("""(\$[a-zA-Z_\x80-\xff][a-zA-Z0-9_\x80-\xff]*)|""")
            // 12. Numbers (hex, binary, octal, float/int with optional underscore separators)
            append("""(\b(?:0[xX][0-9a-fA-F_]+|0[bB][01_]+|0[oO][0-7_]+|\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?)\b)|""")
            // 13. Multi-char & single-char operators
            append("""(\?->|->|=>|::|\?\?=|\?\?|===|!==|<=>|\.\.\.|&&|\|\||==|!=|<=|>=|\*\*|<<|>>|\+\+|--|[+\-*/%.&|^]=|[+\-*/%.=<>!&|^~?:])|""")
            // 14. Identifiers (keywords, types, classes, functions, constants, properties)
            append("""([a-zA-Z_\x80-\xff][a-zA-Z0-9_\x80-\xff]*)""")
        },
    )

    // Sub-tokenizers for strings and DocBlocks (numbered groups)
    // 1: escape, 2: complex {$var->prop} / ${var}, 3: simple $var
    private val doubleStringSubRegex = Regex(
        """(\\(?:[nrtvef\\"$]|x[0-9a-fA-F]{1,2}|u\{[0-9a-fA-F]+\}|[0-7]{1,3}))|""" +
            """(\{\$[a-zA-Z_\x80-\xff][a-zA-Z0-9_\x80-\xff]*(?:->[a-zA-Z_][a-zA-Z0-9_]*|\[[^\]]+\])*\}|\$\{[a-zA-Z_\x80-\xff][a-zA-Z0-9_\x80-\xff]*\})|""" +
            """(\$[a-zA-Z_\x80-\xff][a-zA-Z0-9_\x80-\xff]*)""",
    )
    private val singleStringEscapeRegex = Regex("""\\[\\']""")
    // 1: @tag, 2: $var
    private val docblockSubRegex = Regex("""(@[a-zA-Z_-]+)|(\$[a-zA-Z_][a-zA-Z0-9_]*)""")

    // HTML master single-pass regex: 1=comment, 2=doctype, 3=style, 4=script, 5=tag
    private val htmlMasterRegex = Regex(
        """(<!--[\s\S]*?(?:-->|$))|""" +
            """(<!DOCTYPE\b[^>]*>)|""" +
            """(<style\b[^>]*>[\s\S]*?</style>)|""" +
            """(<script\b[^>]*>[\s\S]*?</script>)|""" +
            """(</?[a-zA-Z][a-zA-Z0-9:-]*[\s\S]*?/?>)""",
        RegexOption.IGNORE_CASE,
    )

    // Inside an HTML tag: 1=string, 2=attr
    private val htmlTagInternalRegex = Regex(
        """("[^"]*"|'[^']*')|([a-zA-Z_:@][a-zA-Z0-9_.:-]*)(?=\s*=)""",
    )

    // CSS master single-pass regex:
    // 1=comment, 2=string, 3=atrule, 4=cssvar, 5=color, 6=selector, 7=prop, 8=number
    private val cssMasterRegex = Regex(
        """(/\*[\s\S]*?(?:\*/|$)|//[^\n]*)|""" +
            """("(?:\\.|[^"\\])*(?:"|$)|'(?:\\.|[^'\\])*(?:'|$))|""" +
            """(@[a-zA-Z-]+)|""" +
            """(--[a-zA-Z0-9_-]+)|""" +
            """(#[0-9a-fA-F]{3,8}\b)|""" +
            """([.#][a-zA-Z_-][a-zA-Z0-9_-]*)|""" +
            """([a-zA-Z-]+)(?=\s*:)|""" +
            """(\b\d+(?:\.\d+)?(?:px|rem|em|vh|vw|vmin|vmax|ch|fr|deg|ms|s|%)?\b)""",
    )

    // JS master single-pass regex: 1=comment, 2=string, 3=number, 4=operator, 5=ident
    private val jsMasterRegex = Regex(
        """(/\*[\s\S]*?(?:\*/|$)|//[^\n]*)|""" +
            """("(?:\\.|[^"\\])*(?:"|$)|'(?:\\.|[^'\\])*(?:'|$)|`(?:\\.|[^`\\])*(?:`|$))|""" +
            """(\b(?:0[xX][0-9a-fA-F]+|\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)\b)|""" +
            """(=>|\?\.|\?\?|===|!==|\.\.\.|&&|\|\||==|!=|<=|>=|\+\+|--|[+\-*/%=<>!&|^~?:])|""" +
            """([a-zA-Z_$][a-zA-Z0-9_$]*)""",
    )

    // JSON master single-pass regex: 1=key, 2=string, 3=number, 4=keyword
    private val jsonMasterRegex = Regex(
        """("(?:\\.|[^"\\])*"(?=\s*:))|""" +
            """("(?:\\.|[^"\\])*(?:"|$))|""" +
            """(-?\b\d+(?:\.\d+)?(?:[eE][+-]?\d+)?\b)|""" +
            """(\b(?:true|false|null)\b)""",
    )

    // SQL master single-pass regex: 1=comment, 2=string, 3=number, 4=ident
    private val sqlMasterRegex = Regex(
        """(--[^\n]*|/\*[\s\S]*?(?:\*/|$))|""" +
            """('(?:''|\\.|[^'\\])*(?:'|$)|"(?:\\.|[^"\\])*(?:"|$)|`[^`]*`)|""" +
            """(\b\d+(?:\.\d+)?\b)|""" +
            """(\b[a-zA-Z_][a-zA-Z0-9_]*\b)""",
    )

    private sealed class PhpDocumentSegment {
        data class Html(val start: Int, val endExclusive: Int) : PhpDocumentSegment()
        data class Php(
            val openTagStart: Int,
            val openTagEndExclusive: Int,
            val bodyStart: Int,
            val bodyEndExclusive: Int,
            val closeTagStart: Int?,
            val closeTagEndExclusive: Int?,
        ) : PhpDocumentSegment()
    }

    fun tokenize(code: String, language: CodeLanguage): List<SyntaxToken> {
        if (code.isEmpty()) return emptyList()
        val tokens = ArrayList<SyntaxToken>(code.length / 6 + 16)
        when (language) {
            CodeLanguage.PHP -> tokenizeMixedPhp(code, tokens)
            CodeLanguage.HTML -> tokenizeHtml(code, 0, code.length, tokens)
            CodeLanguage.CSS -> tokenizeCss(code, 0, code.length, tokens)
            CodeLanguage.JAVASCRIPT -> tokenizeJs(code, 0, code.length, tokens)
            CodeLanguage.JSON -> tokenizeJson(code, 0, code.length, tokens)
            CodeLanguage.SQL -> tokenizeSql(code, 0, code.length, tokens)
            CodeLanguage.PLAIN -> Unit
        }
        return tokens
    }

    /**
     * Splits a PHP source file into alternating HTML and PHP islands using a state-aware scanner
     * so `?>` inside PHP strings, comments, or heredoc/nowdoc blocks does not prematurely close
     * the PHP island.
     */
    private fun splitPhpDocument(code: String): List<PhpDocumentSegment> {
        val segments = mutableListOf<PhpDocumentSegment>()
        val len = code.length
        var pos = 0

        while (pos < len) {
            val openIdx = findNextPhpOpenTag(code, pos)
            if (openIdx < 0) {
                if (pos < len) {
                    segments += PhpDocumentSegment.Html(pos, len)
                }
                break
            }
            if (openIdx > pos) {
                segments += PhpDocumentSegment.Html(pos, openIdx)
            }

            val openTagEnd = when {
                code.regionMatches(openIdx, "<?php", 0, 5, ignoreCase = true) &&
                    (openIdx + 5 == len || !isPhpIdentChar(code[openIdx + 5])) -> openIdx + 5
                code.startsWith("<?=", openIdx) -> openIdx + 3
                else -> openIdx + 2 // short open tag <?
            }

            val closeIdx = findPhpCloseTag(code, openTagEnd)
            if (closeIdx < 0) {
                segments += PhpDocumentSegment.Php(
                    openTagStart = openIdx,
                    openTagEndExclusive = openTagEnd,
                    bodyStart = openTagEnd,
                    bodyEndExclusive = len,
                    closeTagStart = null,
                    closeTagEndExclusive = null,
                )
                break
            } else {
                segments += PhpDocumentSegment.Php(
                    openTagStart = openIdx,
                    openTagEndExclusive = openTagEnd,
                    bodyStart = openTagEnd,
                    bodyEndExclusive = closeIdx,
                    closeTagStart = closeIdx,
                    closeTagEndExclusive = closeIdx + 2,
                )
                pos = closeIdx + 2
            }
        }
        return segments
    }

    private fun findNextPhpOpenTag(code: String, fromIndex: Int): Int {
        val len = code.length
        var i = fromIndex
        while (i < len - 1) {
            val idx = code.indexOf("<?", i)
            if (idx < 0) return -1
            // Skip XML processing instruction <?xml ... ?>
            if (code.regionMatches(idx, "<?xml", 0, 5, ignoreCase = true) &&
                (idx + 5 == len || !isPhpIdentChar(code[idx + 5]))
            ) {
                i = idx + 5
                continue
            }
            return idx
        }
        return -1
    }

    /**
     * Scans forward from [start] inside PHP code to locate the matching `?>`,
     * skipping over single/double/backtick strings, block comments, line comments,
     * and heredoc/nowdoc bodies. Note: in PHP, `?>` DOES close a single-line `//` or `#`
     * comment (e.g., `<?php // comment ?>`), matching actual PHP parser behavior.
     */
    private fun findPhpCloseTag(code: String, start: Int): Int {
        val len = code.length
        var i = start
        while (i < len) {
            val c = code[i]
            val next = if (i + 1 < len) code[i + 1] else '\u0000'

            when {
                c == '?' && next == '>' -> return i

                c == '\'' || c == '"' || c == '`' -> {
                    val quote = c
                    i++
                    while (i < len) {
                        val sc = code[i]
                        if (sc == '\\') {
                            i += 2
                            continue
                        }
                        if (sc == quote) {
                            i++
                            break
                        }
                        i++
                    }
                }

                c == '/' && next == '*' -> {
                    i += 2
                    while (i < len - 1 && !(code[i] == '*' && code[i + 1] == '/')) {
                        i++
                    }
                    i = if (i < len - 1) i + 2 else len
                }

                (c == '/' && next == '/') || (c == '#' && next != '[') -> {
                    i += if (c == '/') 2 else 1
                    while (i < len && code[i] != '\n') {
                        if (code[i] == '?' && i + 1 < len && code[i + 1] == '>') {
                            return i
                        }
                        i++
                    }
                }

                c == '<' && next == '<' && i + 2 < len && code[i + 2] == '<' -> {
                    val afterHeredoc = skipHeredoc(code, i)
                    if (afterHeredoc > i) {
                        i = afterHeredoc
                    } else {
                        i++
                    }
                }

                else -> i++
            }
        }
        return -1
    }

    private fun skipHeredoc(code: String, start: Int): Int {
        val nl = code.indexOf('\n', start)
        if (nl < 0) return -1
        val header = code.substring(start + 3, nl).trim()
        val label = header.removeSurrounding("'").removeSurrounding("\"")
        if (label.isEmpty() || !label.all { it.isLetterOrDigit() || it == '_' } || label[0].isDigit()) {
            return -1
        }
        var lineStart = nl + 1
        while (lineStart < code.length) {
            val lineEnd = code.indexOf('\n', lineStart).let { if (it < 0) code.length else it }
            val lineText = code.substring(lineStart, lineEnd)
            val trimmed = lineText.trimStart(' ', '\t')
            if (trimmed.startsWith(label) &&
                (trimmed.length == label.length || !isPhpIdentChar(trimmed[label.length]))
            ) {
                return lineStart + lineText.indexOf(label) + label.length
            }
            lineStart = lineEnd + 1
        }
        return code.length
    }

    private fun tokenizeMixedPhp(code: String, out: MutableList<SyntaxToken>) {
        val segments = splitPhpDocument(code)
        for (segment in segments) {
            when (segment) {
                is PhpDocumentSegment.Html -> {
                    tokenizeHtml(code, segment.start, segment.endExclusive, out)
                }
                is PhpDocumentSegment.Php -> {
                    out += SyntaxToken(
                        SyntaxTokenType.PHP_OPEN_TAG,
                        segment.openTagStart until segment.openTagEndExclusive,
                    )
                    if (segment.bodyEndExclusive > segment.bodyStart) {
                        tokenizePhpBody(code, segment.bodyStart, segment.bodyEndExclusive, out)
                    }
                    if (segment.closeTagStart != null && segment.closeTagEndExclusive != null) {
                        out += SyntaxToken(
                            SyntaxTokenType.PHP_CLOSE_TAG,
                            segment.closeTagStart until segment.closeTagEndExclusive,
                        )
                    }
                }
            }
        }
    }

    private fun tokenizePhpBody(
        fullCode: String,
        startOffset: Int,
        endExclusive: Int,
        out: MutableList<SyntaxToken>,
    ) {
        val slice = fullCode.substring(startOffset, endExclusive)
        var prevSignificantWord: String? = null
        var prevOperator: String? = null

        for (match in phpMasterRegex.findAll(slice)) {
            val range = (startOffset + match.range.first)..(startOffset + match.range.last)
            val raw = match.value

            when {
                match.groups[PHP_GRP_DOCBLOCK] != null -> {
                    out += SyntaxToken(SyntaxTokenType.COMMENT, range)
                    docblockSubRegex.findAll(raw).forEach { sub ->
                        val subRange = (range.first + sub.range.first)..(range.first + sub.range.last)
                        if (sub.groups[1] != null) {
                            out += SyntaxToken(SyntaxTokenType.DOCBLOCK_TAG, subRange)
                        } else if (sub.groups[2] != null) {
                            out += SyntaxToken(SyntaxTokenType.PHP_VARIABLE, subRange)
                        }
                    }
                }

                match.groups[PHP_GRP_BLOCK_COMMENT] != null || match.groups[PHP_GRP_LINE_COMMENT] != null -> {
                    out += SyntaxToken(SyntaxTokenType.COMMENT, range)
                }

                match.groups[PHP_GRP_ATTRIBUTE] != null -> {
                    out += SyntaxToken(SyntaxTokenType.PHP_ATTRIBUTE, range)
                }

                match.groups[PHP_GRP_HEREDOC] != null -> {
                    out += SyntaxToken(SyntaxTokenType.STRING, range)
                    val firstLine = raw.substringBefore('\n')
                    val isNowdoc = firstLine.contains('\'')
                    if (!isNowdoc) {
                        emitInterpolatedStringSubTokens(raw, range.first, out)
                    }
                    prevSignificantWord = null
                    prevOperator = null
                }

                match.groups[PHP_GRP_DSTRING] != null || match.groups[PHP_GRP_BSTRING] != null -> {
                    out += SyntaxToken(SyntaxTokenType.STRING, range)
                    emitInterpolatedStringSubTokens(raw, range.first, out)
                    prevSignificantWord = null
                    prevOperator = null
                }

                match.groups[PHP_GRP_SSTRING] != null -> {
                    out += SyntaxToken(SyntaxTokenType.STRING, range)
                    singleStringEscapeRegex.findAll(raw).forEach { esc ->
                        val escRange = (range.first + esc.range.first)..(range.first + esc.range.last)
                        out += SyntaxToken(SyntaxTokenType.STRING_ESCAPE, escRange)
                    }
                    prevSignificantWord = null
                    prevOperator = null
                }

                match.groups[PHP_GRP_VARIABLE] != null -> {
                    val varType = when {
                        raw == "\$this" -> SyntaxTokenType.PHP_THIS
                        raw in PHP_SUPERGLOBALS -> SyntaxTokenType.PHP_SUPERGLOBAL
                        else -> SyntaxTokenType.PHP_VARIABLE
                    }
                    out += SyntaxToken(varType, range)
                    prevSignificantWord = null
                    prevOperator = null
                }

                match.groups[PHP_GRP_NUMBER] != null -> {
                    out += SyntaxToken(SyntaxTokenType.NUMBER, range)
                    prevSignificantWord = null
                    prevOperator = null
                }

                match.groups[PHP_GRP_OPERATOR] != null -> {
                    out += SyntaxToken(SyntaxTokenType.OPERATOR, range)
                    prevOperator = raw
                    prevSignificantWord = null
                }

                match.groups[PHP_GRP_IDENT] != null -> {
                    val lower = raw.lowercase()
                    val nextChar = peekNextNonWhitespaceChar(slice, match.range.last + 1)
                    val nextTwo = peekNextNonWhitespacePair(slice, match.range.last + 1)

                    val tokenType = classifyPhpIdentifier(
                        raw = raw,
                        lower = lower,
                        prevWord = prevSignificantWord,
                        prevOperator = prevOperator,
                        nextChar = nextChar,
                        nextTwo = nextTwo,
                    )
                    if (tokenType != null) {
                        out += SyntaxToken(tokenType, range)
                    }
                    prevSignificantWord = lower
                    prevOperator = null
                }
            }
        }
    }

    private fun classifyPhpIdentifier(
        raw: String,
        lower: String,
        prevWord: String?,
        prevOperator: String?,
        nextChar: Char?,
        nextTwo: String?,
    ): SyntaxTokenType? {
        // Member access ($obj->prop / $obj->method())
        if (prevOperator == "->" || prevOperator == "?->") {
            return if (nextChar == '(') SyntaxTokenType.PHP_FUNCTION else SyntaxTokenType.PHP_PROPERTY
        }
        // Static member access (MyClass::CONST / MyClass::method())
        if (prevOperator == "::") {
            return when {
                lower == "class" -> SyntaxTokenType.PHP_KEYWORD
                nextChar == '(' -> SyntaxTokenType.PHP_FUNCTION
                raw.all { it.isUpperCase() || it.isDigit() || it == '_' } -> SyntaxTokenType.PHP_CONSTANT
                else -> SyntaxTokenType.PHP_PROPERTY
            }
        }
        // Declarations: function myFunc, class MyClass, new MyClass, extends Base
        when (prevWord) {
            "function" -> return SyntaxTokenType.PHP_FUNCTION
            "class", "interface", "trait", "enum", "extends", "implements", "new", "instanceof" ->
                return SyntaxTokenType.PHP_CLASS
            "const" -> return SyntaxTokenType.PHP_CONSTANT
        }
        // Control-flow keywords
        if (lower in PHP_CONTROL_KEYWORDS) {
            return SyntaxTokenType.PHP_CONTROL_KEYWORD
        }
        // Declaration/modifier/literal keywords
        if (lower in PHP_DECLARATION_KEYWORDS) {
            return SyntaxTokenType.PHP_KEYWORD
        }
        // Magic constants (__DIR__, __FILE__, ...)
        if (raw in PHP_MAGIC_CONSTANTS) {
            return SyntaxTokenType.PHP_CONSTANT
        }
        // Built-in scalar/special types (e.g., string, int, array, void) unless invoked as function
        if (lower in PHP_TYPES && nextChar != '(') {
            return SyntaxTokenType.PHP_TYPE
        }
        // Built-in PHP classes (PDO, DateTime, Exception, ...)
        if (raw in PHP_BUILTIN_CLASSES) {
            return SyntaxTokenType.PHP_CLASS
        }
        // Class name before :: (e.g., User::find())
        if (nextTwo == "::") {
            return SyntaxTokenType.PHP_CLASS
        }
        // Function call foo(...)
        if (nextChar == '(') {
            return SyntaxTokenType.PHP_FUNCTION
        }
        // UPPER_SNAKE_CASE constant
        if (raw.length >= 2 && raw[0].isUpperCase() && raw.all { it.isUpperCase() || it.isDigit() || it == '_' }) {
            return SyntaxTokenType.PHP_CONSTANT
        }
        // PascalCase type/class identifier (e.g. type hints: UserRepository $repo, return : Response)
        if (raw.length >= 2 && raw[0].isUpperCase() && raw.any { it.isLowerCase() }) {
            return SyntaxTokenType.PHP_CLASS
        }
        return null
    }

    private fun emitInterpolatedStringSubTokens(
        raw: String,
        baseOffset: Int,
        out: MutableList<SyntaxToken>,
    ) {
        doubleStringSubRegex.findAll(raw).forEach { sub ->
            val subRange = (baseOffset + sub.range.first)..(baseOffset + sub.range.last)
            when {
                sub.groups[1] != null -> {
                    out += SyntaxToken(SyntaxTokenType.STRING_ESCAPE, subRange)
                }
                sub.groups[2] != null -> {
                    out += SyntaxToken(SyntaxTokenType.PHP_VARIABLE, subRange)
                }
                sub.groups[3] != null -> {
                    val v = sub.value
                    val type = when {
                        v == "\$this" -> SyntaxTokenType.PHP_THIS
                        v in PHP_SUPERGLOBALS -> SyntaxTokenType.PHP_SUPERGLOBAL
                        else -> SyntaxTokenType.PHP_VARIABLE
                    }
                    out += SyntaxToken(type, subRange)
                }
            }
        }
    }

    private fun tokenizeHtml(
        fullCode: String,
        startOffset: Int,
        endExclusive: Int,
        out: MutableList<SyntaxToken>,
    ) {
        if (endExclusive <= startOffset) return
        val slice = fullCode.substring(startOffset, endExclusive)

        for (match in htmlMasterRegex.findAll(slice)) {
            val range = (startOffset + match.range.first)..(startOffset + match.range.last)
            val raw = match.value
            when {
                match.groups[1] != null -> {
                    out += SyntaxToken(SyntaxTokenType.COMMENT, range)
                }
                match.groups[2] != null -> {
                    out += SyntaxToken(SyntaxTokenType.HTML_DOCTYPE, range)
                }
                match.groups[3] != null -> {
                    tokenizeHtmlEmbeddedBlock(fullCode, range.first, range.last + 1, CodeLanguage.CSS, out)
                }
                match.groups[4] != null -> {
                    tokenizeHtmlEmbeddedBlock(fullCode, range.first, range.last + 1, CodeLanguage.JAVASCRIPT, out)
                }
                match.groups[5] != null -> {
                    tokenizeHtmlTag(raw, range.first, out)
                }
            }
        }
    }

    private fun tokenizeHtmlEmbeddedBlock(
        fullCode: String,
        blockStart: Int,
        blockEndExclusive: Int,
        embeddedLanguage: CodeLanguage,
        out: MutableList<SyntaxToken>,
    ) {
        val openTagClose = fullCode.indexOf('>', blockStart)
        val closeTagOpen = fullCode.lastIndexOf("</", blockEndExclusive - 1)
        if (openTagClose < 0 || closeTagOpen <= openTagClose) {
            tokenizeHtmlTag(fullCode.substring(blockStart, blockEndExclusive), blockStart, out)
            return
        }
        tokenizeHtmlTag(fullCode.substring(blockStart, openTagClose + 1), blockStart, out)
        val innerStart = openTagClose + 1
        if (closeTagOpen > innerStart) {
            when (embeddedLanguage) {
                CodeLanguage.CSS -> tokenizeCss(fullCode, innerStart, closeTagOpen, out)
                CodeLanguage.JAVASCRIPT -> tokenizeJs(fullCode, innerStart, closeTagOpen, out)
                else -> Unit
            }
        }
        tokenizeHtmlTag(fullCode.substring(closeTagOpen, blockEndExclusive), closeTagOpen, out)
    }

    private fun tokenizeHtmlTag(tagText: String, baseOffset: Int, out: MutableList<SyntaxToken>) {
        // Highlight opening `<tagName` or `</tagName`
        var idx = 1
        if (idx < tagText.length && tagText[idx] == '/') idx++
        while (idx < tagText.length && (tagText[idx].isLetterOrDigit() || tagText[idx] in "-:_")) {
            idx++
        }
        out += SyntaxToken(SyntaxTokenType.HTML_TAG, baseOffset until (baseOffset + idx))

        // Highlight closing `/>` or `>`
        val closeLen = if (tagText.endsWith("/>")) 2 else if (tagText.endsWith(">")) 1 else 0
        val bodyEnd = (tagText.length - closeLen).coerceAtLeast(idx)
        if (bodyEnd > idx) {
            val attrSlice = tagText.substring(idx, bodyEnd)
            for (m in htmlTagInternalRegex.findAll(attrSlice)) {
                val r = (baseOffset + idx + m.range.first)..(baseOffset + idx + m.range.last)
                when {
                    m.groups[1] != null -> out += SyntaxToken(SyntaxTokenType.STRING, r)
                    m.groups[2] != null -> out += SyntaxToken(SyntaxTokenType.HTML_ATTRIBUTE, r)
                }
            }
        }
        if (closeLen > 0) {
            out += SyntaxToken(
                SyntaxTokenType.HTML_TAG,
                (baseOffset + tagText.length - closeLen) until (baseOffset + tagText.length),
            )
        }
    }

    private fun tokenizeCss(
        fullCode: String,
        startOffset: Int,
        endExclusive: Int,
        out: MutableList<SyntaxToken>,
    ) {
        if (endExclusive <= startOffset) return
        val slice = fullCode.substring(startOffset, endExclusive)
        for (match in cssMasterRegex.findAll(slice)) {
            val range = (startOffset + match.range.first)..(startOffset + match.range.last)
            when {
                match.groups[1] != null -> out += SyntaxToken(SyntaxTokenType.COMMENT, range)
                match.groups[2] != null -> out += SyntaxToken(SyntaxTokenType.STRING, range)
                match.groups[3] != null -> out += SyntaxToken(SyntaxTokenType.CSS_AT_RULE, range)
                match.groups[4] != null -> out += SyntaxToken(SyntaxTokenType.CSS_VARIABLE, range)
                match.groups[5] != null -> out += SyntaxToken(SyntaxTokenType.CSS_COLOR, range)
                match.groups[6] != null -> out += SyntaxToken(SyntaxTokenType.CSS_SELECTOR, range)
                match.groups[7] != null -> out += SyntaxToken(SyntaxTokenType.CSS_PROPERTY, range)
                match.groups[8] != null -> out += SyntaxToken(SyntaxTokenType.NUMBER, range)
            }
        }
    }

    private fun tokenizeJs(
        fullCode: String,
        startOffset: Int,
        endExclusive: Int,
        out: MutableList<SyntaxToken>,
    ) {
        if (endExclusive <= startOffset) return
        val slice = fullCode.substring(startOffset, endExclusive)
        for (match in jsMasterRegex.findAll(slice)) {
            val range = (startOffset + match.range.first)..(startOffset + match.range.last)
            val raw = match.value
            when {
                match.groups[1] != null -> out += SyntaxToken(SyntaxTokenType.COMMENT, range)
                match.groups[2] != null -> out += SyntaxToken(SyntaxTokenType.STRING, range)
                match.groups[3] != null -> out += SyntaxToken(SyntaxTokenType.NUMBER, range)
                match.groups[4] != null -> out += SyntaxToken(SyntaxTokenType.OPERATOR, range)
                match.groups[5] != null -> {
                    val nextChar = peekNextNonWhitespaceChar(slice, match.range.last + 1)
                    val type = when {
                        raw in JS_KEYWORDS -> SyntaxTokenType.JS_KEYWORD
                        raw in JS_GLOBALS -> SyntaxTokenType.PHP_CLASS
                        nextChar == '(' -> SyntaxTokenType.PHP_FUNCTION
                        raw.length >= 2 && raw[0].isUpperCase() && raw.all { it.isUpperCase() || it.isDigit() || it == '_' } ->
                            SyntaxTokenType.PHP_CONSTANT
                        else -> null
                    }
                    if (type != null) out += SyntaxToken(type, range)
                }
            }
        }
    }

    private fun tokenizeJson(
        fullCode: String,
        startOffset: Int,
        endExclusive: Int,
        out: MutableList<SyntaxToken>,
    ) {
        if (endExclusive <= startOffset) return
        val slice = fullCode.substring(startOffset, endExclusive)
        for (match in jsonMasterRegex.findAll(slice)) {
            val range = (startOffset + match.range.first)..(startOffset + match.range.last)
            when {
                match.groups[1] != null -> out += SyntaxToken(SyntaxTokenType.JSON_KEY, range)
                match.groups[2] != null -> out += SyntaxToken(SyntaxTokenType.STRING, range)
                match.groups[3] != null -> out += SyntaxToken(SyntaxTokenType.NUMBER, range)
                match.groups[4] != null -> out += SyntaxToken(SyntaxTokenType.PHP_KEYWORD, range)
            }
        }
    }

    private fun tokenizeSql(
        fullCode: String,
        startOffset: Int,
        endExclusive: Int,
        out: MutableList<SyntaxToken>,
    ) {
        if (endExclusive <= startOffset) return
        val slice = fullCode.substring(startOffset, endExclusive)
        for (match in sqlMasterRegex.findAll(slice)) {
            val range = (startOffset + match.range.first)..(startOffset + match.range.last)
            when {
                match.groups[1] != null -> out += SyntaxToken(SyntaxTokenType.COMMENT, range)
                match.groups[2] != null -> out += SyntaxToken(SyntaxTokenType.STRING, range)
                match.groups[3] != null -> out += SyntaxToken(SyntaxTokenType.NUMBER, range)
                match.groups[4] != null -> {
                    if (match.value.uppercase() in SQL_KEYWORDS) {
                        out += SyntaxToken(SyntaxTokenType.SQL_KEYWORD, range)
                    }
                }
            }
        }
    }

    private fun isPhpIdentChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c.code >= 0x80

    private fun peekNextNonWhitespaceChar(text: String, fromIndex: Int): Char? {
        var i = fromIndex
        while (i < text.length && (text[i] == ' ' || text[i] == '\t' || text[i] == '\r' || text[i] == '\n')) {
            i++
        }
        return if (i < text.length) text[i] else null
    }

    private fun peekNextNonWhitespacePair(text: String, fromIndex: Int): String? {
        var i = fromIndex
        while (i < text.length && (text[i] == ' ' || text[i] == '\t')) {
            i++
        }
        return if (i + 1 < text.length) text.substring(i, i + 2) else null
    }
}
