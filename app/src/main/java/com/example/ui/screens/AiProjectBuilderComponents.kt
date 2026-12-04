package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiChatMessage
import com.example.ai.AiProjectBuilderViewModel
import com.example.ai.AiTurnIntent
import com.example.ai.ChatRole
import com.example.ai.ConnectionFailureStage
import com.example.ai.ConnectionHealthState
import com.example.ai.ConnectionStatus
import com.example.ai.GeneratedPhpProject
import com.example.ai.ProAiAttachment
import com.example.ai.ProAiAttachmentKind
import com.example.ai.ProAiErrorSeverity
import com.example.ai.ProAiSmartSuggestion
import com.example.ai.ProAiStructuredErrorItem
import com.example.data.local.AiChatSessionEntity
import com.example.ui.editor.CodeLanguage
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.editor.PhpSyntaxHighlighter
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFill
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassRecessed
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassSheetTopRim
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import com.example.ui.theme.liquidGlassSlab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StatusAmber = Color(0xFFF59E0B)

@Composable
fun ConnectionHealthPill(
    health: ConnectionHealthState,
    onClick: () -> Unit,
) {
    val dotColor = when (health.status) {
        ConnectionStatus.FAST -> ServerEmerald
        ConnectionStatus.SLOW -> StatusAmber
        ConnectionStatus.CHECKING -> LiquidRimCyan
        ConnectionStatus.OFFLINE, ConnectionStatus.ERROR -> LogError
        ConnectionStatus.IDLE -> IdeTextMuted
    }
    val labelText = when (health.status) {
        ConnectionStatus.CHECKING -> "فحص..."
        ConnectionStatus.FAST -> health.pingMs?.let { "${it}ms" } ?: "سريع"
        ConnectionStatus.SLOW -> health.pingMs?.let { "${it}ms" } ?: "بطيء"
        ConnectionStatus.OFFLINE -> "غير متصل"
        ConnectionStatus.ERROR -> "خطأ"
        ConnectionStatus.IDLE -> "فحص"
    }

    Surface(
        onClick = onClick,
        color = LiquidGlassFillClear,
        shape = RoundedCornerShape(100.dp),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f)),
        modifier = Modifier.testTag("ai_health_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (health.status == ConnectionStatus.CHECKING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.5.dp,
                    color = LiquidRimCyan,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = labelText,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = dotColor,
                )
            }
        }
    }
}

@Composable
fun ConnectionDiagnosticsBanner(
    visible: Boolean,
    health: ConnectionHealthState,
    onRetest: () -> Unit,
    onOpenConnectionSettings: () -> Unit,
    onCopyTechnicalError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var expandTechnicalError by remember(health.technicalErrorDetail) {
        mutableStateOf(health.status == ConnectionStatus.ERROR || health.status == ConnectionStatus.OFFLINE)
    }

    AnimatedVisibility(visible = visible) {
        val accent = when (health.status) {
            ConnectionStatus.FAST -> ServerEmerald
            ConnectionStatus.SLOW -> StatusAmber
            ConnectionStatus.OFFLINE, ConnectionStatus.ERROR -> LogError
            else -> LiquidRimCyan
        }
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("ai_diagnostics_banner"),
            cornerRadius = 22.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "تشخيص اتصال وسرعة ProAi",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onRetest,
                            enabled = health.status != ConnectionStatus.CHECKING,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("ai_retest_health_btn"),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("فحص الآن", color = LiquidRimCyan, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "إغلاق التشخيص",
                                tint = IdeTextMuted,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // Stage, Provider & VPN Badges Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (health.failureStage != ConnectionFailureStage.NONE) {
                        Surface(
                            color = LogError.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(100.dp),
                            border = BorderStroke(0.8.dp, LogError.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("ai_failure_stage_badge"),
                        ) {
                            Text(
                                text = "المرحلة: ${health.failureStage.arabicLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LogError,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Surface(
                        color = LiquidGlassRecessed,
                        shape = RoundedCornerShape(100.dp),
                        border = BorderStroke(0.8.dp, Color(0x449FB2D9)),
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = health.providerLabel,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.5.sp,
                                color = IdeTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (health.vpnActive) {
                        Surface(
                            color = StatusAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(100.dp),
                            border = BorderStroke(0.8.dp, StatusAmber.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Default.VpnLock, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(11.dp))
                                Text(
                                    text = "VPN نشط",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = StatusAmber,
                                )
                            }
                        }
                    }
                }

                health.detailMessage?.let { detail ->
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                }

                // Expandable Monospace Technical Error Box
                val technicalDetail = health.technicalErrorDetail
                if (!technicalDetail.isNullOrBlank()) {
                    Surface(
                        color = LiquidGlassRecessed,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, LogError.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_technical_error_box"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { expandTechnicalError = !expandTechnicalError },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = LogError,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "تفاصيل الخطأ التقني",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = LogError,
                                    )
                                    Icon(
                                        imageVector = if (expandTechnicalError) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (expandTechnicalError) "طي التفاصيل" else "عرض التفاصيل",
                                        tint = IdeTextMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                TextButton(
                                    onClick = { onCopyTechnicalError(technicalDetail) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("ai_copy_technical_error_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "نسخ الخطأ التقني",
                                        tint = LiquidRimCyan,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("نسخ", color = LiquidRimCyan, style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            AnimatedVisibility(visible = expandTechnicalError) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = technicalDetail,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        lineHeight = 14.5.sp,
                                        color = IdeTextPrimary.copy(alpha = 0.9f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 130.dp)
                                            .verticalScroll(rememberScrollState()),
                                    )
                                }
                            }
                        }
                    }
                }

                // Connection Settings Quick Action Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassSecondaryButton(
                        onClick = onOpenConnectionSettings,
                        cornerRadius = 13.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_connection_settings_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "إعدادات الاتصال و App Check",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricChip(
                        label = "النموذج",
                        value = health.activeModelLabel,
                        accent = LiquidRimCyan,
                        modifier = Modifier.weight(1.3f),
                    )
                    MetricChip(
                        label = "أول استجابة",
                        value = health.lastTtftMs?.let { AiProjectBuilderViewModel.formatLatency(it) }
                            ?: health.pingMs?.let { AiProjectBuilderViewModel.formatLatency(it) }
                            ?: "—",
                        accent = accent,
                        modifier = Modifier.weight(0.9f),
                    )
                    MetricChip(
                        label = "الإجمالي",
                        value = health.lastTotalMs?.let { AiProjectBuilderViewModel.formatLatency(it) } ?: "—",
                        accent = IdeTextSecondary,
                        modifier = Modifier.weight(0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = LiquidGlassRecessed,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0x339FB2D9)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = IdeTextMuted,
                maxLines = 1,
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatHistorySheet(
    sessions: List<AiChatSessionEntity>,
    activeSessionId: String?,
    onSelectSession: (AiChatSessionEntity) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dateFormatter = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LiquidGlassSheetTopRim()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = LiquidRimCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "سجل المحادثات المحفوظة (${sessions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                }
                if (sessions.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("مسح الكل", color = LogError, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            LiquidGlassPrimaryButton(
                onClick = {
                    onNewSession()
                    onDismiss()
                },
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_new_session_btn"),
            ) {
                Icon(Icons.Default.AddComment, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("بدء محادثة جديدة", color = Color.White, fontWeight = FontWeight.Bold)
            }

            if (sessions.isEmpty()) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                ) {
                    Text(
                        text = "لا توجد محادثات محفوظة بعد. يتم حفظ كل محادثة ومشروع مولّد تلقائياً على جهازك للرجوع إليه في أي وقت.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sessions, key = { it.id }) { session ->
                        val isActive = session.id == activeSessionId
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_session_${session.id}"),
                            cornerRadius = 20.dp,
                            isHighlighted = isActive,
                            onClick = {
                                onSelectSession(session)
                                onDismiss()
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = IdeTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${session.messageCount} رسالة",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IdeTextSecondary,
                                        )
                                        if (session.projectCount > 0) {
                                            Text(
                                                text = "• ${session.projectCount} مشروع",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ServerEmerald,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = dateFormatter.format(Date(session.updatedAt)),
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.sp,
                                                color = IdeTextMuted,
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteSession(session.id) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "حذف المحادثة",
                                        tint = IdeTextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiChatBubbleRow(
    message: AiChatMessage,
    onStopGenerating: () -> Unit,
    onCopyText: (String) -> Unit,
    onCopyFullProject: (GeneratedPhpProject) -> Unit,
    onCopySingleFile: (String, String) -> Unit,
    onRunProjectInPhp: (GeneratedPhpProject) -> Unit,
    onOpenProjectInEditor: (GeneratedPhpProject) -> Unit,
    onDownloadProjectZip: (GeneratedPhpProject) -> Unit = {},
    onDownloadSingleFile: (String, String) -> Unit = { _, _ -> },
    onConfirmBuildProject: (String) -> Unit = {},
) {
    val isUser = message.role == ChatRole.USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .liquidGlassSlab(
                    cornerRadius = 22.dp,
                    fillColor = if (isUser) LiquidGlassFillDense else LiquidGlassFill,
                    rimWidth = if (isUser) 1.25.dp else 1.dp,
                    rimAlpha = if (isUser) 0.78f else 0.52f,
                    elevation = 10.dp,
                    showTopLeftReflection = !isUser,
                ),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!isUser) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(LiquidRimCyan.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = LiquidRimCyan,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        Text(
                            text = if (isUser) "أنت" else "ProAi",
                            fontFamily = if (isUser) null else JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isUser) LiquidRimCyan else ServerEmerald,
                        )
                        if (!isUser && !message.modelUsed.isNullOrBlank()) {
                            Surface(
                                color = LiquidGlassFillClear,
                                shape = RoundedCornerShape(100.dp),
                                border = BorderStroke(1.dp, Color(0x339FB2D9)),
                            ) {
                                Text(
                                    text = buildString {
                                        append(message.modelUsed)
                                        if (message.latencyMs > 0L && !message.isStreaming) {
                                            append(" • ")
                                            append(AiProjectBuilderViewModel.formatLatency(message.latencyMs))
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = IdeTextSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (!isUser && message.turnIntent != null) {
                            val intentAccent = when (message.turnIntent) {
                                AiTurnIntent.CHAT -> LiquidRimCyan
                                AiTurnIntent.NEW_PROJECT_BUILD -> ServerEmerald
                                AiTurnIntent.PROJECT_EDIT -> LiquidRimViolet
                            }
                            Surface(
                                color = intentAccent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(100.dp),
                                border = BorderStroke(1.dp, intentAccent.copy(alpha = 0.42f)),
                                modifier = Modifier.testTag("ai_intent_badge_${message.turnIntent.name.lowercase()}"),
                            ) {
                                Text(
                                    text = message.turnIntent.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = intentAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (!isUser && message.didFallback) {
                            Surface(
                                color = StatusAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(100.dp),
                                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = StatusAmber,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "تحويل تلقائي",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        color = StatusAmber,
                                    )
                                }
                            }
                        }
                    }

                    if (!isUser && message.isStreaming) {
                        TextButton(
                            onClick = onStopGenerating,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp),
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, tint = LogError, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("إيقاف", color = LogError, style = MaterialTheme.typography.labelSmall)
                        }
                    } else if (!isUser && message.text.isNotBlank()) {
                        IconButton(
                            onClick = { onCopyText(message.text) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "نسخ الرد",
                                tint = IdeTextMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                if (message.attachmentsSummary.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        message.attachmentsSummary.forEach { label ->
                            Surface(
                                color = LiquidRimCyan.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.8.dp, LiquidRimCyan.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = IdeTextPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (message.isStreaming && message.text.isBlank() && message.generatedProject == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = LiquidRimCyan,
                        )
                        Text(
                            text = "جارٍ بدء البث المباشر...",
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                        )
                    }
                } else if (message.text.isNotBlank()) {
                    Text(
                        text = if (message.isStreaming && message.generatedProject == null) {
                            "${message.text} ▍"
                        } else {
                            message.text
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = IdeTextPrimary,
                    )
                }
            }
        }

        if (!isUser && !message.isStreaming && message.generatedProject == null && !message.suggestedBuildPrompt.isNullOrBlank()) {
            LiquidGlassSecondaryButton(
                onClick = { onConfirmBuildProject(message.suggestedBuildPrompt) },
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("ai_confirm_build_chip"),
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = LiquidRimCyan,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "إنشاء هذا المشروع الآن",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LiquidRimCyan,
                )
            }
        }

        message.generatedProject?.let { project ->
            GeneratedProjectCard(
                project = project,
                isStreaming = message.isStreaming,
                activeWritingFile = message.activeWritingFile,
                onCopyFullProject = { onCopyFullProject(project) },
                onCopySingleFile = onCopySingleFile,
                onRunProjectInPhp = { onRunProjectInPhp(project) },
                onOpenProjectInEditor = { onOpenProjectInEditor(project) },
                onDownloadProjectZip = { onDownloadProjectZip(project) },
                onDownloadSingleFile = onDownloadSingleFile,
            )
        }
    }
}

@Composable
fun GeneratedProjectCard(
    project: GeneratedPhpProject,
    isStreaming: Boolean,
    activeWritingFile: String?,
    onCopyFullProject: () -> Unit,
    onCopySingleFile: (String, String) -> Unit,
    onRunProjectInPhp: () -> Unit,
    onOpenProjectInEditor: () -> Unit,
    onDownloadProjectZip: () -> Unit = {},
    onDownloadSingleFile: (String, String) -> Unit = { _, _ -> },
) {
    var selectedFileIdx by remember(project.name) { mutableIntStateOf(0) }

    LaunchedEffect(isStreaming, activeWritingFile, project.files.size) {
        if (isStreaming && activeWritingFile != null) {
            val idx = project.files.indexOfFirst { it.path == activeWritingFile }
            if (idx >= 0) selectedFileIdx = idx
        }
    }

    val safeIdx = selectedFileIdx.coerceIn(0, (project.files.lastIndex).coerceAtLeast(0))
    val activeFile = project.files[safeIdx]
    val theme = EditorThemeRegistry.liquidGlass
    val codeScrollState = rememberScrollState()

    LaunchedEffect(isStreaming, activeFile.content.length) {
        if (isStreaming && activeFile.path == activeWritingFile) {
            codeScrollState.scrollTo(codeScrollState.maxValue)
        }
    }

    val highlightedPreview = remember(activeFile.path, activeFile.content) {
        PhpSyntaxHighlighter.highlight(
            code = activeFile.content.take(6000),
            language = CodeLanguage.fromFilePath(activeFile.path),
            theme = theme,
            bracketColorizerEnabled = false,
        )
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_generated_project_card"),
        cornerRadius = 28.dp,
        isHighlighted = isStreaming,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                    if (project.summary.isNotBlank()) {
                        Text(
                            text = project.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isStreaming) {
                    Surface(
                        color = LiquidRimCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(100.dp),
                        border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.6.dp,
                                color = LiquidRimCyan,
                            )
                            Text(
                                text = "يكتب الكود حياً...",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LiquidRimCyan,
                            )
                        }
                    }
                } else {
                    Surface(
                        color = ServerEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(100.dp),
                        border = BorderStroke(1.dp, ServerEmerald.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "${project.files.size} ملف",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ServerEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Flat Glass File Tabs
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(project.files.indices.toList()) { idx ->
                    val file = project.files[idx]
                    val selected = idx == safeIdx
                    val isWritingThisFile = isStreaming && file.path == activeWritingFile
                    LiquidGlassChip(
                        label = file.path,
                        selected = selected || isWritingThisFile,
                        accentColor = if (isWritingThisFile) LiquidRimCyan else LiquidRimViolet,
                        onClick = { selectedFileIdx = idx },
                    )
                }
            }

            // Recessed Code Preview Surface
            Surface(
                color = LiquidGlassRecessed,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0x385CCBFF)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.sidebarBg)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "${activeFile.path} (${activeFile.content.lines().size} سطر)",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = theme.textSecondary,
                            )
                        }
                        if (!isStreaming) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { onDownloadSingleFile(activeFile.path, activeFile.content) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("pro_ai_download_single_file_btn"),
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("تحميل", color = ServerEmerald, style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(
                                    onClick = { onCopySingleFile(activeFile.path, activeFile.content) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("نسخ", color = LiquidRimCyan, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = theme.border)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 90.dp, max = 220.dp)
                                .verticalScroll(codeScrollState)
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp),
                        ) {
                            Text(
                                text = highlightedPreview,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            }

            if (!isStreaming) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassPrimaryButton(
                            onClick = onRunProjectInPhp,
                            cornerRadius = 16.dp,
                            accentStart = ServerEmerald,
                            accentEnd = LiquidRimCyan,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_run_project_btn"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تشغيل في PHP", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }

                        LiquidGlassSecondaryButton(
                            onClick = onOpenProjectInEditor,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("ai_open_editor_btn"),
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("المحرر", color = LiquidRimCyan, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassSecondaryButton(
                            onClick = onDownloadProjectZip,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pro_ai_download_project_btn"),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("تحميل المشروع (ZIP)", color = ServerEmerald, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }

                        LiquidGlassSecondaryButton(
                            onClick = onCopyFullProject,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            modifier = Modifier.testTag("ai_copy_project_btn"),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = IdeTextPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("نسخ الكل", color = IdeTextPrimary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Organized Structured Error Viewer inside ProAi showing syntax/linter, runtime, and cloud errors
 * with severity badges, file/line context, and 1-tap AI fix actions.
 */
@Composable
fun ProAiStructuredErrorsCard(
    errors: List<ProAiStructuredErrorItem>,
    onFixError: (ProAiStructuredErrorItem) -> Unit,
    onRetryCloud: (() -> Unit)? = null,
    onDismissCloudError: (() -> Unit)? = null,
) {
    if (errors.isEmpty()) return
    var expanded by remember(errors.size) { mutableStateOf(true) }
    val errorCount = errors.count { it.severity == ProAiErrorSeverity.ERROR }
    val warnCount = errors.count { it.severity == ProAiErrorSeverity.WARNING }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("pro_ai_structured_errors_card"),
        cornerRadius = 22.dp,
        isHighlighted = errorCount > 0,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = if (errorCount > 0) Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = if (errorCount > 0) LogError else StatusAmber,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "نتائج فحص الأخطاء المنظمة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (errorCount > 0) {
                        Surface(
                            color = LogError.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(100.dp),
                            border = BorderStroke(0.8.dp, LogError.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "$errorCount خطأ",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = LogError,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (warnCount > 0) {
                        Surface(
                            color = StatusAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(100.dp),
                            border = BorderStroke(0.8.dp, StatusAmber.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "$warnCount تحذير",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = StatusAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = if (expanded) "إخفاء" else "عرض",
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidRimCyan,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    errors.take(5).forEach { item ->
                        val tint = when (item.severity) {
                            ProAiErrorSeverity.ERROR -> LogError
                            ProAiErrorSeverity.WARNING -> StatusAmber
                            ProAiErrorSeverity.INFO -> LiquidRimCyan
                        }
                        Surface(
                            color = LiquidGlassRecessed,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.9.dp, tint.copy(alpha = 0.42f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tint,
                                        modifier = Modifier.weight(1f),
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        val loc = buildString {
                                            item.filePath?.let { append(it.substringAfterLast('/')) }
                                            item.lineNumber?.let { append(":$it") }
                                        }.ifBlank { item.source }
                                        Text(
                                            text = loc,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp,
                                            color = IdeTextSecondary,
                                        )
                                    }
                                }
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IdeTextPrimary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (item.quickFixPrompt != null) {
                                        Surface(
                                            onClick = { onFixError(item) },
                                            color = LiquidRimCyan.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(0.8.dp, LiquidRimCyan.copy(alpha = 0.55f)),
                                            modifier = Modifier.testTag("pro_ai_fix_error_${item.id}"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(13.dp))
                                                Text("إصلاح بـ ProAi", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = LiquidRimCyan)
                                            }
                                        }
                                    } else {
                                        if (onRetryCloud != null) {
                                            TextButton(
                                                onClick = onRetryCloud,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("إعادة المحاولة", color = LiquidRimCyan, fontSize = 11.sp)
                                            }
                                        }
                                        if (onDismissCloudError != null) {
                                            TextButton(
                                                onClick = onDismissCloudError,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text("تجاهل", color = IdeTextSecondary, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smart Code-Context Suggestions strip dynamically tailored to the currently open file & project.
 */
@Composable
fun ProAiContextSuggestionsStrip(
    activeFilePath: String?,
    includeContext: Boolean,
    suggestions: List<ProAiSmartSuggestion>,
    onToggleIncludeContext: () -> Unit,
    onPickSuggestion: (ProAiSmartSuggestion) -> Unit,
) {
    if (activeFilePath.isNullOrBlank() || suggestions.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("pro_ai_context_suggestions"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.Code, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(14.dp))
                Text(
                    text = "اقتراحات ذكية لملف ${activeFilePath.substringAfterLast('/')}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = IdeTextPrimary,
                )
            }
            LiquidGlassChip(
                label = if (includeContext) "السياق مفعّل" else "السياق متوقف",
                selected = includeContext,
                accentColor = ServerEmerald,
                onClick = onToggleIncludeContext,
                modifier = Modifier.testTag("pro_ai_toggle_context_chip"),
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(suggestions, key = { it.id }) { suggestion ->
                Surface(
                    onClick = { onPickSuggestion(suggestion) },
                    color = LiquidGlassFillClear,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.9.dp, LiquidRimCyan.copy(alpha = 0.42f)),
                    modifier = Modifier.testTag("pro_ai_suggestion_${suggestion.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = suggestion.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = LiquidRimCyan,
                            maxLines = 1,
                        )
                        Text(
                            text = suggestion.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = IdeTextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pending Multimodal Attachments strip (ZIP, Images, Video, Text/Code) right above the ProAi composer.
 */
@Composable
fun ProAiPendingAttachmentsRow(
    attachments: List<ProAiAttachment>,
    isProcessing: Boolean,
    onRemove: (String) -> Unit,
) {
    if (attachments.isEmpty() && !isProcessing) return

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("pro_ai_pending_attachments"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isProcessing) {
            item(key = "att_loading") {
                Surface(
                    color = LiquidGlassFillDense,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.9.dp, LiquidRimCyan.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.8.dp, color = LiquidRimCyan)
                        Text("جارٍ تجهيز الملف...", style = MaterialTheme.typography.labelSmall, color = IdeTextPrimary)
                    }
                }
            }
        }
        items(attachments, key = { it.id }) { att ->
            val (icon, tint) = when (att.kind) {
                ProAiAttachmentKind.IMAGE -> Icons.Default.Image to LiquidRimCyan
                ProAiAttachmentKind.VIDEO -> Icons.Default.Videocam to LiquidRimViolet
                ProAiAttachmentKind.ZIP -> Icons.Default.Archive to ServerEmerald
                ProAiAttachmentKind.TEXT_CODE -> Icons.Default.Description to StatusAmber
            }
            Surface(
                color = LiquidGlassFillDense,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("pro_ai_attachment_chip_${att.id}"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, contentDescription = att.kind.label, tint = tint, modifier = Modifier.size(16.dp))
                    Column {
                        Text(
                            text = att.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 140.dp),
                        )
                        if (att.mediaSummary.isNotBlank()) {
                            Text(
                                text = "${att.kind.label} • ${att.mediaSummary}",
                                fontSize = 9.5.sp,
                                color = tint,
                                maxLines = 1,
                            )
                        }
                    }
                    IconButton(
                        onClick = { onRemove(att.id) },
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إزالة المرفق", tint = IdeTextMuted, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}

