package com.example.ai

import android.util.Log
import com.example.AppFeatures
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.EditorDiagnostic
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "EditorAiQuickFix"
private const val QUICK_FIX_MODEL = "gemini-3.8-flash"
private const val QUICK_FIX_TIMEOUT_MS = 45_000L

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
 * One-tap AI code error fixer using Firebase AI Logic (`gemini-3.8-flash`)
 * with strict JSON `responseSchema` via `Schema.obj(...)`.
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

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = QUICK_FIX_MODEL,
            generationConfig = generationConfig {
                temperature = 0.15f
                responseMimeType = "application/json"
                responseSchema = fixSchema
            },
        )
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
            val response = withTimeout(QUICK_FIX_TIMEOUT_MS) {
                model.generateContent(prompt)
            }
            val rawJson = response.text?.trim()
                ?: return Result.failure(IllegalStateException("أعاد نموذج الذكاء الاصطناعي استجابة فارغة."))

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
            Log.e(TAG, "AI quick-fix timed out after ${QUICK_FIX_TIMEOUT_MS}ms", e)
            Result.failure(
                IllegalStateException("انتهت مهلة الاتصال بالذكاء الاصطناعي (45 ثانية). تحقق من الإنترنت وأعد المحاولة."),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI quick-fix failed", e)
            val detail = e.localizedMessage?.take(180) ?: "تعذر الاتصال بخدمة الذكاء الاصطناعي."
            Result.failure(IllegalStateException(detail, e))
        }
    }
}
