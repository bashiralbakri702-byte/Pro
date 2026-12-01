package com.example

/**
 * Compile-time feature flags controlled via Gradle properties.
 *
 * Default builds keep ProAi fully enabled (`ENABLE_PRO_AI = true`).
 * Building with `-PdisableProAi=true` produces the standalone No-AI edition
 * with all ProAi UI, navigation, and Firebase AI Logic calls completely disabled.
 */
object AppFeatures {
    val isProAiEnabled: Boolean
        get() = BuildConfig.ENABLE_PRO_AI
}
