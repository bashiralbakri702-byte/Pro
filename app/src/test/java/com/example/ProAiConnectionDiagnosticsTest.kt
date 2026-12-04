package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.ai.AiModelTier
import com.example.ai.AppCheckRuntimeStatus
import com.example.ai.ConnectionFailureStage
import com.example.ai.ConnectionHealthState
import com.example.ai.ConnectionStatus
import com.example.ai.ProAiConnectionDiagnostics
import com.example.ui.screens.ConnectionDiagnosticsBanner
import com.example.ui.theme.PhpStudioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProAiConnectionDiagnosticsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun modelTiersUseLatestSupportedGeminiModels() {
        assertEquals("gemini-3.5-flash-lite", AiModelTier.FAST_LITE.modelId)
        assertEquals("gemini-4-hydrogen", AiModelTier.ADVANCED_FLASH.modelId)
        assertEquals("Gemini 4 Hydrogen", AiModelTier.ADVANCED_FLASH.badgeLabel)
    }

    @Test
    fun classifyExceptionIsolatesAppCheckFailureWithVpnHintAndTechnicalDetails() {
        val rootCause = IllegalStateException("reCAPTCHA token fetch failed with HTTP 403")
        val error = RuntimeException("App Check attestation rejected", rootCause)

        val report = ProAiConnectionDiagnostics.classifyException(
            error = error,
            stageHint = ConnectionFailureStage.APP_CHECK,
            providerName = "reCAPTCHA Enterprise",
            modelId = "gemini-4-hydrogen",
            vpnActive = true,
            projectId = "gen-lang-client-0878460112",
            nowMillis = 1_700_000_000_000L,
        )

        assertEquals(ConnectionFailureStage.APP_CHECK, report.stage)
        assertTrue(report.userMessage.contains("VPN"))
        assertTrue(report.technicalDetails.contains("Stage: APP_CHECK"))
        assertTrue(report.technicalDetails.contains("Provider: reCAPTCHA Enterprise"))
        assertTrue(report.technicalDetails.contains("Project: gen-lang-client-0878460112"))
        assertTrue(report.technicalDetails.contains("Model: gemini-4-hydrogen"))
        assertTrue(report.technicalDetails.contains("VPN: Active"))
        assertTrue(report.technicalDetails.contains("RuntimeException"))
        assertTrue(report.technicalDetails.contains("reCAPTCHA token fetch failed with HTTP 403"))
    }

    @Test
    fun classifyExceptionDistinguishesNetworkAndQuotaErrors() {
        val networkReport = ProAiConnectionDiagnostics.classifyException(
            error = UnknownHostException("Unable to resolve host firebasevertexai.googleapis.com"),
            stageHint = ConnectionFailureStage.GEMINI_API,
            providerName = "reCAPTCHA Enterprise",
            modelId = "gemini-3.5-flash-lite",
            vpnActive = false,
            projectId = "gen-lang-client-0878460112",
        )
        assertEquals(ConnectionFailureStage.NETWORK, networkReport.stage)

        val quotaReport = ProAiConnectionDiagnostics.classifyException(
            error = RuntimeException("HTTP 429 RESOURCE_EXHAUSTED quota exceeded"),
            stageHint = ConnectionFailureStage.GEMINI_API,
            providerName = "reCAPTCHA Enterprise",
            modelId = "gemini-4-hydrogen",
            vpnActive = false,
            projectId = "gen-lang-client-0878460112",
        )
        assertEquals(ConnectionFailureStage.GEMINI_API, quotaReport.stage)
        assertTrue(quotaReport.userMessage.contains("429"))
    }

    @Test
    fun clipboardReportContainsFullDiagnosticsMetadata() {
        val health = ConnectionHealthState(
            status = ConnectionStatus.ERROR,
            failureStage = ConnectionFailureStage.APP_CHECK,
            activeModelLabel = "Gemini 4 Hydrogen",
            detailMessage = "تعذر التحقق من اتصال السحابة (App Check).",
            technicalErrorDetail = "Stage: APP_CHECK\nException: FirebaseException",
            providerLabel = "reCAPTCHA Enterprise",
            firebaseProjectId = "gen-lang-client-0878460112",
            vpnActive = true,
            appCheckVerified = false,
        )
        val runtime = AppCheckRuntimeStatus(
            providerModeLabel = "reCAPTCHA Enterprise",
            firebaseInitialized = true,
            firebaseProjectId = "gen-lang-client-0878460112",
            hasRecaptchaSiteKey = true,
        )

        val text = ProAiConnectionDiagnostics.buildClipboardReport(health, runtime)
        assertTrue(text.contains("Failure Stage: APP_CHECK"))
        assertTrue(text.contains("reCAPTCHA Enterprise"))
        assertTrue(text.contains("gen-lang-client-0878460112"))
        assertTrue(text.contains("VPN Active: true"))
        assertTrue(text.contains("FirebaseException"))
    }

    @Test
    fun connectionDiagnosticsBannerDisplaysTechnicalErrorAndOpensSettings() {
        var settingsOpened = false
        var copiedError: String? = null
        val health = ConnectionHealthState(
            status = ConnectionStatus.ERROR,
            failureStage = ConnectionFailureStage.APP_CHECK,
            activeModelLabel = "Gemini 4 Hydrogen",
            detailMessage = "تعذر التحقق من اتصال السحابة (App Check).",
            technicalErrorDetail = "Stage: APP_CHECK\nProvider: reCAPTCHA Enterprise\nException: FirebaseException",
            providerLabel = "reCAPTCHA Enterprise",
            vpnActive = true,
            appCheckVerified = false,
        )

        composeTestRule.setContent {
            PhpStudioTheme {
                ConnectionDiagnosticsBanner(
                    visible = true,
                    health = health,
                    onRetest = {},
                    onOpenConnectionSettings = { settingsOpened = true },
                    onCopyTechnicalError = { copiedError = it },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("ai_diagnostics_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_failure_stage_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_technical_error_box").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_copy_technical_error_btn").performClick()
        assertTrue(copiedError?.contains("FirebaseException") == true)

        composeTestRule.onNodeWithTag("ai_connection_settings_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_connection_settings_btn").performClick()
        assertTrue(settingsOpened)
    }

    @Test
    fun classifyExceptionRecognizesTooManyAttemptsAndPreservesFirstRootError() {
        val report = ProAiConnectionDiagnostics.classifyException(
            error = RuntimeException("Too many attempts."),
            stageHint = ConnectionFailureStage.APP_CHECK,
            providerName = "reCAPTCHA Enterprise",
            modelId = "gemini-3.5-flash-lite",
            vpnActive = false,
            projectId = "gen-lang-client-0878460112",
            previousRootError = "FirebaseException: Error returned from API. code: 403 body: App attestation failed.",
        )

        assertEquals(ConnectionFailureStage.APP_CHECK, report.stage)
        assertTrue(report.isThrottleLockout)
        assertTrue(report.userMessage.contains("Too many attempts"))
        assertTrue(report.technicalDetails.contains("First Root Error: FirebaseException: Error returned from API. code: 403"))
    }
}
