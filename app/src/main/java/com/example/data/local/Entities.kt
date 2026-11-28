package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ProjectRunMode {
    LOCAL_ENGINE,
    REMOTE_SERVER,
}

enum class RemoteServerType {
    XAMPP,
    VPS,
    CUSTOM,
}

enum class LogLevel {
    HTTP,
    PHP_ERROR,
    PHP_WARNING,
    CONSOLE,
    SQL,
}

@Entity(tableName = "php_projects")
data class PhpProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val rootPath: String,
    val entryFile: String = "index.php",
    val port: Int = 8080,
    val runMode: String = ProjectRunMode.LOCAL_ENGINE.name,
    val remoteProfileId: String? = null,
    val displayErrors: Boolean = true,
    val fileCount: Int = 1,
    val lastRunAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "remote_server_profiles")
data class RemoteServerProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val baseUrl: String,
    val serverType: String = RemoteServerType.XAMPP.name,
    val authHeader: String = "",
    val lastStatus: String = "",
    val lastLatencyMs: Long = -1L,
    val lastCheckedAt: Long = 0L,
)

@Entity(tableName = "execution_logs")
data class ExecutionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: String,
    val level: String,
    val statusCode: Int = 0,
    val message: String,
    val filePath: String? = null,
    val lineNumber: Int? = null,
    val durationMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "ai_chat_sessions")
data class AiChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String,
    val messageCount: Int = 0,
    val projectCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "ai_chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = AiChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId"])],
)
data class AiChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,
    val text: String,
    val projectJson: String? = null,
    val modelUsed: String? = null,
    val latencyMs: Long = 0L,
    val didFallback: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
