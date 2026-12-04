package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiModelTier
import com.example.ai.ConnectionFailureStage
import com.example.ai.ConnectionHealthState
import com.example.ai.ConnectionStatus
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassRecessed
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald

private val AdvisoryAmber = Color(0xFFF59E0B)
private val SheetBorderSubtle = Color(0x339FB2D9)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProAiConnectionSettingsSheet(
    health: ConnectionHealthState,
    selectedTier: AiModelTier,
    initialCustomDebugToken: String,
    onSelectTier: (AiModelTier) -> Unit,
    onRetestConnection: () -> Unit,
    onCopyFullReport: () -> Unit,
    onGeneratePhoneDebugToken: () -> String,
    onCopyDebugToken: (String) -> Unit,
    onApplyCustomDebugToken: (String) -> Unit,
    onClearCustomDebugToken: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val projectId = health.firebaseProjectId?.takeIf { it.isNotBlank() } ?: "gen-lang-client-0878460112"
    var showAdvancedTokenSection by remember(health.failureStage, initialCustomDebugToken) {
        mutableStateOf(
            initialCustomDebugToken.isNotBlank() ||
                health.failureStage == ConnectionFailureStage.APP_CHECK,
        )
    }
    var debugTokenInput by remember(initialCustomDebugToken) { mutableStateOf(initialCustomDebugToken) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        contentColor = IdeTextPrimary,
        scrimColor = Color(0xAA040814),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("ai_connection_settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = LiquidRimCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "إعدادات اتصال ProAi و App Check",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                }
            }

            // Keyless App Check Security Assurance Pill
            Surface(
                color = ServerEmerald.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ServerEmerald.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = ServerEmerald,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "يعمل ProAi عبر Firebase AI Logic + App Check مباشرة بدون الحاجة لأي مفتاح API.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextPrimary,
                    )
                }
            }

            // Cloud & Network Live Status Summary
            Surface(
                color = LiquidGlassFillDense,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, SheetBorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "حالة الاتصال والمصادقة",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                    StatusInfoRow(
                        label = "مزود App Check",
                        value = health.providerLabel,
                        valueColor = when (health.appCheckVerified) {
                            true -> ServerEmerald
                            false -> LogError
                            null -> LiquidRimCyan
                        },
                    )
                    StatusInfoRow(
                        label = "مشروع Firebase",
                        value = health.firebaseProjectId ?: "gen-lang-client-0878460112",
                        valueColor = IdeTextSecondary,
                    )
                    StatusInfoRow(
                        label = "الشبكة و VPN",
                        value = when {
                            health.status == ConnectionStatus.OFFLINE -> "غير متصل بالإنترنت"
                            health.vpnActive -> "متصل (VPN نشط)"
                            else -> "متصل (مباشر)"
                        },
                        valueColor = when {
                            health.status == ConnectionStatus.OFFLINE -> LogError
                            health.vpnActive -> AdvisoryAmber
                            else -> ServerEmerald
                        },
                    )

                    if (health.vpnActive) {
                        Surface(
                            color = AdvisoryAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AdvisoryAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VpnLock,
                                    contentDescription = null,
                                    tint = AdvisoryAmber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "تم رصد VPN نشط على الهاتف. أحياناً يمنع الـ VPN تحقق reCAPTCHA / App Check؛ جرّب إيقافه مؤقتاً ثم إعادة الفحص.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.5.sp,
                                    color = IdeTextPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // Model Engine Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "محرك ProAi الافتراضي",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = IdeTextPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModelOptionCard(
                        title = "Flash-Lite",
                        subtitle = "Gemini 3.5 • الأسرع والأكثر استقراراً",
                        selected = selectedTier == AiModelTier.FAST_LITE,
                        accent = ServerEmerald,
                        icon = Icons.Default.Bolt,
                        onClick = {
                            onSelectTier(AiModelTier.FAST_LITE)
                            onShowMessage("تم التبديل إلى Gemini 3.5 Flash-Lite")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_settings_tier_fast"),
                    )
                    ModelOptionCard(
                        title = "4 Hydrogen",
                        subtitle = "Gemini 4 • ذكاء متقدم وتحويل تلقائي",
                        selected = selectedTier == AiModelTier.ADVANCED_FLASH,
                        accent = LiquidRimViolet,
                        icon = Icons.Default.Speed,
                        onClick = {
                            onSelectTier(AiModelTier.ADVANCED_FLASH)
                            onShowMessage("تم التبديل إلى Gemini 4 Hydrogen")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_settings_tier_advanced"),
                    )
                }
            }

            // Device Network & VPN System Shortcuts
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "اختصارات شبكة الهاتف",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = IdeTextPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidGlassSecondaryButton(
                        onClick = {
                            openSystemSettingsSafely(
                                context = context,
                                primaryAction = Settings.ACTION_VPN_SETTINGS,
                                fallbackAction = Settings.ACTION_WIRELESS_SETTINGS,
                                onFailure = { onShowMessage("تعذر فتح إعدادات VPN على هذا الجهاز") },
                            )
                        },
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_open_vpn_settings_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.VpnLock,
                            contentDescription = null,
                            tint = AdvisoryAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("إعدادات VPN", style = MaterialTheme.typography.labelMedium, color = IdeTextPrimary)
                    }

                    LiquidGlassSecondaryButton(
                        onClick = {
                            openSystemSettingsSafely(
                                context = context,
                                primaryAction = Settings.ACTION_WIFI_SETTINGS,
                                fallbackAction = Settings.ACTION_WIRELESS_SETTINGS,
                                onFailure = { onShowMessage("تعذر فتح إعدادات الشبكة على هذا الجهاز") },
                            )
                        },
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_open_network_settings_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("إعدادات الشبكة", style = MaterialTheme.typography.labelMedium, color = IdeTextPrimary)
                    }
                }
            }

            // Technical Error Details Snapshot if present
            if (!health.technicalErrorDetail.isNullOrBlank()) {
                Surface(
                    color = LiquidGlassRecessed,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, LogError.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = LogError,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "آخر خطأ تقني مسجل (${health.failureStage.arabicLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LogError,
                            )
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = health.technicalErrorDetail,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                }
            }

            // Sideloaded app-debug.apk Phone Activation (Firebase App Check Debug Token ONLY — No Gemini API Key)
            Surface(
                color = LiquidGlassFillDense,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (health.failureStage == ConnectionFailureStage.APP_CHECK) 1.3.dp else 1.dp,
                    color = if (health.failureStage == ConnectionFailureStage.APP_CHECK) LiquidRimViolet.copy(alpha = 0.65f) else SheetBorderSubtle,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = LiquidRimViolet,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "تفعيل app-debug.apk على هاتفك (رمز App Check Debug)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                        }
                        TextButton(
                            onClick = { showAdvancedTokenSection = !showAdvancedTokenSection },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("ai_toggle_debug_token_section_btn"),
                        ) {
                            Icon(
                                imageVector = if (showAdvancedTokenSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showAdvancedTokenSection) "إخفاء" else "إظهار",
                                tint = LiquidRimCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAdvancedTokenSection) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "محاكي AI Studio يحقن رمز Debug تلقائياً، أما عند تثبيت app-debug.apk مباشرة على هاتفك فإن reCAPTCHA قد ترفض النسخة التطويرية. لتشغيل ProAi فوراً بدون أي مفتاح API:\n1) اضغط «توليد وتفعيل رمز Debug» لإنشاء ونسخ الرمز.\n2) افتح لوحة Firebase App Check وأضفه مرة واحدة في Manage debug tokens.\n3) عُد هنا واضغط «فحص App Check الآن».",
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = IdeTextSecondary,
                            )

                            LiquidGlassPrimaryButton(
                                onClick = {
                                    val generated = onGeneratePhoneDebugToken()
                                    debugTokenInput = generated
                                },
                                cornerRadius = 13.dp,
                                accentStart = LiquidRimViolet,
                                accentEnd = LiquidRimCyan,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_generate_debug_token_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (debugTokenInput.isBlank()) "توليد وتفعيل رمز Debug لهذا الهاتف" else "تفعيل ونسخ رمز Debug الحالي",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                LiquidGlassTextField(
                                    value = debugTokenInput,
                                    onValueChange = { debugTokenInput = it },
                                    placeholder = "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
                                    singleLine = true,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_debug_token_input"),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassSecondaryButton(
                                    onClick = {
                                        val token = debugTokenInput.trim()
                                        if (token.isNotEmpty()) {
                                            onCopyDebugToken(token)
                                        }
                                    },
                                    enabled = debugTokenInput.isNotBlank(),
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_copy_debug_token_btn"),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("نسخ الرمز", style = MaterialTheme.typography.labelSmall, color = LiquidRimCyan)
                                }

                                LiquidGlassSecondaryButton(
                                    onClick = {
                                        val url = "https://console.firebase.google.com/project/$projectId/appcheck/apps"
                                        val opened = runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }.isSuccess
                                        if (!opened) {
                                            onShowMessage("تعذر فتح المتصفح — افتح console.firebase.google.com يدوياً")
                                        }
                                    },
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("ai_open_firebase_console_btn"),
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("فتح لوحة Firebase", style = MaterialTheme.typography.labelSmall, color = ServerEmerald)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassSecondaryButton(
                                    onClick = {
                                        val cleaned = debugTokenInput.trim()
                                        if (cleaned.isNotEmpty()) {
                                            onApplyCustomDebugToken(cleaned)
                                            onShowMessage("تم حفظ رمز App Check Debug وإعادة الفحص")
                                        }
                                    },
                                    enabled = debugTokenInput.isNotBlank(),
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_apply_debug_token_btn"),
                                ) {
                                    Text("تطبيق وإعادة الفحص", style = MaterialTheme.typography.labelSmall, color = LiquidRimCyan)
                                }
                                LiquidGlassSecondaryButton(
                                    onClick = {
                                        debugTokenInput = ""
                                        onClearCustomDebugToken()
                                        onShowMessage("تمت العودة إلى مزود reCAPTCHA Enterprise")
                                    },
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_reset_debug_token_btn"),
                                ) {
                                    Text("العودة لـ reCAPTCHA", style = MaterialTheme.typography.labelSmall, color = IdeTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = SheetBorderSubtle)

            // Bottom Primary & Copy Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassPrimaryButton(
                    onClick = { onRetestConnection() },
                    enabled = health.status != ConnectionStatus.CHECKING,
                    cornerRadius = 16.dp,
                    accentStart = LiquidRimCyan,
                    accentEnd = LiquidRimViolet,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("ai_settings_retest_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (health.status == ConnectionStatus.CHECKING) "جارٍ الفحص..." else "فحص App Check الآن",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }

                LiquidGlassSecondaryButton(
                    onClick = onCopyFullReport,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("ai_settings_copy_report_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = LiquidRimCyan,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("نسخ التقرير", style = MaterialTheme.typography.labelMedium, color = IdeTextPrimary)
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun StatusInfoRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = IdeTextMuted,
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
            )
        }
    }
}

@Composable
private fun ModelOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.16f) else LiquidGlassRecessed,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) accent.copy(alpha = 0.7f) else SheetBorderSubtle,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "محدد",
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = IdeTextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = IdeTextSecondary,
            )
        }
    }
}

private fun openSystemSettingsSafely(
    context: Context,
    primaryAction: String,
    fallbackAction: String,
    onFailure: () -> Unit,
) {
    val launched = runCatching {
        context.startActivity(Intent(primaryAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess || runCatching {
        context.startActivity(Intent(fallbackAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    if (!launched) {
        onFailure()
    }
}
