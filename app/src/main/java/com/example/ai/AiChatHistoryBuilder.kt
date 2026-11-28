package com.example.ai

/**
 * Pure, normalized conversation turn ready to be converted into Firebase AI `Content` objects.
 */
data class AiHistoryTurn(
    val role: String,
    val text: String,
)

/**
 * Builds clean, intent-aware multi-turn chat history for Gemini cloud requests.
 *
 * Key guarantees:
 * 1. Prevents stale/unrequested project code (such as an earlier "Notes App") from hijacking
 *    subsequent conversational turns or new project builds by compressing past generated projects
 *    into compact one-line summaries.
 * 2. Includes full source files ONLY for the single most recent generated project when the user's
 *    current intent is [AiTurnIntent.PROJECT_EDIT].
 * 3. Strictly enforces alternating "user" -> "model" turns (starting on "user", merging consecutive
 *    same-role turns from failed/cancelled requests, and ending on "model") so multi-turn cloud
 *    calls never fail with HTTP 400 role-order errors.
 */
object AiChatHistoryBuilder {

    private const val MAX_CHAT_TURNS = 12 // 6 complete user+model pairs
    private const val MAX_BUILD_TURNS = 8 // 4 complete user+model pairs

    fun buildTurns(
        messages: List<AiChatMessage>,
        targetIntent: AiTurnIntent,
        excludeMessageIds: Set<String> = emptySet(),
    ): List<AiHistoryTurn> {
        var filtered = messages.filterNot { it.id in excludeMessageIds || it.isStreaming }
        // Drop any trailing unanswered user turn (e.g., the current prompt being sent right now)
        while (filtered.lastOrNull()?.role == ChatRole.USER) {
            filtered = filtered.dropLast(1)
        }
        if (filtered.isEmpty()) return emptyList()

        // Find the single most recent assistant message carrying a generated project
        val latestProjectIndex = filtered.indexOfLast {
            it.role == ChatRole.ASSISTANT && it.generatedProject != null
        }

        val normalizedPairs = mutableListOf<AiHistoryTurn>()
        filtered.forEachIndexed { idx, msg ->
            if (msg.text.isBlank() && msg.generatedProject == null) return@forEachIndexed
            val roleStr = if (msg.role == ChatRole.USER) "user" else "model"

            val body = serializeMessageForIntent(
                message = msg,
                includeFullProjectCode = targetIntent == AiTurnIntent.PROJECT_EDIT && idx == latestProjectIndex,
            ).trim()
            if (body.isBlank()) return@forEachIndexed

            if (normalizedPairs.isEmpty()) {
                // Gemini history must always start with a user turn
                if (roleStr == "user") {
                    normalizedPairs += AiHistoryTurn(roleStr, body)
                }
            } else if (normalizedPairs.last().role == roleStr) {
                val prev = normalizedPairs.removeAt(normalizedPairs.lastIndex)
                normalizedPairs += AiHistoryTurn(roleStr, "${prev.text}\n\n$body")
            } else {
                normalizedPairs += AiHistoryTurn(roleStr, body)
            }
        }

        // History passed to startChat() before sendMessageStream(prompt) MUST end on a "model" turn
        while (normalizedPairs.isNotEmpty() && normalizedPairs.last().role != "model") {
            normalizedPairs.removeAt(normalizedPairs.lastIndex)
        }

        val maxTurns = if (targetIntent == AiTurnIntent.CHAT) MAX_CHAT_TURNS else MAX_BUILD_TURNS
        val trimmed = if (normalizedPairs.size > maxTurns) {
            normalizedPairs.takeLast(maxTurns)
        } else {
            normalizedPairs
        }

        // Guarantee trimmed window still starts with "user"
        return if (trimmed.firstOrNull()?.role == "model") trimmed.drop(1) else trimmed
    }

    internal fun serializeMessageForIntent(
        message: AiChatMessage,
        includeFullProjectCode: Boolean,
    ): String {
        val project = message.generatedProject ?: return stripRawProjectDelimiters(message.text)

        return if (includeFullProjectCode) {
            buildString {
                val cleanReply = stripRawProjectDelimiters(message.text)
                if (cleanReply.isNotBlank()) {
                    appendLine(cleanReply)
                }
                appendLine("<<<PROJECT>>>")
                appendLine("NAME: ${project.name}")
                if (project.summary.isNotBlank()) {
                    appendLine("SUMMARY: ${project.summary}")
                }
                appendLine("ENTRY: ${project.entryFile}")
                project.files.forEach { file ->
                    appendLine("<<<FILE: ${file.path}>>>")
                    appendLine(file.content)
                    appendLine("<<<END_FILE>>>")
                }
                appendLine("<<<END_PROJECT>>>")
            }
        } else {
            // Compact one-line summary so old project code never hijacks unrelated replies or new builds
            val fileList = project.files.joinToString(", ") { it.path }
            val cleanReply = stripRawProjectDelimiters(message.text)
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
                ?.take(140)
                .orEmpty()
            buildString {
                if (cleanReply.isNotBlank()) {
                    appendLine(cleanReply)
                }
                append("[ملخص مشروع سابق: \"${project.name}\" — الملفات: $fileList]")
            }
        }
    }

    private fun stripRawProjectDelimiters(text: String): String {
        val idx = text.indexOf("<<<PROJECT>>>")
        return if (idx >= 0) text.substring(0, idx).trim() else text.trim()
    }
}
