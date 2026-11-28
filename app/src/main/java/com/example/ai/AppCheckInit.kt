package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val META_PREFS_NAME = "app_check_init_meta"
private const val META_HAS_INJECTED_DEBUG_TOKEN = "has_injected_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

internal enum class AppCheckProviderMode {
    DEBUG_PROVIDER,
    RECAPTCHA_PROVIDER,
}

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

/**
 * Configures Firebase App Check before any Compose UI, ViewModel, or Firebase AI Logic call.
 * Must be invoked from MainActivity.onCreate() with the launch Intent so debug tokens are
 * persisted synchronously via commit() before DebugAppCheckProviderFactory initializes.
 *
 * When a debug APK is installed directly on a physical Android device (no injected debug token
 * extra), this falls back to the provisioned RecaptchaAppCheckProviderFactory so cloud AI calls
 * succeed on real phones instead of failing HTTP 403 with an unregistered random debug token.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()?.takeIf { it.isNotEmpty() }
        val metaPrefs = context.getSharedPreferences(META_PREFS_NAME, Context.MODE_PRIVATE)
        val hasInjectedBefore = metaPrefs.getBoolean(META_HAS_INJECTED_DEBUG_TOKEN, false)
        val siteKey = resolveRecaptchaSiteKey(context)

        val mode = resolveAppCheckProviderMode(
            isDebugBuild = BuildConfig.DEBUG,
            intentDebugToken = debugToken,
            hasPreviouslyInjectedDebugToken = hasInjectedBefore,
            recaptchaSiteKey = siteKey,
        )

        when (mode) {
            AppCheckProviderMode.DEBUG_PROVIDER -> {
                if (debugToken != null) {
                    val persistenceKey = FirebaseApp.getInstance().persistenceKey
                    val prefs = context.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE,
                    )
                    // Synchronous commit() is required before installing DebugAppCheckProviderFactory
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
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
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }

            AppCheckProviderMode.RECAPTCHA_PROVIDER -> {
                if (!siteKey.isNullOrBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key string resource not found or blank.")
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

