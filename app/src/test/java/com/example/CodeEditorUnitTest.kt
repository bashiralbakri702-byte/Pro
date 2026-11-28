package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.ui.editor.CodeEditorUtils
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.editor.PhpSyntaxHighlighter
import com.example.ui.editor.SyntaxHighlightEngine
import com.example.ui.editor.SyntaxTokenType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeEditorUnitTest {

    @Test
    fun detectsLanguagesFromFilePaths() {
        assertEquals(CodeLanguage.PHP, CodeLanguage.fromFilePath("index.php"))
        assertEquals(CodeLanguage.CSS, CodeLanguage.fromFilePath("assets/style.css"))
        assertEquals(CodeLanguage.JAVASCRIPT, CodeLanguage.fromFilePath("app.js"))
        assertEquals(CodeLanguage.JSON, CodeLanguage.fromFilePath("composer.json"))
        assertEquals(CodeLanguage.SQL, CodeLanguage.fromFilePath("schema.sql"))
        assertEquals(CodeLanguage.HTML, CodeLanguage.fromFilePath("views/home.html"))
        assertEquals(CodeLanguage.PLAIN, CodeLanguage.fromFilePath("README.md"))
    }

    @Test
    fun highlightsPhpTokensAndSearchMatches() {
        val code = "<?php\n\$user = \$_GET['name'] ?? 'guest';\necho \"Hello \$user\";"
        val highlighted = PhpSyntaxHighlighter.highlight(
            code = code,
            language = CodeLanguage.PHP,
            searchQuery = "user",
            activeMatchRange = 7..10,
        )
        assertEquals(code, highlighted.text)
        assertTrue(highlighted.spanStyles.size >= 6)
    }

    @Test
    fun tokenizesPhpTagsVariablesKeywordsTypesClassesAttributesAndDocblocks() {
        val code = """
            <?php
            /**
             * @param string ${'$'}name
             * @return int
             */
            #[Route('/users')]
            class UserController {
                public function greet(string ${'$'}name): int {
                    ${'$'}id = ${'$'}_GET['id'] ?? 42;
                    ${'$'}this->log(__DIR__, new PDO('sqlite::memory:'));
                    if (${'$'}id > 0) {
                        return strlen(${'$'}name);
                    }
                    return 0;
                }
            }
            ?>
        """.trimIndent()

        val tokens = SyntaxHighlightEngine.tokenize(code, CodeLanguage.PHP)
        fun hasToken(type: SyntaxTokenType, text: String): Boolean =
            tokens.any { it.type == type && code.substring(it.range) == text }

        assertTrue(hasToken(SyntaxTokenType.PHP_OPEN_TAG, "<?php"))
        assertTrue(hasToken(SyntaxTokenType.PHP_CLOSE_TAG, "?>"))
        assertTrue(hasToken(SyntaxTokenType.DOCBLOCK_TAG, "@param"))
        assertTrue(hasToken(SyntaxTokenType.DOCBLOCK_TAG, "@return"))
        assertTrue(hasToken(SyntaxTokenType.PHP_ATTRIBUTE, "#[Route('/users')]"))
        assertTrue(hasToken(SyntaxTokenType.PHP_KEYWORD, "class"))
        assertTrue(hasToken(SyntaxTokenType.PHP_CLASS, "UserController"))
        assertTrue(hasToken(SyntaxTokenType.PHP_KEYWORD, "public"))
        assertTrue(hasToken(SyntaxTokenType.PHP_KEYWORD, "function"))
        assertTrue(hasToken(SyntaxTokenType.PHP_FUNCTION, "greet"))
        assertTrue(hasToken(SyntaxTokenType.PHP_TYPE, "string"))
        assertTrue(hasToken(SyntaxTokenType.PHP_TYPE, "int"))
        assertTrue(hasToken(SyntaxTokenType.PHP_VARIABLE, "\$name"))
        assertTrue(hasToken(SyntaxTokenType.PHP_SUPERGLOBAL, "\$_GET"))
        assertTrue(hasToken(SyntaxTokenType.PHP_THIS, "\$this"))
        assertTrue(hasToken(SyntaxTokenType.PHP_FUNCTION, "log"))
        assertTrue(hasToken(SyntaxTokenType.PHP_CONSTANT, "__DIR__"))
        assertTrue(hasToken(SyntaxTokenType.PHP_CLASS, "PDO"))
        assertTrue(hasToken(SyntaxTokenType.PHP_CONTROL_KEYWORD, "if"))
        assertTrue(hasToken(SyntaxTokenType.PHP_CONTROL_KEYWORD, "return"))
        assertTrue(hasToken(SyntaxTokenType.PHP_FUNCTION, "strlen"))
        assertTrue(hasToken(SyntaxTokenType.NUMBER, "42"))
        assertTrue(hasToken(SyntaxTokenType.OPERATOR, "??"))
        assertTrue(hasToken(SyntaxTokenType.OPERATOR, "->"))
    }

    @Test
    fun stringsContainingCommentDelimitersAndClosingTagsDoNotBreakTokenization() {
        val code = """
            <?php
            ${'$'}url = "https://example.com/api";
            ${'$'}tag = "?>";
            // it's a comment with an apostrophe
            ${'$'}after = 123;
        """.trimIndent()

        val tokens = SyntaxHighlightEngine.tokenize(code, CodeLanguage.PHP)
        // URL string must stay a single STRING, never split into a COMMENT on //
        assertTrue(tokens.any { it.type == SyntaxTokenType.STRING && code.substring(it.range) == "\"https://example.com/api\"" })
        assertFalse(tokens.any { it.type == SyntaxTokenType.COMMENT && code.substring(it.range).contains("example.com") })

        // "?>" inside string must NOT close the PHP island; $after must still be a PHP_VARIABLE
        assertFalse(tokens.any { it.type == SyntaxTokenType.PHP_CLOSE_TAG })
        assertTrue(tokens.any { it.type == SyntaxTokenType.PHP_VARIABLE && code.substring(it.range) == "\$after" })
        assertTrue(tokens.any { it.type == SyntaxTokenType.NUMBER && code.substring(it.range) == "123" })
    }

    @Test
    fun interpolatesDoubleQuotedAndHeredocStringsButNotSingleQuotedOrNowdoc() {
        val code = """
            <?php
            ${'$'}a = "Hello ${'$'}user\n";
            ${'$'}b = 'Literal ${'$'}user';
            ${'$'}h = <<<EOT
            Hi ${'$'}hero
            EOT;
            ${'$'}n = <<<'NOW'
            Raw ${'$'}nowVar
            NOW;
        """.trimIndent()

        val tokens = SyntaxHighlightEngine.tokenize(code, CodeLanguage.PHP)
        assertTrue(tokens.any { it.type == SyntaxTokenType.PHP_VARIABLE && code.substring(it.range) == "\$user" && it.range.first < code.indexOf("\$b") })
        assertTrue(tokens.any { it.type == SyntaxTokenType.STRING_ESCAPE && code.substring(it.range) == "\\n" })
        // Single-quoted string must NOT emit PHP_VARIABLE for $user
        val singleStart = code.indexOf("'Literal")
        val singleEnd = code.indexOf("';", singleStart)
        assertFalse(tokens.any { it.type == SyntaxTokenType.PHP_VARIABLE && it.range.first in singleStart..singleEnd })

        // Heredoc interpolates $hero, Nowdoc does NOT interpolate $nowVar
        assertTrue(tokens.any { it.type == SyntaxTokenType.PHP_VARIABLE && code.substring(it.range) == "\$hero" })
        assertFalse(tokens.any { it.type == SyntaxTokenType.PHP_VARIABLE && code.substring(it.range) == "\$nowVar" })
    }

    @Test
    fun mixedHtmlAndPhpKeepsHtmlTextAndHashLinksOutOfPhpMode() {
        val code = """
            <!DOCTYPE html>
            <html>
            <head><style>.hero { color: #ff00aa; }</style></head>
            <body>
            <p>if class return true</p>
            <a href="#section">Link</a>
            <?= htmlspecialchars(${'$'}title) ?>
            </body>
            </html>
        """.trimIndent()

        val tokens = SyntaxHighlightEngine.tokenize(code, CodeLanguage.PHP)
        // HTML text words should not be highlighted as PHP keywords
        val pStart = code.indexOf("<p>")
        val pEnd = code.indexOf("</p>")
        assertFalse(tokens.any {
            (it.type == SyntaxTokenType.PHP_KEYWORD || it.type == SyntaxTokenType.PHP_CONTROL_KEYWORD) &&
                it.range.first in pStart..pEnd
        })
        // href="#section" must not trigger a PHP # comment
        assertFalse(tokens.any { it.type == SyntaxTokenType.COMMENT })
        // Embedded CSS color and PHP short echo tag must both be recognized
        assertTrue(tokens.any { it.type == SyntaxTokenType.CSS_COLOR && code.substring(it.range) == "#ff00aa" })
        assertTrue(tokens.any { it.type == SyntaxTokenType.PHP_OPEN_TAG && code.substring(it.range) == "<?=" })
        assertTrue(tokens.any { it.type == SyntaxTokenType.PHP_VARIABLE && code.substring(it.range) == "\$title" })
        assertTrue(tokens.any { it.type == SyntaxTokenType.PHP_CLOSE_TAG && code.substring(it.range) == "?>" })
    }

    @Test
    fun respectsSyntaxHighlightingDisabledFlag() {
        val code = "<?php \$x = 1; echo \$x; ?>"
        val disabled = PhpSyntaxHighlighter.highlight(
            code = code,
            language = CodeLanguage.PHP,
            theme = EditorThemeRegistry.darkPlus,
            syntaxHighlightingEnabled = false,
        )
        assertEquals(code, disabled.text)
        assertEquals(1, disabled.spanStyles.size)
    }

    @Test
    fun calculatesCursorLineColumnAndLineOffsets() {
        val text = "<?php\n\$a = 1;\n\$b = 2;"
        assertEquals(1, CodeEditorUtils.calculateCursorPosition(text, 0).line)
        assertEquals(1, CodeEditorUtils.calculateCursorPosition(text, 0).column)
        assertEquals(2, CodeEditorUtils.calculateCursorPosition(text, 6).line)
        assertEquals(1, CodeEditorUtils.calculateCursorPosition(text, 6).column)
        assertEquals(3, CodeEditorUtils.calculateCursorPosition(text, 16).line)
        assertEquals(3, CodeEditorUtils.calculateCursorPosition(text, 16).column)
        assertEquals(14, CodeEditorUtils.lineStartOffset(text, 3))
    }

    @Test
    fun appliesSmartAutoIndentAfterOpeningBrace() {
        val prev = TextFieldValue("if (\$ok) {", TextRange(10))
        val afterEnter = TextFieldValue("if (\$ok) {\n", TextRange(11))
        val indented = CodeEditorUtils.applySmartAutoIndent(prev, afterEnter, tabSize = 4)
        assertEquals("if (\$ok) {\n    ", indented.text)
        assertEquals(TextRange(15), indented.selection)
    }

    @Test
    fun findsCaseInsensitiveSearchMatches() {
        val matches = CodeEditorUtils.findAllMatches("echo \$pdo; \$PDO->query();", "pdo")
        assertEquals(listOf(6..8, 12..14), matches)
    }
}
