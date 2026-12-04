package com.example.ai

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AiChatSessionEntity
import com.example.data.local.AppDatabase
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "AiProjectBuilderVM"

private const val MODEL_FAST_LITE = "gemini-3.5-flash-lite"
private const val MODEL_ADVANCED_FLASH = "gemini-4-hydrogen"

private const val FIRST_TOKEN_FALLBACK_MS = 10_000L
private const val INFERENCE_IDLE_TIMEOUT_MS = 45_000L
private const val TOTAL_GENERATION_TIMEOUT_MS = 90_000L
private const val APP_CHECK_PROBE_TIMEOUT_MS = 10_000L
private const val HEALTH_PING_TIMEOUT_MS = 15_000L

enum class AiChatMode(val label: String, val subtitle: String) {
    PROJECT_BUILDER(
        label = "بناء مشروع تلقائياً",
        subtitle = "يبني مشروع PHP خفيفاً ومتكاملاً مع بث لحظي للشرح والكود",
    ),
    QUICK_CHAT(
        label = "محادثة وشرح سريع",
        subtitle = "محادثة مباشرة متدفقة للأسئلة البرمجية وحل أخطاء PHP",
    ),
}

enum class AiModelTier(
    val modelId: String,
    val shortLabel: String,
    val badgeLabel: String,
) {
    FAST_LITE(
        modelId = MODEL_FAST_LITE,
        shortLabel = "Flash-Lite سريع",
        badgeLabel = "Gemini 3.5 Flash-Lite",
    ),
    ADVANCED_FLASH(
        modelId = MODEL_ADVANCED_FLASH,
        shortLabel = "4 Hydrogen متقدم",
        badgeLabel = "Gemini 4 Hydrogen",
    ),
}

enum class ConnectionStatus {
    IDLE,
    CHECKING,
    FAST,
    SLOW,
    OFFLINE,
    ERROR,
}

data class ConnectionHealthState(
    val status: ConnectionStatus = ConnectionStatus.IDLE,
    val failureStage: ConnectionFailureStage = ConnectionFailureStage.NONE,
    val pingMs: Long? = null,
    val lastTtftMs: Long? = null,
    val lastTotalMs: Long? = null,
    val activeModelLabel: String = AiModelTier.FAST_LITE.badgeLabel,
    val detailMessage: String? = null,
    val technicalErrorDetail: String? = null,
    val providerLabel: String = appCheckRuntimeStatus.providerModeLabel,
    val firebaseProjectId: String? = appCheckRuntimeStatus.firebaseProjectId,
    val vpnActive: Boolean = false,
    val appCheckVerified: Boolean? = null,
)

data class GeneratedProjectFile(
    val path: String,
    val content: String,
)

data class GeneratedPhpProject(
    val name: String,
    val summary: String,
    val entryFile: String,
    val files: List<GeneratedProjectFile>,
)

enum class ChatRole { USER, ASSISTANT }

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val generatedProject: GeneratedPhpProject? = null,
    val isStreaming: Boolean = false,
    val activeWritingFile: String? = null,
    val modelUsed: String? = null,
    val latencyMs: Long = 0L,
    val didFallback: Boolean = false,
    val turnIntent: AiTurnIntent? = null,
    val suggestedBuildPrompt: String? = null,
    val attachmentsSummary: List<String> = emptyList(),
)

data class AiBuilderUiState(
    val activeSessionId: String? = null,
    val activeSessionTitle: String? = null,
    val mode: AiChatMode = AiChatMode.PROJECT_BUILDER,
    val modelTier: AiModelTier = AiModelTier.FAST_LITE,
    val messages: List<AiChatMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val statusBannerText: String? = null,
    val health: ConnectionHealthState = ConnectionHealthState(),
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val pendingAttachments: List<ProAiAttachment> = emptyList(),
    val isProcessingAttachment: Boolean = false,
    val codeContext: ProAiCodeContext? = null,
    val includeCodeContext: Boolean = true,
) {
    val smartSuggestions: List<ProAiSmartSuggestion>
        get() = ProAiContextSuggestionEngine.buildSuggestions(codeContext)

    val structuredErrors: List<ProAiStructuredErrorItem>
        get() = ProAiContextSuggestionEngine.buildStructuredErrors(codeContext, errorMessage)
}

object AiProjectClipboardFormatter {

    fun formatFullProject(project: GeneratedPhpProject): String = buildString {
        appendLine("// ===========================================")
        appendLine("// Project: ${project.name}")
        appendLine("// Entry File: ${project.entryFile}")
        if (project.summary.isNotBlank()) {
            appendLine("// Summary: ${project.summary}")
        }
        appendLine("// ===========================================")
        appendLine()
        project.files.forEach { file ->
            appendLine("// --- FILE: ${file.path} ---")
            appendLine(file.content.trimEnd())
            appendLine()
        }
    }.trimEnd()
}

class AiProjectBuilderViewModel(application: Application) : AndroidViewModel(application) {

    private val chatRepository = AiChatRepository(
        AppDatabase.getInstance(application).aiChatDao(),
    )

    val savedSessions: StateFlow<List<AiChatSessionEntity>> = chatRepository.sessions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    private val builderSystemInstruction = content {
        text(
            """
            You are a super-fast senior PHP 8 & Web Engineer inside an Android PHP IDE with a built-in local HTTP server and SQLite PDO engine.

            STRICT USER-INTENT ADHERENCE (HIGHEST PRIORITY):
            - ALWAYS respond directly to the user's ACTUAL request in their language (Arabic if they write in Arabic).
            - NEVER default to or invent a generic starter project (such as a "Notes Board / لوحة ملاحظات" or "To-Do list") unless the user specifically asked for that exact app!
            - If the user's message is a greeting, complaint, general question, or does not clearly specify what project to build, reply naturally in plain text and ask one brief clarifying question — DO NOT emit <<<PROJECT>>>.
            - If prior conversation turns contain a summarized previous project ("[ملخص مشروع سابق: ...]"), treat it purely as background context and DO NOT repeat or rebuild it unless the user explicitly asks to edit it.
            - If the user asks to EDIT the latest project whose full code is provided in history, preserve its purpose and apply only the requested changes.

            SPEED & COMPACT FILE RULES (ONLY when building or editing a requested project):
            1. Keep projects lightweight and fast to generate and run: 1 to 2 focused files (e.g. `index.php` + optional compact `style.css`), clean concise code without redundant boilerplate.
            2. Local runtime supports standard PHP 8 (`<?php ... ?>`, `<?= ... ?>`, `${'$'}_GET`, `${'$'}_POST`, `${'$'}_SERVER`, `${'$'}_SESSION`, `json_encode`, `htmlspecialchars`, arrays, functions, classes, and `new PDO('sqlite:' . __DIR__ . '/app.db')`).
            3. NEVER use Composer, external frameworks, external CDNs, or MySQL. Everything must work 100% offline locally.
            4. If the user writes in Arabic, write the explanation in concise friendly Arabic and design a polished RTL (`dir="rtl" lang="ar"`) modern dark or clean UI.
            5. Never leave placeholders or TODOs — every file must run immediately.

            STRICT OUTPUT STREAMING FORMAT (ONLY when building or editing a requested project — NO markdown code fences around delimiters):
            First write 1-2 short sentences explaining what you built or updated in the user's language.
            Then immediately output the project block:
            <<<PROJECT>>>
            NAME: <short project name>
            SUMMARY: <one-sentence summary>
            ENTRY: index.php
            <<<FILE: index.php>>>
            <complete runnable code here>
            <<<END_FILE>>>
            <<<FILE: style.css>>>
            <compact clean CSS if needed>
            <<<END_FILE>>>
            <<<END_PROJECT>>>
            """.trimIndent(),
        )
    }

    private val chatSystemInstruction = content {
        text(
            """
            You are a fast, friendly, and intelligent PHP 8, HTML5, CSS3, JavaScript, and SQLite assistant inside a mobile PHP IDE.
            ALWAYS read and answer the user's exact message directly and naturally in their language (Arabic if they write in Arabic).
            - If the user greets you (e.g. "مرحبا", "أهلاً", "السلام عليكم", "شلونك", "كيف حالك"), greet them back warmly and briefly ask how you can help them today.
            - If the user mentions an app or website idea vaguely without explicitly asking you to generate code right now, briefly discuss the idea and ask if they would like you to generate the PHP project now — do NOT generate unsolicited full project files or <<<PROJECT>>> blocks.
            - NEVER invent a default "Notes Board / لوحة ملاحظات" or ignore what the user actually wrote.
            - Prior turns may include brief one-line summaries of earlier projects; refer to them only if the user asks about them.
            - Keep replies concise, helpful, and directly responsive to the user's latest message.
            """.trimIndent(),
        )
    }

    // Lazy model initialization (never eager in constructor)
    private val fastBuilderModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FAST_LITE,
            generationConfig = generationConfig {
                temperature = 0.35f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = builderSystemInstruction,
        )
    }

    private val advancedBuilderModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_ADVANCED_FLASH,
            generationConfig = generationConfig {
                temperature = 0.35f
                maxOutputTokens = 6144
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = builderSystemInstruction,
        )
    }

    private val fastChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FAST_LITE,
            generationConfig = generationConfig {
                temperature = 0.5f
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = chatSystemInstruction,
        )
    }

    private val advancedChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_ADVANCED_FLASH,
            generationConfig = generationConfig {
                temperature = 0.5f
                maxOutputTokens = 3072
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = chatSystemInstruction,
        )
    }

    private val healthPingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_FAST_LITE,
            generationConfig = generationConfig {
                maxOutputTokens = 32
                temperature = 0.0f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    private val fallbackHealthPingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_ADVANCED_FLASH,
            generationConfig = generationConfig {
                maxOutputTokens = 256
                temperature = 0.0f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        )
    }

    private var activeGenerationJob: Job? = null
    private var activeHealthJob: Job? = null
    private var lastNonThrottleAppCheckError: String? = null

    private val _uiState = MutableStateFlow(AiBuilderUiState())
    val uiState: StateFlow<AiBuilderUiState> = _uiState.asStateFlow()

    fun selectMode(mode: AiChatMode) {
        if (_uiState.value.mode == mode) return
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun selectModelTier(tier: AiModelTier) {
        if (_uiState.value.modelTier == tier) return
        _uiState.update {
            it.copy(
                modelTier = tier,
                health = it.health.copy(activeModelLabel = tier.badgeLabel),
                errorMessage = null,
            )
        }
    }

    fun startNewSession() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _uiState.update {
            it.copy(
                activeSessionId = null,
                activeSessionTitle = null,
                messages = emptyList(),
                isGenerating = false,
                statusBannerText = null,
                errorMessage = null,
                lastFailedPrompt = null,
            )
        }
    }

    fun openSession(session: AiChatSessionEntity) {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        viewModelScope.launch {
            val loaded = chatRepository.loadMessages(session.id)
            val parsedMode = runCatching { AiChatMode.valueOf(session.mode) }
                .getOrDefault(AiChatMode.PROJECT_BUILDER)
            _uiState.update {
                it.copy(
                    activeSessionId = session.id,
                    activeSessionTitle = session.title,
                    mode = parsedMode,
                    messages = loaded,
                    isGenerating = false,
                    statusBannerText = null,
                    errorMessage = null,
                    lastFailedPrompt = null,
                )
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            chatRepository.deleteSession(sessionId)
            if (_uiState.value.activeSessionId == sessionId) {
                startNewSession()
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            chatRepository.clearAllSessions()
            startNewSession()
        }
    }

    fun getSavedCustomDebugToken(): String =
        getSavedCustomAppCheckDebugToken(getApplication())

    fun generateAndActivatePhoneDebugToken(): String {
        val (token, status) = generateOrActivatePhoneDebugToken(getApplication())
        lastNonThrottleAppCheckError = null
        _uiState.update {
            it.copy(
                health = it.health.copy(
                    providerLabel = status.providerModeLabel,
                    firebaseProjectId = status.firebaseProjectId,
                    appCheckVerified = null,
                    detailMessage = "تم توليد وتفعيل رمز Debug لهذا الهاتف. انسخه وأضفه مرة واحدة في لوحة Firebase App Check (Manage debug tokens) ثم اضغط «فحص الآن».",
                    technicalErrorDetail = status.lastInitError,
                ),
            )
        }
        return token
    }

    fun applyCustomAppCheckDebugToken(token: String) {
        val status = updateCustomAppCheckDebugToken(getApplication(), token)
        lastNonThrottleAppCheckError = null
        _uiState.update {
            it.copy(
                health = it.health.copy(
                    providerLabel = status.providerModeLabel,
                    firebaseProjectId = status.firebaseProjectId,
                    appCheckVerified = null,
                    technicalErrorDetail = status.lastInitError,
                ),
            )
        }
        activeHealthJob?.cancel()
        activeHealthJob = null
        checkConnectionHealth(isExplicitRetry = true)
    }

    fun clearCustomAppCheckDebugToken() {
        val status = updateCustomAppCheckDebugToken(getApplication(), null)
        lastNonThrottleAppCheckError = null
        _uiState.update {
            it.copy(
                health = it.health.copy(
                    providerLabel = status.providerModeLabel,
                    firebaseProjectId = status.firebaseProjectId,
                    appCheckVerified = null,
                    technicalErrorDetail = status.lastInitError,
                ),
            )
        }
        activeHealthJob?.cancel()
        activeHealthJob = null
        checkConnectionHealth(isExplicitRetry = true)
    }

    fun buildDiagnosticClipboardReport(): String =
        ProAiConnectionDiagnostics.buildClipboardReport(
            health = _uiState.value.health,
            runtimeStatus = appCheckRuntimeStatus,
        )

    fun checkConnectionHealth(isExplicitRetry: Boolean = false) {
        if (!com.example.AppFeatures.isProAiEnabled) return
        if (activeHealthJob?.isActive == true) return
        activeHealthJob = viewModelScope.launch {
            val previousHealth = _uiState.value.health
            // Clear stale in-memory Firebase RetryManager lockout ("Too many attempts.") on explicit manual retry
            val runtime = if (
                isExplicitRetry &&
                (previousHealth.failureStage == ConnectionFailureStage.APP_CHECK ||
                    previousHealth.technicalErrorDetail?.contains("Too many attempts", ignoreCase = true) == true)
            ) {
                resetAppCheckProviderForRetry(getApplication())
            } else {
                appCheckRuntimeStatus
            }
            val vpnActive = ProAiConnectionDiagnostics.detectVpnActive(getApplication())
            val primaryTier = _uiState.value.modelTier

            if (!isNetworkAvailable()) {
                _uiState.update {
                    it.copy(
                        health = it.health.copy(
                            status = ConnectionStatus.OFFLINE,
                            failureStage = ConnectionFailureStage.NETWORK,
                            pingMs = null,
                            providerLabel = runtime.providerModeLabel,
                            firebaseProjectId = runtime.firebaseProjectId,
                            vpnActive = vpnActive,
                            appCheckVerified = null,
                            detailMessage = "لا يوجد اتصال بالإنترنت حالياً على الجهاز.",
                            technicalErrorDetail = "Stage: NETWORK\nProvider: ${runtime.providerModeLabel}\nNetwork: Offline (No active internet transport)",
                        ),
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    health = it.health.copy(
                        status = ConnectionStatus.CHECKING,
                        failureStage = ConnectionFailureStage.NONE,
                        providerLabel = runtime.providerModeLabel,
                        firebaseProjectId = runtime.firebaseProjectId,
                        vpnActive = vpnActive,
                        detailMessage = "جارٍ التحقق من مصادقة App Check (${runtime.providerModeLabel})...",
                        technicalErrorDetail = null,
                    ),
                )
            }

            // Stage 2: Explicit App Check token probe to isolate attestation issues before model ping
            try {
                withTimeout(APP_CHECK_PROBE_TIMEOUT_MS) {
                    probeAppCheckToken(forceRefresh = false)
                }
                lastNonThrottleAppCheckError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "App Check token probe failed", e)
                if (!ProAiConnectionDiagnostics.isAppCheckThrottleError(e)) {
                    lastNonThrottleAppCheckError = "${e.javaClass.simpleName}: ${e.localizedMessage ?: e.message ?: "Unknown"}"
                }
                val report = ProAiConnectionDiagnostics.classifyException(
                    error = e,
                    stageHint = ConnectionFailureStage.APP_CHECK,
                    providerName = runtime.providerModeLabel,
                    modelId = primaryTier.modelId,
                    vpnActive = vpnActive,
                    projectId = runtime.firebaseProjectId,
                    previousRootError = lastNonThrottleAppCheckError,
                )
                _uiState.update {
                    it.copy(
                        health = it.health.copy(
                            status = ConnectionStatus.ERROR,
                            failureStage = report.stage,
                            pingMs = null,
                            providerLabel = runtime.providerModeLabel,
                            firebaseProjectId = runtime.firebaseProjectId,
                            vpnActive = vpnActive,
                            appCheckVerified = false,
                            detailMessage = report.userMessage,
                            technicalErrorDetail = report.technicalDetails,
                        ),
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    health = it.health.copy(
                        status = ConnectionStatus.CHECKING,
                        appCheckVerified = true,
                        detailMessage = "تم التحقق من App Check — جارٍ اختبار سرعة ${primaryTier.badgeLabel}...",
                    ),
                )
            }

            // Stage 3: Gemini AI Logic health ping with explicit thinkingConfig and failover
            val startedAt = SystemClock.elapsedRealtime()
            val primaryPingModel = if (primaryTier == AiModelTier.ADVANCED_FLASH) {
                fallbackHealthPingModel
            } else {
                healthPingModel
            }
            try {
                var testedTier = primaryTier
                val response = try {
                    withTimeout(HEALTH_PING_TIMEOUT_MS) {
                        primaryPingModel.generateContent("Reply with OK")
                    }
                } catch (primaryErr: Exception) {
                    if (primaryErr is CancellationException) throw primaryErr
                    if (isModelFallbackCandidate(primaryErr)) {
                        testedTier = if (primaryTier == AiModelTier.FAST_LITE) {
                            AiModelTier.ADVANCED_FLASH
                        } else {
                            AiModelTier.FAST_LITE
                        }
                        val secondaryModel = if (testedTier == AiModelTier.ADVANCED_FLASH) {
                            fallbackHealthPingModel
                        } else {
                            healthPingModel
                        }
                        withTimeout(HEALTH_PING_TIMEOUT_MS) {
                            secondaryModel.generateContent("Reply with OK")
                        }
                    } else {
                        throw primaryErr
                    }
                }
                val elapsed = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(1L)
                val ok = !response.text.isNullOrBlank()
                if (ok) {
                    val status = if (elapsed <= 2_500L) ConnectionStatus.FAST else ConnectionStatus.SLOW
                    _uiState.update {
                        it.copy(
                            modelTier = testedTier,
                            health = it.health.copy(
                                status = status,
                                failureStage = ConnectionFailureStage.NONE,
                                pingMs = elapsed,
                                activeModelLabel = testedTier.badgeLabel,
                                providerLabel = runtime.providerModeLabel,
                                firebaseProjectId = runtime.firebaseProjectId,
                                vpnActive = vpnActive,
                                appCheckVerified = true,
                                detailMessage = if (status == ConnectionStatus.FAST) {
                                    "الاتصال ممتاز وسريع (${elapsed}ms) عبر ${testedTier.badgeLabel}."
                                } else {
                                    "الاتصال يعمل لكن الشبكة بطيئة نسبياً (${elapsed}ms)."
                                },
                                technicalErrorDetail = null,
                            ),
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            health = it.health.copy(
                                status = ConnectionStatus.ERROR,
                                failureStage = ConnectionFailureStage.GEMINI_API,
                                pingMs = elapsed,
                                detailMessage = "استجاب الخادم برد فارغ.",
                                technicalErrorDetail = "Stage: GEMINI_API\nProvider: ${runtime.providerModeLabel}\nModel: ${testedTier.modelId}\nMessage: Empty response text returned from health ping.",
                            ),
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Connection health probe timed out", e)
                val report = ProAiConnectionDiagnostics.classifyException(
                    error = e,
                    stageHint = ConnectionFailureStage.NETWORK,
                    providerName = runtime.providerModeLabel,
                    modelId = primaryTier.modelId,
                    vpnActive = vpnActive,
                    projectId = runtime.firebaseProjectId,
                )
                _uiState.update {
                    it.copy(
                        health = it.health.copy(
                            status = ConnectionStatus.ERROR,
                            failureStage = report.stage,
                            pingMs = null,
                            detailMessage = "انتهت مهلة الفحص (15 ثانية). تحقق من استقرار الإنترنت.",
                            technicalErrorDetail = report.technicalDetails,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Connection health probe failed", e)
                val report = ProAiConnectionDiagnostics.classifyException(
                    error = e,
                    stageHint = ConnectionFailureStage.GEMINI_API,
                    providerName = runtime.providerModeLabel,
                    modelId = primaryTier.modelId,
                    vpnActive = vpnActive,
                    projectId = runtime.firebaseProjectId,
                )
                _uiState.update {
                    it.copy(
                        health = it.health.copy(
                            status = ConnectionStatus.ERROR,
                            failureStage = report.stage,
                            pingMs = null,
                            appCheckVerified = if (report.stage == ConnectionFailureStage.APP_CHECK) false else it.health.appCheckVerified,
                            detailMessage = report.userMessage,
                            technicalErrorDetail = report.technicalDetails,
                        ),
                    )
                }
            }
        }
    }

    fun cancelGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null

        val stateSnapshot = _uiState.value
        val lastStreaming = stateSnapshot.messages.lastOrNull()?.takeIf { it.isStreaming }
        val finalizedLast = lastStreaming?.takeIf { it.text.isNotBlank() || it.generatedProject != null }
            ?.copy(isStreaming = false, activeWritingFile = null)

        _uiState.update { state ->
            val updatedMessages = state.messages
                .filterNot { it.isStreaming && it.text.isBlank() && it.generatedProject == null }
                .map { if (it.isStreaming) it.copy(isStreaming = false, activeWritingFile = null) else it }
            state.copy(
                messages = updatedMessages,
                isGenerating = false,
                statusBannerText = null,
            )
        }

        if (finalizedLast != null && stateSnapshot.activeSessionId != null) {
            val sessionId = stateSnapshot.activeSessionId
            val title = stateSnapshot.activeSessionTitle ?: "محادثة PHP"
            val mode = stateSnapshot.mode
            viewModelScope.launch {
                chatRepository.saveMessage(sessionId, title, mode, finalizedLast)
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun retryLastPrompt() {
        val prompt = _uiState.value.lastFailedPrompt ?: return
        if (_uiState.value.isGenerating) return
        val lastIsSameUserPrompt = _uiState.value.messages.lastOrNull()?.let {
            it.role == ChatRole.USER && it.text == prompt
        } == true
        if (lastIsSameUserPrompt) {
            _uiState.update { it.copy(messages = it.messages.dropLast(1)) }
        }
        sendMessage(prompt)
    }

    fun updateCodeContext(context: ProAiCodeContext?) {
        _uiState.update { state ->
            if (state.codeContext == context) state else state.copy(codeContext = context)
        }
    }

    fun toggleIncludeCodeContext() {
        _uiState.update { it.copy(includeCodeContext = !it.includeCodeContext) }
    }

    fun attachFileFromUri(
        uri: Uri,
        kindHint: ProAiAttachmentKind? = null,
        onResult: ((String) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingAttachment = true) }
            val result = withContext(Dispatchers.IO) {
                ProAiAttachmentProcessor.loadFromUri(getApplication(), uri, kindHint)
            }
            result.onSuccess { attachment ->
                _uiState.update { state ->
                    state.copy(
                        pendingAttachments = (state.pendingAttachments + attachment).takeLast(5),
                        isProcessingAttachment = false,
                    )
                }
                onResult?.invoke("تم إرفاق ${attachment.displayName}")
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        isProcessingAttachment = false,
                        errorMessage = err.localizedMessage ?: "تعذر قراءة الملف المرفق.",
                    )
                }
            }
        }
    }

    fun removePendingAttachment(attachmentId: String) {
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.id == attachmentId })
        }
    }

    fun clearPendingAttachments() {
        _uiState.update { it.copy(pendingAttachments = emptyList()) }
    }

    fun sendFixForError(errorItem: ProAiStructuredErrorItem) {
        val fixPrompt = errorItem.quickFixPrompt ?: return
        if (_uiState.value.isGenerating) return
        selectMode(AiChatMode.QUICK_CHAT)
        sendMessage(fixPrompt)
    }

    fun confirmBuildProject(ideaPrompt: String) {
        val cleanIdea = ideaPrompt.trim()
        if (cleanIdea.isEmpty() || _uiState.value.isGenerating) return
        if (_uiState.value.mode != AiChatMode.PROJECT_BUILDER) {
            _uiState.update { it.copy(mode = AiChatMode.PROJECT_BUILDER) }
        }
        sendMessage("أنشئ لي المشروع التالي الآن: $cleanIdea", forceProjectBuild = true)
    }

    fun sendMessage(rawPrompt: String, forceProjectBuild: Boolean = false) {
        if (!com.example.AppFeatures.isProAiEnabled) return
        val currentState = _uiState.value
        val attachmentsSnapshot = currentState.pendingAttachments
        val prompt = rawPrompt.trim().ifEmpty {
            if (attachmentsSnapshot.isNotEmpty()) {
                "حلّل الملفات والوسائط المرفقة وساعدني في فهمها أو تحويلها لمشروع PHP احترافي."
            } else {
                ""
            }
        }
        if (prompt.isEmpty() || currentState.isGenerating) return

        if (!isNetworkAvailable()) {
            _uiState.update {
                it.copy(
                    errorMessage = "لا يوجد اتصال بالإنترنت. يرجى تفعيل الشبكة ثم المحاولة مجدداً.",
                    lastFailedPrompt = prompt,
                    health = it.health.copy(
                        status = ConnectionStatus.OFFLINE,
                        detailMessage = "الجهاز غير متصل بالإنترنت.",
                    ),
                )
            }
            return
        }

        val mode = currentState.mode
        val hasExistingProject = currentState.messages.any { it.generatedProject != null }
        val classification = AiIntentClassifier.classify(
            rawPrompt = prompt,
            selectedMode = mode,
            hasExistingProjectInSession = hasExistingProject,
            forceProjectBuild = forceProjectBuild,
        )

        val sessionId = currentState.activeSessionId ?: UUID.randomUUID().toString()
        val sessionTitle = currentState.activeSessionTitle ?: prompt.take(48)

        val attachmentLabels = attachmentsSnapshot.map { att ->
            if (att.mediaSummary.isNotBlank()) "${att.displayName} (${att.mediaSummary})" else att.displayName
        }

        val userMsg = AiChatMessage(
            role = ChatRole.USER,
            text = prompt,
            attachmentsSummary = attachmentLabels,
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val assistantPlaceholder = AiChatMessage(
            id = assistantMsgId,
            role = ChatRole.ASSISTANT,
            text = "",
            isStreaming = true,
            modelUsed = currentState.modelTier.shortLabel,
            turnIntent = classification.intent,
            suggestedBuildPrompt = if (classification.suggestBuildConfirmation) prompt else null,
        )

        val liveStatusLabel = when (classification.intent) {
            AiTurnIntent.CHAT -> "جارٍ التحليل والرد عبر ${currentState.modelTier.badgeLabel}..."
            AiTurnIntent.NEW_PROJECT_BUILD -> "جارٍ بناء المشروع عبر ${currentState.modelTier.badgeLabel}..."
            AiTurnIntent.PROJECT_EDIT -> "جارٍ تعديل المشروع عبر ${currentState.modelTier.badgeLabel}..."
        }

        val codeContextSnapshot = if (currentState.includeCodeContext) currentState.codeContext else null

        _uiState.update {
            it.copy(
                activeSessionId = sessionId,
                activeSessionTitle = sessionTitle,
                messages = it.messages + userMsg + assistantPlaceholder,
                isGenerating = true,
                statusBannerText = liveStatusLabel,
                errorMessage = null,
                lastFailedPrompt = null,
                pendingAttachments = emptyList(),
            )
        }

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            chatRepository.saveMessage(sessionId, sessionTitle, mode, userMsg)
            executeStreamedTurn(
                sessionId = sessionId,
                sessionTitle = sessionTitle,
                mode = mode,
                classification = classification,
                initialTier = currentState.modelTier,
                prompt = prompt,
                attachments = attachmentsSnapshot,
                codeContext = codeContextSnapshot,
                userMsgId = userMsg.id,
                assistantMsgId = assistantMsgId,
            )
        }
    }

    private suspend fun executeStreamedTurn(
        sessionId: String,
        sessionTitle: String,
        mode: AiChatMode,
        classification: IntentClassification,
        initialTier: AiModelTier,
        prompt: String,
        attachments: List<ProAiAttachment>,
        codeContext: ProAiCodeContext?,
        userMsgId: String,
        assistantMsgId: String,
    ) {
        val turnIntent = classification.intent
        val shouldBuildProject = turnIntent != AiTurnIntent.CHAT
        val effectiveMode = if (shouldBuildProject) AiChatMode.PROJECT_BUILDER else AiChatMode.QUICK_CHAT
        val suggestedBuildPrompt = if (classification.suggestBuildConfirmation) prompt else null

        var activeTier = initialTier
        var didFallback = false
        var effectivePrompt = prompt
        var attempt = 0

        while (attempt < 2) {
            attempt++
            val startedAt = SystemClock.elapsedRealtime()
            var firstTokenMs: Long? = null
            val accumulated = StringBuilder()

            try {
                val model = resolveModel(effectiveMode, activeTier)
                // Always start a clean stateless chat from the intent-tailored sanitized history snapshot
                val chat = createTurnChat(
                    model = model,
                    targetIntent = turnIntent,
                    excludeMessageIds = setOf(userMsgId, assistantMsgId),
                )
                val firstTokenTimeoutMs = if (attempt == 1) FIRST_TOKEN_FALLBACK_MS else INFERENCE_IDLE_TIMEOUT_MS

                val multimodalTurn = content("user") {
                    attachments.forEach { att ->
                        when (att.kind) {
                            ProAiAttachmentKind.IMAGE -> {
                                att.imageBitmap?.let { bmp -> image(bmp) }
                                text("[Attached Image: ${att.displayName} (${att.mediaSummary})]")
                            }
                            ProAiAttachmentKind.VIDEO -> {
                                val bytes = att.inlineBytes
                                if (bytes != null && bytes.isNotEmpty()) {
                                    inlineData(bytes, att.mimeType.ifBlank { "video/mp4" })
                                } else {
                                    att.imageBitmap?.let { bmp -> image(bmp) }
                                }
                                text("[Attached Video: ${att.displayName} (${att.mediaSummary})]")
                            }
                            ProAiAttachmentKind.ZIP, ProAiAttachmentKind.TEXT_CODE -> {
                                val body = att.extractedText.orEmpty()
                                if (body.isNotBlank()) {
                                    text("[Attached ${att.kind.label}: ${att.displayName}]\n$body")
                                }
                            }
                        }
                    }

                    if (codeContext != null && !codeContext.activeFilePath.isNullOrBlank()) {
                        val contextSnippet = buildString {
                            appendLine("[Current IDE Workspace Context]")
                            appendLine("Project: ${codeContext.projectName}")
                            appendLine("Active File: ${codeContext.activeFilePath}")
                            if (codeContext.diagnostics.isNotEmpty()) {
                                appendLine("Active Diagnostics:")
                                codeContext.diagnostics.take(6).forEach { d ->
                                    appendLine("- Line ${d.line} [${d.severity}]: ${d.message}")
                                }
                            }
                            if (codeContext.activeFileContent.isNotBlank()) {
                                appendLine("Code Snapshot:")
                                appendLine(codeContext.activeFileContent.take(4500))
                            }
                        }
                        text(contextSnippet)
                    }

                    text(effectivePrompt)
                }

                withTimeout(TOTAL_GENERATION_TIMEOUT_MS) {
                    coroutineScope {
                        val channel = chat.sendMessageStream(multimodalTurn).produceIn(this)
                        while (true) {
                            val chunkTimeout = if (firstTokenMs == null) firstTokenTimeoutMs else INFERENCE_IDLE_TIMEOUT_MS
                            val result = withTimeout(chunkTimeout) {
                                channel.receiveCatching()
                            }
                            if (result.isClosed) {
                                result.exceptionOrNull()?.let { throw it }
                                break
                            }
                            val part = result.getOrThrow().text.orEmpty()
                            if (part.isNotEmpty()) {
                                if (firstTokenMs == null) {
                                    val ttft = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(1L)
                                    firstTokenMs = ttft
                                    _uiState.update { state ->
                                        state.copy(
                                            statusBannerText = if (didFallback) {
                                                "تم التحويل التلقائي إلى Flash-Lite السريع (${ttft}ms)"
                                            } else {
                                                null
                                            },
                                            health = state.health.copy(
                                                status = if (ttft <= 2_500L) ConnectionStatus.FAST else ConnectionStatus.SLOW,
                                                lastTtftMs = ttft,
                                                pingMs = ttft,
                                                activeModelLabel = activeTier.badgeLabel,
                                                detailMessage = "أول استجابة خلال ${ttft}ms عبر ${activeTier.badgeLabel}",
                                            ),
                                        )
                                    }
                                }

                                accumulated.append(part)
                                val rawSoFar = accumulated.toString()

                                if (shouldBuildProject) {
                                    val parsed = AiStreamingProjectParser.parse(
                                        rawStream = rawSoFar,
                                        isComplete = false,
                                        allowMarkdownFallback = false,
                                    )
                                    _uiState.update { state ->
                                        state.copy(
                                            messages = state.messages.map { msg ->
                                                if (msg.id == assistantMsgId) {
                                                    msg.copy(
                                                        text = parsed.replyText,
                                                        generatedProject = parsed.project,
                                                        activeWritingFile = parsed.activeWritingFile,
                                                        modelUsed = activeTier.shortLabel,
                                                        didFallback = didFallback,
                                                        turnIntent = turnIntent,
                                                    )
                                                } else {
                                                    msg
                                                }
                                            },
                                        )
                                    }
                                } else {
                                    _uiState.update { state ->
                                        state.copy(
                                            messages = state.messages.map { msg ->
                                                if (msg.id == assistantMsgId) {
                                                    msg.copy(
                                                        text = rawSoFar,
                                                        modelUsed = activeTier.shortLabel,
                                                        didFallback = didFallback,
                                                        turnIntent = turnIntent,
                                                        suggestedBuildPrompt = suggestedBuildPrompt,
                                                    )
                                                } else {
                                                    msg
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val totalMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(1L)
                val finalRaw = accumulated.toString().trim()

                if (finalRaw.isBlank()) {
                    throw IllegalStateException("أعاد النموذج استجابة فارغة.")
                }

                val finalMessage = if (shouldBuildProject) {
                    val parsed = AiStreamingProjectParser.parse(
                        rawStream = finalRaw,
                        isComplete = true,
                        allowMarkdownFallback = true,
                    )
                    AiChatMessage(
                        id = assistantMsgId,
                        role = ChatRole.ASSISTANT,
                        text = parsed.replyText,
                        generatedProject = parsed.project,
                        isStreaming = false,
                        activeWritingFile = null,
                        modelUsed = activeTier.shortLabel,
                        latencyMs = totalMs,
                        didFallback = didFallback,
                        turnIntent = if (parsed.project != null) turnIntent else AiTurnIntent.CHAT,
                    )
                } else {
                    AiChatMessage(
                        id = assistantMsgId,
                        role = ChatRole.ASSISTANT,
                        text = finalRaw,
                        generatedProject = null,
                        isStreaming = false,
                        activeWritingFile = null,
                        modelUsed = activeTier.shortLabel,
                        latencyMs = totalMs,
                        didFallback = didFallback,
                        turnIntent = AiTurnIntent.CHAT,
                        suggestedBuildPrompt = suggestedBuildPrompt,
                    )
                }

                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map { msg ->
                            if (msg.id == assistantMsgId) finalMessage else msg
                        },
                        isGenerating = false,
                        statusBannerText = null,
                        errorMessage = null,
                        lastFailedPrompt = null,
                        health = state.health.copy(
                            status = if ((firstTokenMs ?: totalMs) <= 2_500L) ConnectionStatus.FAST else ConnectionStatus.SLOW,
                            lastTtftMs = firstTokenMs ?: totalMs,
                            lastTotalMs = totalMs,
                            activeModelLabel = activeTier.badgeLabel,
                            detailMessage = "تم التوليد في ${formatLatency(totalMs)} عبر ${activeTier.badgeLabel}",
                        ),
                    )
                }

                chatRepository.saveMessage(sessionId, sessionTitle, mode, finalMessage)
                return
            } catch (e: TimeoutCancellationException) {
                val canAutoFallback = attempt == 1 && accumulated.isEmpty()
                if (canAutoFallback) {
                    Log.w(TAG, "First token delayed >${FIRST_TOKEN_FALLBACK_MS}ms on ${activeTier.modelId}; auto-falling back to fast lite lane.")
                    activeTier = AiModelTier.FAST_LITE
                    didFallback = true
                    effectivePrompt = if (shouldBuildProject) {
                        "$prompt\n(اجعل المشروع خفيفاً وسريعاً في ملف واحد أو ملفين كحد أقصى باستخدام التنسيق المحدد)"
                    } else {
                        prompt
                    }
                    _uiState.update { state ->
                        state.copy(
                            modelTier = AiModelTier.FAST_LITE,
                            statusBannerText = "تأخرت الاستجابة — تم التحويل تلقائياً إلى Gemini 3.5 Flash-Lite السريع...",
                            health = state.health.copy(
                                status = ConnectionStatus.SLOW,
                                activeModelLabel = AiModelTier.FAST_LITE.badgeLabel,
                                detailMessage = "تم تفعيل المسار السريع تلقائياً لتسريع الاستجابة.",
                            ),
                        )
                    }
                    continue
                }

                Log.e(TAG, "AI generation timed out", e)
                val runtime = appCheckRuntimeStatus
                val vpnActive = ProAiConnectionDiagnostics.detectVpnActive(getApplication())
                val report = ProAiConnectionDiagnostics.classifyException(
                    error = e,
                    stageHint = ConnectionFailureStage.NETWORK,
                    providerName = runtime.providerModeLabel,
                    modelId = activeTier.modelId,
                    vpnActive = vpnActive,
                    projectId = runtime.firebaseProjectId,
                )
                handleTurnFailure(
                    assistantMsgId = assistantMsgId,
                    accumulated = accumulated.toString(),
                    mode = effectiveMode,
                    turnIntent = turnIntent,
                    sessionId = sessionId,
                    sessionTitle = sessionTitle,
                    prompt = prompt,
                    userFacingError = "استغرقت الاستجابة وقتاً أطول من المتوقع. تحقق من سرعة الإنترنت ثم اضغط إعادة.",
                    failureStage = report.stage,
                    technicalErrorDetail = report.technicalDetails,
                    vpnActive = vpnActive,
                )
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt == 1 && accumulated.isEmpty() && isModelFallbackCandidate(e)) {
                    val nextTier = if (activeTier == AiModelTier.ADVANCED_FLASH) {
                        AiModelTier.FAST_LITE
                    } else {
                        AiModelTier.ADVANCED_FLASH
                    }
                    Log.w(TAG, "${activeTier.modelId} failed (${e.message}); falling back to ${nextTier.modelId}.")
                    activeTier = nextTier
                    didFallback = true
                    _uiState.update { state ->
                        state.copy(
                            modelTier = nextTier,
                            statusBannerText = "تم التحويل تلقائياً إلى ${nextTier.badgeLabel}...",
                        )
                    }
                    continue
                }

                Log.e(TAG, "Firebase AI generation failed", e)
                val runtime = appCheckRuntimeStatus
                val vpnActive = ProAiConnectionDiagnostics.detectVpnActive(getApplication())
                if (!ProAiConnectionDiagnostics.isAppCheckThrottleError(e)) {
                    lastNonThrottleAppCheckError = "${e.javaClass.simpleName}: ${e.localizedMessage ?: e.message ?: "Unknown"}"
                }
                val report = ProAiConnectionDiagnostics.classifyException(
                    error = e,
                    stageHint = ConnectionFailureStage.GEMINI_API,
                    providerName = runtime.providerModeLabel,
                    modelId = activeTier.modelId,
                    vpnActive = vpnActive,
                    projectId = runtime.firebaseProjectId,
                    previousRootError = lastNonThrottleAppCheckError,
                )
                handleTurnFailure(
                    assistantMsgId = assistantMsgId,
                    accumulated = accumulated.toString(),
                    mode = effectiveMode,
                    turnIntent = turnIntent,
                    sessionId = sessionId,
                    sessionTitle = sessionTitle,
                    prompt = prompt,
                    userFacingError = report.userMessage,
                    failureStage = report.stage,
                    technicalErrorDetail = report.technicalDetails,
                    vpnActive = vpnActive,
                )
                return
            }
        }
    }

    private suspend fun handleTurnFailure(
        assistantMsgId: String,
        accumulated: String,
        mode: AiChatMode,
        turnIntent: AiTurnIntent,
        sessionId: String,
        sessionTitle: String,
        prompt: String,
        userFacingError: String,
        failureStage: ConnectionFailureStage = ConnectionFailureStage.GEMINI_API,
        technicalErrorDetail: String? = null,
        vpnActive: Boolean = false,
    ) {
        val partialClean = accumulated.trim()
        val preservedMsg = if (partialClean.isNotEmpty()) {
            if (turnIntent != AiTurnIntent.CHAT) {
                val parsed = AiStreamingProjectParser.parse(
                    rawStream = partialClean,
                    isComplete = true,
                    allowMarkdownFallback = false,
                )
                AiChatMessage(
                    id = assistantMsgId,
                    role = ChatRole.ASSISTANT,
                    text = parsed.replyText,
                    generatedProject = parsed.project,
                    isStreaming = false,
                    turnIntent = if (parsed.project != null) turnIntent else AiTurnIntent.CHAT,
                )
            } else {
                AiChatMessage(
                    id = assistantMsgId,
                    role = ChatRole.ASSISTANT,
                    text = partialClean,
                    isStreaming = false,
                    turnIntent = AiTurnIntent.CHAT,
                )
            }
        } else {
            null
        }

        val runtime = appCheckRuntimeStatus
        _uiState.update { state ->
            val nextMessages = if (preservedMsg != null) {
                state.messages.map { if (it.id == assistantMsgId) preservedMsg else it }
            } else {
                state.messages.filterNot { it.id == assistantMsgId }
            }
            state.copy(
                messages = nextMessages,
                isGenerating = false,
                statusBannerText = null,
                errorMessage = userFacingError,
                lastFailedPrompt = prompt,
                health = state.health.copy(
                    status = ConnectionStatus.ERROR,
                    failureStage = failureStage,
                    providerLabel = runtime.providerModeLabel,
                    firebaseProjectId = runtime.firebaseProjectId,
                    vpnActive = vpnActive,
                    appCheckVerified = if (failureStage == ConnectionFailureStage.APP_CHECK) false else state.health.appCheckVerified,
                    detailMessage = userFacingError,
                    technicalErrorDetail = technicalErrorDetail,
                ),
            )
        }

        if (preservedMsg != null) {
            chatRepository.saveMessage(sessionId, sessionTitle, mode, preservedMsg)
        }
    }

    private fun resolveModel(mode: AiChatMode, tier: AiModelTier): GenerativeModel {
        return when (mode) {
            AiChatMode.PROJECT_BUILDER -> when (tier) {
                AiModelTier.FAST_LITE -> fastBuilderModel
                AiModelTier.ADVANCED_FLASH -> advancedBuilderModel
            }
            AiChatMode.QUICK_CHAT -> when (tier) {
                AiModelTier.FAST_LITE -> fastChatModel
                AiModelTier.ADVANCED_FLASH -> advancedChatModel
            }
        }
    }

    private fun createTurnChat(
        model: GenerativeModel,
        targetIntent: AiTurnIntent,
        excludeMessageIds: Set<String>,
    ): Chat {
        val turns = AiChatHistoryBuilder.buildTurns(
            messages = _uiState.value.messages,
            targetIntent = targetIntent,
            excludeMessageIds = excludeMessageIds,
        )
        val history = turns.map { turn ->
            content(turn.role) { text(turn.text) }
        }
        return model.startChat(history = history)
    }

    private fun isModelFallbackCandidate(e: Exception): Boolean {
        val lower = e.localizedMessage?.lowercase().orEmpty()
        if (lower.contains("403") || lower.contains("app check") || lower.contains("attestation")) {
            return false
        }
        return lower.contains("404") ||
            lower.contains("not found") ||
            lower.contains("503") ||
            lower.contains("unavailable") ||
            lower.contains("overloaded") ||
            lower.contains("internal") ||
            lower.contains("thinking")
    }

    private fun formatCloudError(e: Exception): String {
        val raw = e.localizedMessage?.trim().orEmpty()
        val lower = raw.lowercase()
        return when {
            lower.contains("403") || lower.contains("app check") || lower.contains("attestation") ->
                "تعذر التحقق من اتصال السحابة (App Check). تأكد من توفر خدمات Google Play واتصال الإنترنت ثم أعد المحاولة."
            lower.contains("429") || lower.contains("quota") || lower.contains("resource_exhausted") ->
                "تم تجاوز حد الطلبات السحابي مؤقتاً. انتظر لحظات ثم أعد المحاولة."
            lower.contains("unable to resolve host") || lower.contains("network") || lower.contains("timeout") ->
                "تعذر الاتصال بالخادم السحابي. تحقق من اتصال الإنترنت ثم أعد المحاولة."
            raw.isNotBlank() -> raw
            else -> "تعذر الاتصال بـ Gemini AI. تأكد من الاتصال بالإنترنت."
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        fun formatLatency(ms: Long): String {
            return if (ms < 1_000L) "${ms}ms" else String.format("%.1fs", ms / 1000.0)
        }
    }
}
