package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val META_PREFS_NAME = "app_check_init_meta"
private const val META_HAS_INJECTED_DEBUG_TOKEN = "has_injected_debug_token"
private const val META_CUSTOM_DEBUG_TOKEN = "custom_user_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

internal enum class AppCheckProviderMode {
    DEBUG_PROVIDER,
    RECAPTCHA_PROVIDER,
}

data class AppCheckRuntimeStatus(
    val providerModeLabel: String = "غير مهيّأ",
    val isDebugProvider: Boolean = false,
    val firebaseInitialized: Boolean = false,
    val firebaseProjectId: String? = null,
    val hasRecaptchaSiteKey: Boolean = false,
    val hasCustomDebugToken: Boolean = false,
    val lastInitError: String? = null,
)

data class AppCheckTokenProbeResult(
    val expireTimeMillis: Long,
    val tokenPreviewLength: Int,
)

@Volatile
var appCheckRuntimeStatus: AppCheckRuntimeStatus = AppCheckRuntimeStatus()
    private set

internal fun resolveAppCheckProviderMode(
    isDebugBuild: Boolean,
    intentDebugToken: String?,
    hasPreviouslyInjectedDebugToken: Boolean,
    recaptchaSiteKey: String?,
): AppCheckProviderMode {
    if (!isDebugBuild) return AppCheckProviderMode.RECAPTCHA_PROVIDER
    val hasExplicitDebugToken = !intentDebugToken.isNullOrBlank() || hasPreviouslyInjectedDebugToken
    if (hasExplicitDebugToken) return AppCheckProviderMode.DEBUG_PROVIDER
    return if (!recaptchaSiteKey.isNullOrBlank()) {
        AppCheckProviderMode.RECAPTCHA_PROVIDER
    } else {
        AppCheckProviderMode.DEBUG_PROVIDER
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName,
    )
    if (resId == 0) return null
    return runCatching { context.getString(resId).trim() }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
}

private fun ensureFirebaseInitialized(context: Context): FirebaseApp? {
    if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
    }
    return runCatching { FirebaseApp.getInstance() }.getOrNull()
}

fun getSavedCustomAppCheckDebugToken(context: Context): String {
    val metaPrefs = context.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)
    val custom = metaPrefs.getString(META_CUSTOM_DEBUG_TOKEN, "").orEmpty().trim()
    if (custom.isNotEmpty()) return custom
    val firebaseApp = ensureFirebaseInitialized(context) ?: return ""
    val sdkPrefs = context.getSharedPreferences(
        "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
        Context.MODE_PRIVATE,
    )
    return sdkPrefs.getString(DEBUG_SECRET_KEY, "").orEmpty().trim()
}

/**
 * Configures Firebase App Check before any Compose UI, ViewModel, or Firebase AI Logic call.
 * Must be invoked from MainActivity.onCreate() with the launch Intent so debug tokens are
 * persisted synchronously via commit() before DebugAppCheckProviderFactory initializes.
 *
 * When a debug APK is installed directly on a physical Android device (no injected debug token
 * extra), this falls back to the provisioned RecaptchaAppCheckProviderFactory unless the user
 * activates a registered Firebase App Check debug token from Connection Settings.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val firebaseApp = ensureFirebaseInitialized(context)
        val projectId = firebaseApp?.options?.projectId

        val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()?.takeIf { it.isNotEmpty() }
        val metaPrefs = context.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)
        val savedCustomToken = metaPrefs.getString(META_CUSTOM_DEBUG_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }
        val effectiveDebugToken = intentDebugToken ?: savedCustomToken
        val hasInjectedBefore = metaPrefs.getBoolean(META_HAS_INJECTED_DEBUG_TOKEN, false) || savedCustomToken != null
        val siteKey = resolveRecaptchaSiteKey(context)

        val mode = resolveAppCheckProviderMode(
            isDebugBuild = BuildConfig.DEBUG,
            intentDebugToken = effectiveDebugToken,
            hasPreviouslyInjectedDebugToken = hasInjectedBefore,
            recaptchaSiteKey = siteKey,
        )

        when (mode) {
            AppCheckProviderMode.DEBUG_PROVIDER -> {
                if (effectiveDebugToken != null && firebaseApp != null) {
                    val persistenceKey = firebaseApp.persistenceKey
                    val prefs = context.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE,
                    )
                    // Synchronous commit() is required before installing DebugAppCheckProviderFactory
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, effectiveDebugToken)
                        .commit()
                    metaPrefs.edit()
                        .putBoolean(META_HAS_INJECTED_DEBUG_TOKEN, true)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured successfully.")
                } else {
                    Log.d(TAG, "Using previously configured App Check debug secret.")
                }

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance(),
                )
                appCheckRuntimeStatus = AppCheckRuntimeStatus(
                    providerModeLabel = "Firebase Debug Provider",
                    isDebugProvider = true,
                    firebaseInitialized = firebaseApp != null,
                    firebaseProjectId = projectId,
                    hasRecaptchaSiteKey = !siteKey.isNullOrBlank(),
                    hasCustomDebugToken = savedCustomToken != null,
                    lastInitError = null,
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }

            AppCheckProviderMode.RECAPTCHA_PROVIDER -> {
                if (!siteKey.isNullOrBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                    )
                    appCheckRuntimeStatus = AppCheckRuntimeStatus(
                        providerModeLabel = "reCAPTCHA Enterprise",
                        isDebugProvider = false,
                        firebaseInitialized = firebaseApp != null,
                        firebaseProjectId = projectId,
                        hasRecaptchaSiteKey = true,
                        hasCustomDebugToken = false,
                        lastInitError = null,
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    val errMsg = "recaptcha_site_key string resource not found or blank."
                    appCheckRuntimeStatus = AppCheckRuntimeStatus(
                        providerModeLabel = "غير مهيّأ (مفتاح reCAPTCHA مفقود)",
                        isDebugProvider = false,
                        firebaseInitialized = firebaseApp != null,
                        firebaseProjectId = projectId,
                        hasRecaptchaSiteKey = false,
                        hasCustomDebugToken = false,
                        lastInitError = errMsg,
                    )
                    Log.e(TAG, errMsg)
                }
            }
        }
    } catch (e: Exception) {
        val errText = "${e.javaClass.simpleName}: ${e.localizedMessage ?: e.message ?: "Unknown init error"}"
        appCheckRuntimeStatus = appCheckRuntimeStatus.copy(
            lastInitError = errText,
        )
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Re-installs the active App Check provider factory to clear stale in-memory RetryManager
 * backoff ("Too many attempts.") when the user explicitly requests a fresh retry after
 * changing network/VPN state or registering a debug token.
 */
fun resetAppCheckProviderForRetry(context: Context): AppCheckRuntimeStatus {
    configureAppCheck(context, intent = null)
    return appCheckRuntimeStatus
}

/**
 * Generates (or reuses) a UUID Firebase App Check Debug Token on this physical device, persists
 * it synchronously via commit(), and switches App Check to DebugAppCheckProviderFactory so the
 * user can register it once in Firebase Console -> App Check -> Manage debug tokens.
 */
fun generateOrActivatePhoneDebugToken(context: Context): Pair<String, AppCheckRuntimeStatus> {
    val existing = getSavedCustomAppCheckDebugToken(context)
    val token = existing.ifBlank { UUID.randomUUID().toString().lowercase() }
    val status = updateCustomAppCheckDebugToken(context, token)
    return token to status
}

/**
 * Allows the user (on sideloaded debug builds) to apply or clear a registered Firebase App Check
 * debug token directly from the Connection Settings sheet without any Gemini API key.
 */
fun updateCustomAppCheckDebugToken(context: Context, rawToken: String?): AppCheckRuntimeStatus {
    val cleaned = rawToken?.trim()?.takeIf { it.isNotEmpty() }
    val metaPrefs = context.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)
    val firebaseApp = ensureFirebaseInitialized(context)

    if (cleaned != null) {
        metaPrefs.edit()
            .putString(META_CUSTOM_DEBUG_TOKEN, cleaned)
            .putBoolean(META_HAS_INJECTED_DEBUG_TOKEN, true)
            .commit()
    } else {
        metaPrefs.edit()
            .remove(META_CUSTOM_DEBUG_TOKEN)
            .putBoolean(META_HAS_INJECTED_DEBUG_TOKEN, false)
            .commit()
        if (firebaseApp != null) {
            context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
                Context.MODE_PRIVATE,
            ).edit().remove(DEBUG_SECRET_KEY).commit()
        }
    }

    configureAppCheck(context, intent = null)
    return appCheckRuntimeStatus
}

/**
 * Actively requests a Firebase App Check token so diagnostics can isolate App Check / reCAPTCHA
 * attestation errors before calling the Gemini model endpoint.
 */
suspend fun probeAppCheckToken(forceRefresh: Boolean = false): AppCheckTokenProbeResult {
    return suspendCancellableCoroutine { cont ->
        try {
            val task = FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh)
            task.addOnSuccessListener { result ->
                if (cont.isActive) {
                    cont.resume(
                        AppCheckTokenProbeResult(
                            expireTimeMillis = result.expireTimeMillis,
                            tokenPreviewLength = result.token.length,
                        ),
                    )
                }
            }.addOnFailureListener { err ->
                if (cont.isActive) {
                    cont.resumeWithException(err)
                }
            }
        } catch (e: Exception) {
            if (cont.isActive) {
                cont.resumeWithException(e)
            }
        }
    }
}
