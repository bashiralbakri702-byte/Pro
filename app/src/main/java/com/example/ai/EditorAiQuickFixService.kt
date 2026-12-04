package com.example.ai

import android.util.Log
import com.example.AppFeatures
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.EditorDiagnostic
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "EditorAiQuickFix"
private const val QUICK_FIX_PRIMARY_MODEL = "gemini-4-hydrogen"
private const val QUICK_FIX_FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val QUICK_FIX_PRIMARY_TIMEOUT_MS = 25_000L
private const val QUICK_FIX_FALLBACK_TIMEOUT_MS = 35_000L

private val QUICK_FIX_TRANSIENT_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val QUICK_FIX_NON_TRANSIENT_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val QUICK_FIX_TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiQuickFixUiState {
    data object Idle : AiQuickFixUiState
    data class Loading(val filePath: String, val diagnosticSummary: String) : AiQuickFixUiState
    data class Ready(
        val filePath: String,
        val explanation: String,
        val originalCode: String,
        val fixedCode: String,
    ) : AiQuickFixUiState
    data class Error(val message: String) : AiQuickFixUiState
}

data class AiCodeFixResult(
    val explanation: String,
    val fixedCode: String,
)

/**
 * One-tap AI code error fixer using Firebase AI Logic (`gemini-4-hydrogen` with `ThinkingLevel.LOW`
 * and automatic failover to `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL`) and strict JSON
 * `responseSchema` via `Schema.obj(...)`.
 */
class EditorAiQuickFixService {

    private val fixSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "explanation" to Schema.string(
                    description = "شرح عربي مختصر وواضح (جملتان كحد أقصى) يوضح سبب الخطأ وكيف تم إصلاحه",
                ),
                "fixedCode" to Schema.string(
                    description = "محتوى الملف الكامل بعد إصلاح الأخطاء مع الحفاظ على باقي الكود والمنطق سليماً",
                ),
            ),
        )
    }

    private fun createFixModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.15f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = fixSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        createFixModel(QUICK_FIX_PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createFixModel(QUICK_FIX_FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val lower = e.message.orEmpty().lowercase()
            if ("app check" in lower || QUICK_FIX_NON_TRANSIENT_STATUS_REGEX.containsMatchIn(lower)) {
                return false
            }
            return QUICK_FIX_TRANSIENT_STATUS_REGEX.containsMatchIn(lower) ||
                QUICK_FIX_TRANSIENT_PHRASES.any { it in lower }
        }
        return false
    }

    private suspend fun streamRawJson(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString().trim()
    }

    suspend fun requestFix(
        filePath: String,
        language: CodeLanguage,
        sourceCode: String,
        diagnostics: List<EditorDiagnostic>,
    ): Result<AiCodeFixResult> {
        if (!AppFeatures.isProAiEnabled) {
            return Result.failure(IllegalStateException("ProAi is disabled in this build."))
        }
        val diagnosticsBlock = if (diagnostics.isEmpty()) {
            "راجع الكود وأصلح أي خطأ نحوي أو منطقي محتمل."
        } else {
            diagnostics.take(8).joinToString("\n") { d ->
                "- سطر ${d.line} [${d.severity.name} / ${d.source}]: ${d.message}"
            }
        }

        val prompt = buildString {
            appendLine("أنت خبير برمجة ${language.name} (PHP 8 / HTML / CSS / JS / SQL).")
            appendLine("المطلوب: إصلاح الأخطاء البرمجية في الملف التالي مع الحفاظ التام على بنية الكود ووظيفته وعدم حذف أي أجزاء سليمة.")
            appendLine("اسم الملف: $filePath")
            appendLine("الأخطاء المكتشفة:")
            appendLine(diagnosticsBlock)
            appendLine()
            appendLine("الكود الحالي:")
            appendLine(sourceCode)
        }

        return try {
            val rawJson = try {
                withTimeout(QUICK_FIX_PRIMARY_TIMEOUT_MS) {
                    streamRawJson(primaryModel, prompt)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary quick-fix model timed out after ${QUICK_FIX_PRIMARY_TIMEOUT_MS}ms; falling back", e)
                withTimeout(QUICK_FIX_FALLBACK_TIMEOUT_MS) {
                    streamRawJson(fallbackModel, prompt)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                Log.w(TAG, "Primary quick-fix model hit transient error; falling back", e)
                withTimeout(QUICK_FIX_FALLBACK_TIMEOUT_MS) {
                    streamRawJson(fallbackModel, prompt)
                }
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("أعاد نموذج الذكاء الاصطناعي استجابة فارغة."))
            }

            val obj = JSONObject(rawJson)
            val explanation = obj.optString("explanation", "تم إصلاح الخطأ النحوي في الكود.").trim()
            val fixedCode = obj.optString("fixedCode", "")
            if (fixedCode.isBlank()) {
                return Result.failure(IllegalStateException("لم يرجع النموذج كوداً مصححاً صالحاً."))
            }
            Result.success(
                AiCodeFixResult(
                    explanation = explanation,
                    fixedCode = fixedCode,
                ),
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI quick-fix timed out after fallback attempt", e)
            Result.failure(
                IllegalStateException("انتهت مهلة الاتصال بالذكاء الاصطناعي. تحقق من الإنترنت وأعد المحاولة."),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI quick-fix failed", e)
            val detail = e.localizedMessage?.take(220) ?: "تعذر الاتصال بخدمة الذكاء الاصطناعي."
            Result.failure(IllegalStateException(detail, e))
        }
    }
}
