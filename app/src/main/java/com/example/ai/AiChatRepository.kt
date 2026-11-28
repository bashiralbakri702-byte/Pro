package com.example.ai

import com.example.data.local.AiChatDao
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.AiChatSessionEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class AiChatRepository(
    private val aiChatDao: AiChatDao,
) {
    val sessions: Flow<List<AiChatSessionEntity>> = aiChatDao.observeAllSessions()

    suspend fun loadMessages(sessionId: String): List<AiChatMessage> {
        return aiChatDao.getMessagesForSession(sessionId).map { entity ->
            val role = runCatching { ChatRole.valueOf(entity.role) }.getOrDefault(ChatRole.USER)
            val decodedProject = entity.projectJson?.let { decodeProject(it) }
            val derivedIntent = when {
                role != ChatRole.ASSISTANT -> null
                decodedProject != null -> AiTurnIntent.NEW_PROJECT_BUILD
                else -> AiTurnIntent.CHAT
            }
            AiChatMessage(
                id = entity.id,
                role = role,
                text = entity.text,
                generatedProject = decodedProject,
                isStreaming = false,
                modelUsed = entity.modelUsed,
                latencyMs = entity.latencyMs,
                didFallback = entity.didFallback,
                turnIntent = derivedIntent,
            )
        }
    }

    suspend fun saveMessage(
        sessionId: String,
        sessionTitle: String,
        mode: AiChatMode,
        message: AiChatMessage,
    ) {
        val now = System.currentTimeMillis()
        val existing = aiChatDao.getSessionById(sessionId)
        val nextMsgCount = (existing?.messageCount ?: 0) + 1
        val nextProjCount = (existing?.projectCount ?: 0) + if (message.generatedProject != null) 1 else 0

        val session = existing?.copy(
            mode = mode.name,
            messageCount = nextMsgCount,
            projectCount = nextProjCount,
            updatedAt = now,
        ) ?: AiChatSessionEntity(
            id = sessionId,
            title = sessionTitle.take(48).ifBlank { "محادثة PHP جديدة" },
            mode = mode.name,
            messageCount = 1,
            projectCount = if (message.generatedProject != null) 1 else 0,
            createdAt = now,
            updatedAt = now,
        )

        aiChatDao.upsertSession(session)
        aiChatDao.insertMessage(
            AiChatMessageEntity(
                id = message.id,
                sessionId = sessionId,
                role = message.role.name,
                text = message.text,
                projectJson = message.generatedProject?.let { encodeProject(it) },
                modelUsed = message.modelUsed,
                latencyMs = message.latencyMs,
                didFallback = message.didFallback,
                createdAt = now,
            ),
        )
    }

    suspend fun deleteSession(sessionId: String) {
        aiChatDao.deleteSessionById(sessionId)
    }

    suspend fun clearAllSessions() {
        aiChatDao.deleteAllSessions()
    }

    companion object {
        fun encodeProject(project: GeneratedPhpProject): String {
            val root = JSONObject()
            root.put("name", project.name)
            root.put("summary", project.summary)
            root.put("entryFile", project.entryFile)
            val filesArray = JSONArray()
            project.files.forEach { file ->
                val obj = JSONObject()
                obj.put("path", file.path)
                obj.put("content", file.content)
                filesArray.put(obj)
            }
            root.put("files", filesArray)
            return root.toString()
        }

        fun decodeProject(json: String): GeneratedPhpProject? {
            return runCatching {
                val root = JSONObject(json)
                val filesArray = root.optJSONArray("files") ?: return null
                val files = buildList {
                    for (i in 0 until filesArray.length()) {
                        val obj = filesArray.optJSONObject(i) ?: continue
                        val path = obj.optString("path").trim()
                        val content = obj.optString("content")
                        if (path.isNotBlank() && content.isNotEmpty()) {
                            add(GeneratedProjectFile(path = path, content = content))
                        }
                    }
                }
                if (files.isEmpty()) return null
                GeneratedPhpProject(
                    name = root.optString("name", "مشروع PHP").ifBlank { "مشروع PHP" },
                    summary = root.optString("summary", ""),
                    entryFile = root.optString("entryFile", files.first().path).ifBlank { files.first().path },
                    files = files,
                )
            }.getOrNull()
        }
    }
}
