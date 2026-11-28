package com.example

import com.example.ui.editor.AdvancedSearchEngine
import com.example.ui.editor.CodeFoldingEngine
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.ScopeBreadcrumbAnalyzer
import com.example.ui.editor.ScopeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorProFeaturesUnitTest {

    @Test
    fun advancedSearch_caseSensitiveAndRegex_andInvalidRegexNeverCrashes() {
        val code = """
            <?php
            ${'$'}user = "Admin";
            ${'$'}USER = "Guest";
            echo ${'$'}user . "_" . ${'$'}USER;
        """.trimIndent()

        // Case-insensitive literal
        val insensitive = AdvancedSearchEngine.findMatches(code, "user", caseSensitive = false, useRegex = false)
        assertNull(insensitive.regexError)
        assertEquals(4, insensitive.matches.size)

        // Case-sensitive literal
        val sensitive = AdvancedSearchEngine.findMatches(code, "user", caseSensitive = true, useRegex = false)
        assertNull(sensitive.regexError)
        assertEquals(2, sensitive.matches.size)

        // Regex matching PHP variables
        val regexResult = AdvancedSearchEngine.findMatches(code, """\$[A-Za-z_]+""", caseSensitive = false, useRegex = true)
        assertNull(regexResult.regexError)
        assertEquals(4, regexResult.matches.size)

        // Incomplete/invalid regex typed interactively must return error safely instead of throwing
        val brokenRegex = AdvancedSearchEngine.findMatches(code, "[unclosed(", caseSensitive = false, useRegex = true)
        assertTrue(brokenRegex.matches.isEmpty())
        assertNotNull(brokenRegex.regexError)

        // Replace All with regex
        val replaced = AdvancedSearchEngine.replaceAll(code, """"Admin"|"Guest"""", "\"Member\"", caseSensitive = true, useRegex = true)
        assertTrue(replaced.contains("\"Member\""))
        assertTrue(!replaced.contains("\"Admin\""))
        assertTrue(!replaced.contains("\"Guest\""))
    }

    @Test
    fun scopeBreadcrumbAnalyzer_tracksEnclosingPhpClassAndMethod() {
        val php = """
            <?php
            class OrderController {
                public function index() {
                    return "ok";
                }

                public function store() {
                    ${'$'}total = 100;
                    return ${'$'}total;
                }
            }
        """.trimIndent()

        val symbols = ScopeBreadcrumbAnalyzer.extractSymbols(php, CodeLanguage.PHP)
        assertEquals(3, symbols.size)
        assertEquals("OrderController", symbols[0].name)
        assertEquals(ScopeKind.CLASS, symbols[0].kind)

        // Line 8 is `$total = 100;` inside OrderController -> store()
        val enclosing = ScopeBreadcrumbAnalyzer.enclosingScopeAtLine(php, 8, CodeLanguage.PHP)
        assertEquals(2, enclosing.size)
        assertEquals("OrderController", enclosing[0].name)
        assertEquals("store()", enclosing[1].name)
        assertEquals(ScopeKind.METHOD, enclosing[1].kind)
    }

    @Test
    fun codeFoldingEngine_foldsRegionsAndPreservesHiddenLinesOnEdit() {
        val php = """
            <?php
            function greet(${'$'}name) {
                ${'$'}msg = "Hello " . ${'$'}name;
                return ${'$'}msg;
            }
            echo greet("Ali");
        """.trimIndent()

        val regions = CodeFoldingEngine.detectFoldableRegions(php, CodeLanguage.PHP)
        assertEquals(1, regions.size)
        assertEquals(2, regions[0].startLine)
        assertEquals(5, regions[0].endLine)

        // Collapse function greet() starting at line 2
        val projection = CodeFoldingEngine.project(php, setOf(2), CodeLanguage.PHP)
        assertEquals(1, projection.activeFoldRegions.size)
        assertEquals(listOf(1, 2, 6), projection.visibleLineToRealLine)
        assertTrue(projection.visibleText.contains("/* ⋯ +3 أسطر */"))
        assertTrue(!projection.visibleText.contains("return \$msg;"))

        // User edits the last visible line while function body stays folded
        val editedVisible = projection.visibleText.replace("echo greet(\"Ali\");", "echo greet(\"Omar\");")
        val mergedFull = CodeFoldingEngine.mergeEditedVisibleText(php, projection, editedVisible)

        // Hidden lines inside greet() MUST remain completely intact!
        assertTrue(mergedFull.contains("\$msg = \"Hello \" . \$name;"))
        assertTrue(mergedFull.contains("return \$msg;"))
        assertTrue(mergedFull.contains("echo greet(\"Omar\");"))
        assertTrue(!mergedFull.contains("/* ⋯ +"))
    }
}
