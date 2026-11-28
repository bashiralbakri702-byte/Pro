package com.example

import com.example.ai.AiChatHistoryBuilder
import com.example.ai.AiChatMessage
import com.example.ai.AiChatMode
import com.example.ai.AiIntentClassifier
import com.example.ai.AiTurnIntent
import com.example.ai.ChatRole
import com.example.ai.GeneratedPhpProject
import com.example.ai.GeneratedProjectFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiChatHistoryAndIntentUnitTest {

    private fun sampleNotesProject() = GeneratedPhpProject(
        name = "لوحة ملاحظات احترافية",
        summary = "تطبيق ملاحظات بسيط",
        entryFile = "index.php",
        files = listOf(
            GeneratedProjectFile("index.php", "<?php echo 'Notes Board Secret Marker'; ?>"),
            GeneratedProjectFile("style.css", "body { background: #050b1f; }"),
        ),
    )

    private fun sampleStoreProject() = GeneratedPhpProject(
        name = "متجر إلكتروني",
        summary = "سلة مشتريات بـ PHP",
        entryFile = "index.php",
        files = listOf(
            GeneratedProjectFile("index.php", "<?php echo 'Store Latest Marker'; ?>"),
        ),
    )

    // ── 1. Token-Aware Prompt Classification & False-Positive Guards ──

    @Test
    fun `greetings dialects negations and notes-app complaints never trigger project build`() {
        val prompts = listOf(
            "مرحبا",
            "شلونك",
            "هلا شلونك اليوم",
            "غير صحيح",
            "هذا غير موجود",
            "لا أريد مشروع ملاحظات",
            "لا تنشئ لي مشروع",
            "لماذا التطبيق ينشئ لي لوحة ملاحظات؟",
            "هذا النموذج لا يرد على سؤالي",
            "التطبيق فيه خلل ولا يرد",
            "ما الفرق بين GET و POST؟",
            "don't build a notes app",
            "why does it create a notes app when I say hello?",
        )

        prompts.forEach { prompt ->
            val noProj = AiIntentClassifier.classify(prompt, AiChatMode.PROJECT_BUILDER, hasExistingProjectInSession = false)
            assertEquals("Expected CHAT (no proj) for '$prompt'", AiTurnIntent.CHAT, noProj.intent)
            assertFalse("Should not suggest build for '$prompt'", noProj.suggestBuildConfirmation)

            val withProj = AiIntentClassifier.classify(prompt, AiChatMode.PROJECT_BUILDER, hasExistingProjectInSession = true)
            assertEquals("Expected CHAT (with proj) for '$prompt'", AiTurnIntent.CHAT, withProj.intent)
            assertFalse("Should not suggest build (with proj) for '$prompt'", withProj.suggestBuildConfirmation)
        }
    }

    @Test
    fun `ambiguous app idea without explicit build verb replies conversationally with confirmation hint`() {
        val ambiguousIdeas = listOf(
            "فكرة متجر إلكتروني بسيط",
            "لوحة ملاحظات خفيفة",
            "simple php blog",
        )
        ambiguousIdeas.forEach { prompt ->
            val result = AiIntentClassifier.classify(
                rawPrompt = prompt,
                selectedMode = AiChatMode.PROJECT_BUILDER,
                hasExistingProjectInSession = false,
            )
            assertEquals("Ambiguous idea '$prompt' must reply conversationally first", AiTurnIntent.CHAT, result.intent)
            assertTrue("Ambiguous idea '$prompt' should surface one-tap build chip", result.suggestBuildConfirmation)
        }
    }

    @Test
    fun `explicit build verbs trigger NEW_PROJECT_BUILD and quick chat mode always forces CHAT`() {
        val buildPrompts = listOf(
            "أنشئ لي متجر إلكتروني بـ PHP",
            "اصنع نظام إدارة فواتير مع SQLite",
            "صمم لي صفحة تسجيل دخول",
            "build a php calculator app",
        )
        buildPrompts.forEach { prompt ->
            val builderRes = AiIntentClassifier.classify(
                rawPrompt = prompt,
                selectedMode = AiChatMode.PROJECT_BUILDER,
                hasExistingProjectInSession = false,
            )
            assertEquals("Expected NEW_PROJECT_BUILD for '$prompt'", AiTurnIntent.NEW_PROJECT_BUILD, builderRes.intent)

            val quickChatRes = AiIntentClassifier.classify(
                rawPrompt = prompt,
                selectedMode = AiChatMode.QUICK_CHAT,
                hasExistingProjectInSession = false,
            )
            assertEquals("QUICK_CHAT mode must stay CHAT for '$prompt'", AiTurnIntent.CHAT, quickChatRes.intent)
        }
    }

    @Test
    fun `follow-up edits route to PROJECT_EDIT only when a project exists and not overridden by new build`() {
        val editWithoutProj = AiIntentClassifier.classify(
            rawPrompt = "أضف الوضع الداكن",
            selectedMode = AiChatMode.PROJECT_BUILDER,
            hasExistingProjectInSession = false,
        )
        assertEquals(AiTurnIntent.CHAT, editWithoutProj.intent)

        val editWithProj = AiIntentClassifier.classify(
            rawPrompt = "أضف الوضع الداكن وغيّر لون الأزرار",
            selectedMode = AiChatMode.PROJECT_BUILDER,
            hasExistingProjectInSession = true,
        )
        assertEquals(AiTurnIntent.PROJECT_EDIT, editWithProj.intent)

        val newBuildWithExistingProj = AiIntentClassifier.classify(
            rawPrompt = "أنشئ لي متجر إلكتروني جديد",
            selectedMode = AiChatMode.PROJECT_BUILDER,
            hasExistingProjectInSession = true,
        )
        assertEquals(AiTurnIntent.NEW_PROJECT_BUILD, newBuildWithExistingProj.intent)
    }

    // ── 2. Intent-Aware Chat History Compaction & Strict Role Alternation ──

    @Test
    fun `CHAT and NEW_PROJECT_BUILD summarize past notes app instead of injecting raw project code`() {
        val messages = listOf(
            AiChatMessage(id = "u1", role = ChatRole.USER, text = "أنشئ لوحة ملاحظات"),
            AiChatMessage(
                id = "a1",
                role = ChatRole.ASSISTANT,
                text = "تم إنشاء لوحة ملاحظات احترافية وخفيفة.",
                generatedProject = sampleNotesProject(),
            ),
            AiChatMessage(id = "u2", role = ChatRole.USER, text = "مرحبا"),
            AiChatMessage(id = "a2", role = ChatRole.ASSISTANT, text = "", isStreaming = true),
        )

        val chatHistory = AiChatHistoryBuilder.buildTurns(
            messages = messages,
            targetIntent = AiTurnIntent.CHAT,
            excludeMessageIds = setOf("u2", "a2"),
        )
        assertEquals(2, chatHistory.size)
        assertEquals("user", chatHistory[0].role)
        assertEquals("model", chatHistory[1].role)
        assertFalse(
            "CHAT history must NOT leak raw <<<PROJECT>>> markers",
            chatHistory[1].text.contains("<<<PROJECT>>>"),
        )
        assertFalse(
            "CHAT history must NOT leak raw notes app PHP code",
            chatHistory[1].text.contains("Notes Board Secret Marker"),
        )
        assertTrue(
            "CHAT history should include compact summary line",
            chatHistory[1].text.contains("ملخص مشروع سابق"),
        )

        val newBuildHistory = AiChatHistoryBuilder.buildTurns(
            messages = messages,
            targetIntent = AiTurnIntent.NEW_PROJECT_BUILD,
            excludeMessageIds = setOf("u2", "a2"),
        )
        assertFalse(
            "NEW_PROJECT_BUILD must summarize older projects so they do not bleed into new builds",
            newBuildHistory[1].text.contains("Notes Board Secret Marker"),
        )
    }

    @Test
    fun `PROJECT_EDIT includes full code ONLY for the latest project and summarizes earlier ones`() {
        val messages = listOf(
            AiChatMessage(id = "u1", role = ChatRole.USER, text = "أنشئ لوحة ملاحظات"),
            AiChatMessage(
                id = "a1",
                role = ChatRole.ASSISTANT,
                text = "تم إنشاء لوحة ملاحظات.",
                generatedProject = sampleNotesProject(),
            ),
            AiChatMessage(id = "u2", role = ChatRole.USER, text = "أنشئ متجر إلكتروني"),
            AiChatMessage(
                id = "a2",
                role = ChatRole.ASSISTANT,
                text = "تم إنشاء المتجر.",
                generatedProject = sampleStoreProject(),
            ),
            AiChatMessage(id = "u3", role = ChatRole.USER, text = "أضف زر خصم"),
            AiChatMessage(id = "a3", role = ChatRole.ASSISTANT, text = "", isStreaming = true),
        )

        val editHistory = AiChatHistoryBuilder.buildTurns(
            messages = messages,
            targetIntent = AiTurnIntent.PROJECT_EDIT,
            excludeMessageIds = setOf("u3", "a3"),
        )

        assertEquals(4, editHistory.size)
        // Older notes project is summarized
        assertFalse(editHistory[1].text.contains("Notes Board Secret Marker"))
        assertTrue(editHistory[1].text.contains("ملخص مشروع سابق"))
        // Latest store project includes full code for accurate edits
        assertTrue(editHistory[3].text.contains("<<<PROJECT>>>"))
        assertTrue(editHistory[3].text.contains("Store Latest Marker"))
    }

    @Test
    fun `history builder enforces strict alternating user-model roles even after failed turns`() {
        val messyMessages = listOf(
            AiChatMessage(id = "a0", role = ChatRole.ASSISTANT, text = "orphan welcome"),
            AiChatMessage(id = "u1", role = ChatRole.USER, text = "أول رسالة فشلت"),
            AiChatMessage(id = "u2", role = ChatRole.USER, text = "ثاني رسالة"),
            AiChatMessage(id = "a1", role = ChatRole.ASSISTANT, text = "رد المساعد"),
            AiChatMessage(id = "u3", role = ChatRole.USER, text = "رسالة معلقة"),
        )

        val turns = AiChatHistoryBuilder.buildTurns(
            messages = messyMessages,
            targetIntent = AiTurnIntent.CHAT,
        )
        assertEquals(2, turns.size)
        assertEquals("user", turns[0].role)
        assertTrue(turns[0].text.contains("أول رسالة فشلت"))
        assertTrue(turns[0].text.contains("ثاني رسالة"))
        assertEquals("model", turns[1].role)
        assertEquals("رد المساعد", turns[1].text)
    }
}
