package com.example.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ConnectionFailureStage(val arabicLabel: String) {
    NONE("متصل"),
    NETWORK("الشبكة / VPN"),
    APP_CHECK("مصادقة App Check"),
    GEMINI_API("خدمة Gemini السحابية"),
}

data class CloudDiagnosticReport(
    val stage: ConnectionFailureStage,
    val userMessage: String,
    val technicalDetails: String,
    val isThrottleLockout: Boolean = false,
)

object ProAiConnectionDiagnostics {

    fun detectVpnActive(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    fun isAppCheckThrottleError(error: Throwable): Boolean {
        val combined = "${error.localizedMessage.orEmpty()} ${error.message.orEmpty()} ${error.cause?.message.orEmpty()}"
            .lowercase(Locale.US)
        return combined.contains("too many attempts") || combined.contains("throttled")
    }

    fun classifyException(
        error: Throwable,
        stageHint: ConnectionFailureStage,
        providerName: String,
        modelId: String,
        vpnActive: Boolean,
        projectId: String? = null,
        previousRootError: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): CloudDiagnosticReport {
        val rawMessage = error.localizedMessage?.trim().orEmpty().ifBlank { error.message?.trim().orEmpty() }
        val causeChain = buildCauseChain(error)
        val combinedLower = "$rawMessage $causeChain ${error.javaClass.simpleName}".lowercase(Locale.US)
        val isThrottle = isAppCheckThrottleError(error)

        val resolvedStage = when {
            isThrottle -> ConnectionFailureStage.APP_CHECK
            stageHint == ConnectionFailureStage.APP_CHECK -> ConnectionFailureStage.APP_CHECK
            combinedLower.contains("app check") ||
                combinedLower.contains("appcheck") ||
                combinedLower.contains("recaptcha") ||
                combinedLower.contains("attestation") ||
                combinedLower.contains("403") ||
                combinedLower.contains("forbidden") ||
                combinedLower.contains("play integrity") -> ConnectionFailureStage.APP_CHECK
            combinedLower.contains("unable to resolve host") ||
                combinedLower.contains("unknownhost") ||
                combinedLower.contains("connectexception") ||
                combinedLower.contains("sslhandshake") ||
                combinedLower.contains("sockettimeout") ||
                combinedLower.contains("timeout") ||
                combinedLower.contains("network") -> ConnectionFailureStage.NETWORK
            else -> if (stageHint == ConnectionFailureStage.NONE) ConnectionFailureStage.GEMINI_API else stageHint
        }

        val isDebugProvider = providerName.contains("Debug", ignoreCase = true)

        val userMessage = when (resolvedStage) {
            ConnectionFailureStage.APP_CHECK -> {
                when {
                    isThrottle && !isDebugProvider ->
                        "أوقف Firebase App Check المحاولات مؤقتاً (Too many attempts) بعد رفض مصادقة reCAPTCHA على نسخة app-debug.apk المثبتة يدوياً. افتح «إعدادات الاتصال» لتوليد رمز Debug لهذا الهاتف وإضافته لمرة واحدة في لوحة Firebase."
                    isThrottle && isDebugProvider ->
                        "رمز Debug الحالي غير مسجّل بعد في لوحة Firebase App Check (أو تم إيقاف المحاولات مؤقتاً). انسخ الرمز من «إعدادات الاتصال» وأضفه في Manage debug tokens بلوحة Firebase ثم اضغط «فحص الآن»."
                    isDebugProvider ->
                        "تم رفض رمز App Check Debug الحالي من Firebase. افتح «إعدادات الاتصال»، انسخ رمز Debug وأضفه في لوحة Firebase (App Check → Manage debug tokens) ثم أعد الفحص."
                    vpnActive ->
                        "تعذر التحقق من اتصال السحابة (App Check). تم رصد VPN نشط قد يمنع مصادقة reCAPTCHA؛ جرّب إيقاف الـ VPN مؤقتاً أو استخدم رمز Debug من «إعدادات الاتصال»."
                    else ->
                        "رفضت سحابة Firebase مصادقة App Check على نسخة app-debug.apk المثبتة يدوياً. افتح «إعدادات الاتصال» لتوليد رمز Debug لهذا الهاتف وإضافته لمرة واحدة في لوحة Firebase (بدون أي مفتاح API)."
                }
            }
            ConnectionFailureStage.NETWORK -> {
                if (vpnActive) {
                    "تعذر الوصول إلى خوادم السحابة (قد يكون VPN النشط يحجب الاتصال). جرّب تبديل الشبكة أو إيقاف VPN مؤقتاً ثم أعد الفحص."
                } else {
                    "تعذر الاتصال بالخادم السحابي. تحقق من استقرار الإنترنت ثم أعد المحاولة."
                }
            }
            ConnectionFailureStage.GEMINI_API -> {
                when {
                    combinedLower.contains("429") || combinedLower.contains("quota") || combinedLower.contains("resource_exhausted") ->
                        "تم تجاوز حد الطلبات السحابي مؤقتاً (429). انتظر لحظات أو بدّل المحرك من «إعدادات الاتصال»."
                    combinedLower.contains("503") || combinedLower.contains("overloaded") || combinedLower.contains("unavailable") ->
                        "خدمة Gemini مزدحمة مؤقتاً (503). جرّب التبديل إلى Flash-Lite أو إعادة الفحص."
                    combinedLower.contains("400") || combinedLower.contains("invalid argument") ->
                        "رفض الخادم صيغة الطلب (400). راجع التفاصيل التقنية بالأسفل."
                    else ->
                        "تعذر إتمام الطلب عبر خدمة Gemini السحابية. راجع التفاصيل التقنية بالأسفل وأعد المحاولة."
                }
            }
            ConnectionFailureStage.NONE -> "تعذر الاتصال بـ ProAi."
        }

        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(nowMillis))
        val technicalDetails = buildString {
            appendLine("Stage: ${resolvedStage.name}")
            appendLine("Provider: $providerName")
            if (!projectId.isNullOrBlank()) {
                appendLine("Project: $projectId")
            }
            appendLine("Model: $modelId")
            appendLine("VPN: ${if (vpnActive) "Active" else "Inactive"} | Time: $timestamp")
            appendLine("Exception: ${error.javaClass.simpleName}")
            if (rawMessage.isNotBlank()) {
                appendLine("Message: $rawMessage")
            }
            if (causeChain.isNotBlank()) {
                appendLine("Cause: $causeChain")
            }
            if (isThrottle && !previousRootError.isNullOrBlank()) {
                appendLine("First Root Error: $previousRootError")
            }
        }.trimEnd()

        return CloudDiagnosticReport(
            stage = resolvedStage,
            userMessage = userMessage,
            technicalDetails = technicalDetails,
            isThrottleLockout = isThrottle,
        )
    }

    fun buildClipboardReport(
        health: ConnectionHealthState,
        runtimeStatus: AppCheckRuntimeStatus,
    ): String = buildString {
        appendLine("=== ProAi Connection Diagnostics ===")
        appendLine("Status: ${health.status.name}")
        appendLine("Failure Stage: ${health.failureStage.name}")
        appendLine("Model: ${health.activeModelLabel}")
        appendLine("App Check Provider: ${health.providerLabel}")
        appendLine("Firebase Initialized: ${runtimeStatus.firebaseInitialized}")
        appendLine("Firebase Project: ${health.firebaseProjectId ?: runtimeStatus.firebaseProjectId ?: "unknown"}")
        appendLine("reCAPTCHA Key Present: ${runtimeStatus.hasRecaptchaSiteKey}")
        appendLine("VPN Active: ${health.vpnActive}")
        health.pingMs?.let { appendLine("Ping: ${it}ms") }
        health.detailMessage?.let { appendLine("Summary: $it") }
        runtimeStatus.lastInitError?.let { appendLine("Init Error: $it") }
        if (!health.technicalErrorDetail.isNullOrBlank()) {
            appendLine("--- Technical Details ---")
            appendLine(health.technicalErrorDetail)
        }
    }.trimEnd()

    private fun buildCauseChain(error: Throwable): String {
        val parts = mutableListOf<String>()
        var current = error.cause
        var depth = 0
        while (current != null && depth < 3) {
            val msg = current.localizedMessage?.trim().orEmpty().ifBlank { current.message?.trim().orEmpty() }
            val piece = if (msg.isNotBlank()) "${current.javaClass.simpleName}: $msg" else current.javaClass.simpleName
            parts.add(piece)
            current = current.cause
            depth++
        }
        return parts.joinToString(" -> ")
    }
}
