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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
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
import com.example.ai.ConnectionHealthState
import com.example.ai.ConnectionStatus
import com.example.ai.GeneratedPhpProject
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
    onDismiss: () -> Unit,
) {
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
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "تشخيص اتصال وسرعة البوت",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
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

                health.detailMessage?.let { detail ->
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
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
                        Text(
                            text = if (isUser) "أنت" else "مساعد Gemini PHP",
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
                            TextButton(
                                onClick = { onCopySingleFile(activeFile.path, activeFile.content) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ الملف", color = LiquidRimCyan, style = MaterialTheme.typography.labelSmall)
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

                    LiquidGlassSecondaryButton(
                        onClick = onCopyFullProject,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("ai_copy_project_btn"),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = IdeTextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("نسخ الكل", color = IdeTextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
