package com.example

import com.example.ai.AiChatRepository
import com.example.ai.AiProjectClipboardFormatter
import com.example.ai.AiStreamingProjectParser
import com.example.ai.GeneratedPhpProject
import com.example.ai.GeneratedProjectFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiStreamingParserUnitTest {

    @Test
    fun parsesExplanationAndTrimsPartialMarkerWhileStreaming() {
        val partial = "سأبني لك نظام مهام سريع بـ PHP و SQLite.\n<<<PR"
        val result = AiStreamingProjectParser.parse(partial, isComplete = false)

        assertEquals("سأبني لك نظام مهام سريع بـ PHP و SQLite.", result.replyText)
        assertNull(result.project)
        assertNull(result.activeWritingFile)
    }

    @Test
    fun parsesInProgressLiveFileCodeDuringStreaming() {
        val partial = """
            تم بدء بناء المشروع الخفيف:
            <<<PROJECT>>>
            NAME: نظام المهام السريع
            SUMMARY: تطبيق مهام بـ PHP و SQLite
            ENTRY: index.php
            <<<FILE: index.php>>>
            <?php
            echo "مرحبا";
        """.trimIndent()

        val result = AiStreamingProjectParser.parse(partial, isComplete = false)
        assertEquals("تم بدء بناء المشروع الخفيف:", result.replyText)
        assertNotNull(result.project)
        assertEquals("نظام المهام السريع", result.project?.name)
        assertEquals("index.php", result.project?.entryFile)
        assertEquals("index.php", result.activeWritingFile)
        assertEquals(1, result.project?.files?.size)
        assertTrue(result.project?.files?.first()?.content?.contains("مرحبا") == true)
    }

    @Test
    fun parsesCompletedMultiFileProjectCleanly() {
        val full = """
            تم إنشاء مشروع حاسبة الفواتير بنجاح.

            <<<PROJECT>>>
            NAME: حاسبة الفواتير
            SUMMARY: حساب البنود والضريبة بـ PHP
            ENTRY: index.php
            <<<FILE: index.php>>>
            <?php
            echo '<h1>فاتورة</h1>';
            <<<END_FILE>>>
            <<<FILE: style.css>>>
            body { background: #111; color: #fff; }
            <<<END_FILE>>>
            <<<END_PROJECT>>>
        """.trimIndent()

        val result = AiStreamingProjectParser.parse(full, isComplete = true)
        assertEquals("تم إنشاء مشروع حاسبة الفواتير بنجاح.", result.replyText)
        assertNull(result.activeWritingFile)
        val project = result.project
        assertNotNull(project)
        assertEquals("حاسبة الفواتير", project?.name)
        assertEquals("index.php", project?.entryFile)
        assertEquals(2, project?.files?.size)
        assertEquals("index.php", project?.files?.get(0)?.path)
        assertEquals("style.css", project?.files?.get(1)?.path)

        val clipboard = AiProjectClipboardFormatter.formatFullProject(project!!)
        assertTrue(clipboard.contains("// --- FILE: index.php ---"))
        assertTrue(clipboard.contains("// --- FILE: style.css ---"))
    }

    @Test
    fun fallsBackToFencedMarkdownCodeBlocksOnCompletion() {
        val markdown = """
            إليك كود صفحة PHP بسيطة:

            ```php
            <?php echo "Hello PHP"; ?>
            ```

            ```css
            body { color: cyan; }
            ```
        """.trimIndent()

        val result = AiStreamingProjectParser.parse(markdown, isComplete = true)
        assertEquals("إليك كود صفحة PHP بسيطة:", result.replyText)
        val project = result.project
        assertNotNull(project)
        assertEquals(2, project?.files?.size)
        assertEquals("index.php", project?.entryFile)
        assertEquals("style.css", project?.files?.get(1)?.path)
    }

    @Test
    fun encodesAndDecodesProjectJsonForRoomStorage() {
        val original = GeneratedPhpProject(
            name = "متجر PHP",
            summary = "متجر بسيط",
            entryFile = "index.php",
            files = listOf(
                GeneratedProjectFile("index.php", "<?php echo 1; ?>"),
                GeneratedProjectFile("style.css", "body { margin: 0; }"),
            ),
        )
        val encoded = AiChatRepository.encodeProject(original)
        val decoded = AiChatRepository.decodeProject(encoded)
        assertEquals(original, decoded)
    }
}
