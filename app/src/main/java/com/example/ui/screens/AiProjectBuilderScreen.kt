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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiChatMode
import com.example.ai.AiModelTier
import com.example.ai.AiProjectBuilderViewModel
import com.example.ai.AiProjectClipboardFormatter
import com.example.ai.ConnectionStatus
import com.example.ai.GeneratedPhpProject
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidGlassTopBarContainer
import com.example.ui.theme.LiquidRimBlue
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import com.example.ui.theme.liquidGlassSlab
import com.example.ui.viewmodel.WorkspaceTab

private data class QuickProjectPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String,
)

private val QUICK_PROJECT_PROMPTS = listOf(
    QuickProjectPrompt(
        title = "نظام مهام PHP + SQLite",
        subtitle = "إضافة وحذف وإنجاز المهام بقاعدة بيانات SQLite محلية",
        prompt = "أنشئ لي مشروع نظام إدارة مهام (To-Do) خفيف وسريع بـ PHP و SQLite PDO مع تصميم عربي داكن حديث وإضافة وحذف وتبديل حالة المهام.",
    ),
    QuickProjectPrompt(
        title = "متجر إلكتروني وسلة مشتريات",
        subtitle = "عرض منتجات + سلة تفاعلية وحساب الإجمالي",
        prompt = "أنشئ لي مشروع متجر إلكتروني خفيف بـ PHP يحتوي على صفحة منتجات وسلة مشتريات بالجلسات وحساب المجموع النهائي بتصميم أنيق.",
    ),
    QuickProjectPrompt(
        title = "حاسبة فواتير وضريبة",
        subtitle = "نموذج PHP تفاعلي لحساب البنود والخصم والضريبة",
        prompt = "أنشئ لي مشروع حاسبة فواتير بـ PHP مع إمكانية إضافة بنود وحساب الخصم وضريبة القيمة المضافة وعرض الفاتورة الجاهزة للطباعة.",
    ),
    QuickProjectPrompt(
        title = "نظام تسجيل دخول وحسابات",
        subtitle = "تسجيل مستخدمين ودخول آمن بقاعدة بيانات SQLite",
        prompt = "أنشئ لي مشروع نظام تسجيل حساب جديد وتسجيل دخول ولوحة تحكم بسيطة باستخدام PHP و SQLite PDO وكلمات مرور مشفرة.",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProjectBuilderScreen(
    aiViewModel: AiProjectBuilderViewModel,
    onBack: () -> Unit,
    onInstallGeneratedProject: (GeneratedPhpProject, WorkspaceTab) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val state by aiViewModel.uiState.collectAsStateWithLifecycle()
    val savedSessions by aiViewModel.savedSessions.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    LaunchedEffect(
        state.messages.size,
        state.messages.lastOrNull()?.text?.length,
        state.messages.lastOrNull()?.generatedProject?.files?.size,
    ) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    LiquidGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            // Single source of top inset ONLY; bottom composer handles navigationBars.union(ime) ONCE (zero keyboard gap!)
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                LiquidGlassTopBarContainer {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = IdeTextPrimary,
                        ),
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 8.dp)) {
                                LiquidGlassIconButton(
                                    onClick = onBack,
                                    size = 42.dp,
                                    modifier = Modifier.testTag("ai_builder_back_btn"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "رجوع",
                                        tint = IdeTextPrimary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        },
                        title = {
                            Column(modifier = Modifier.padding(start = 6.dp)) {
                                Text(
                                    text = "باني مشاريع PHP الذكي",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = IdeTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = state.modelTier.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiquidRimCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        actions = {
                            ConnectionHealthPill(
                                health = state.health,
                                onClick = {
                                    showDiagnostics = !showDiagnostics
                                    if (state.health.status == ConnectionStatus.IDLE || showDiagnostics) {
                                        aiViewModel.checkConnectionHealth()
                                    }
                                },
                            )
                            Spacer(Modifier.width(6.dp))
                            LiquidGlassIconButton(
                                onClick = { showHistorySheet = true },
                                size = 40.dp,
                                modifier = Modifier.testTag("ai_history_btn"),
                            ) {
                                if (savedSessions.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = LiquidRimBlue, contentColor = Color.White) {
                                                Text(savedSessions.size.coerceAtMost(99).toString())
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = "سجل المحادثات المحفوظة",
                                            tint = IdeTextPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "سجل المحادثات المحفوظة",
                                        tint = IdeTextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (state.messages.isNotEmpty()) {
                                Spacer(Modifier.width(6.dp))
                                LiquidGlassIconButton(
                                    onClick = { aiViewModel.startNewSession() },
                                    size = 40.dp,
                                    modifier = Modifier.testTag("ai_new_chat_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddComment,
                                        contentDescription = "محادثة جديدة",
                                        tint = LiquidRimCyan,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                        },
                    )

                    // Flat Glass Mode & Speed Engine Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AiChatMode.entries.forEach { mode ->
                            val selected = state.mode == mode
                            LiquidGlassChip(
                                label = mode.label,
                                selected = selected,
                                onClick = { aiViewModel.selectMode(mode) },
                                modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}"),
                            )
                        }

                        val isFastLite = state.modelTier == AiModelTier.FAST_LITE
                        LiquidGlassChip(
                            label = state.modelTier.shortLabel,
                            selected = true,
                            leadingIcon = if (isFastLite) Icons.Default.Bolt else Icons.Default.Speed,
                            accentColor = if (isFastLite) ServerEmerald else LiquidRimViolet,
                            onClick = {
                                val nextTier = if (isFastLite) AiModelTier.ADVANCED_FLASH else AiModelTier.FAST_LITE
                                aiViewModel.selectModelTier(nextTier)
                                onShowMessage("تم التبديل إلى ${nextTier.badgeLabel}")
                            },
                            modifier = Modifier.testTag("ai_model_tier_toggle"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp),
                ) {
                    ConnectionDiagnosticsBanner(
                        visible = showDiagnostics,
                        health = state.health,
                        onRetest = { aiViewModel.checkConnectionHealth() },
                        onDismiss = { showDiagnostics = false },
                    )

                    AnimatedVisibility(visible = state.statusBannerText != null) {
                        state.statusBannerText?.let { statusText ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                                    .liquidGlassSlab(
                                        cornerRadius = 16.dp,
                                        fillColor = LiquidGlassFillDense,
                                        rimWidth = 1.dp,
                                        rimAlpha = 0.65f,
                                        elevation = 4.dp,
                                        showTopLeftReflection = false,
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = LiquidRimCyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IdeTextPrimary,
                                    )
                                }
                            }
                        }
                    }

                    // Scrollable Conversation Thread
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("ai_chat_thread"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (state.messages.isEmpty()) {
                            item(key = "welcome_header") {
                                AiBuilderWelcomeCard(
                                    mode = state.mode,
                                    onPickPrompt = { prompt ->
                                        aiViewModel.selectMode(AiChatMode.PROJECT_BUILDER)
                                        aiViewModel.sendMessage(prompt, forceProjectBuild = true)
                                    },
                                )
                            }
                        }

                        items(state.messages, key = { it.id }) { msg ->
                            AiChatBubbleRow(
                                message = msg,
                                onStopGenerating = { aiViewModel.cancelGeneration() },
                                onCopyText = { text ->
                                    clipboard.setText(AnnotatedString(text))
                                    onShowMessage("تم نسخ النص إلى الحافظة")
                                },
                                onCopyFullProject = { proj ->
                                    clipboard.setText(AnnotatedString(AiProjectClipboardFormatter.formatFullProject(proj)))
                                    onShowMessage("تم نسخ كامل كود مشروع '${proj.name}' إلى الحافظة")
                                },
                                onCopySingleFile = { path, content ->
                                    clipboard.setText(AnnotatedString(content))
                                    onShowMessage("تم نسخ ملف $path")
                                },
                                onRunProjectInPhp = { proj ->
                                    onInstallGeneratedProject(proj, WorkspaceTab.PREVIEW)
                                },
                                onOpenProjectInEditor = { proj ->
                                    onInstallGeneratedProject(proj, WorkspaceTab.EDITOR)
                                },
                                onConfirmBuildProject = { idea ->
                                    aiViewModel.confirmBuildProject(idea)
                                },
                            )
                        }
                    }

                    // Error banner with Retry
                    AnimatedVisibility(visible = state.errorMessage != null) {
                        state.errorMessage?.let { err ->
                            Surface(
                                color = LogError.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, LogError.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                                    .testTag("ai_error_banner"),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = LogError,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = IdeTextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.lastFailedPrompt != null) {
                                        TextButton(onClick = { aiViewModel.retryLastPrompt() }) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("إعادة", color = LiquidRimCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Chat Composer — Flush 0px above IME keyboard (single union inset!)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LiquidGlassFillHeavy)
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            LiquidRimCyan.copy(alpha = 0.4f),
                                            LiquidRimBlue.copy(alpha = 0.35f),
                                            LiquidRimViolet.copy(alpha = 0.4f),
                                        ),
                                    ),
                                ),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidGlassTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = if (state.mode == AiChatMode.PROJECT_BUILDER) {
                                    "اطلب مشروع PHP (مثال: أنشئ نظام مكتبة بـ SQLite)..."
                                } else {
                                    "اكتب سؤالك البرمجي هنا..."
                                },
                                singleLine = false,
                                maxLines = 4,
                                cornerRadius = 20.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_chat_input"),
                            )

                            if (state.isGenerating) {
                                LiquidGlassPrimaryButton(
                                    onClick = { aiViewModel.cancelGeneration() },
                                    cornerRadius = 18.dp,
                                    accentStart = LogError,
                                    accentEnd = LogError,
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(50.dp)
                                        .testTag("ai_chat_stop_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Stop,
                                        contentDescription = "إيقاف التوليد",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                LiquidGlassPrimaryButton(
                                    onClick = {
                                        val prompt = inputText.trim()
                                        if (prompt.isNotEmpty()) {
                                            inputText = ""
                                            aiViewModel.sendMessage(prompt)
                                        }
                                    },
                                    enabled = inputText.isNotBlank(),
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(50.dp)
                                        .testTag("ai_chat_send_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "إرسال الطلب",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        AiChatHistorySheet(
            sessions = savedSessions,
            activeSessionId = state.activeSessionId,
            onSelectSession = { session -> aiViewModel.openSession(session) },
            onNewSession = { aiViewModel.startNewSession() },
            onDeleteSession = { id -> aiViewModel.deleteSession(id) },
            onClearAll = {
                aiViewModel.clearAllHistory()
                onShowMessage("تم مسح سجل المحادثات المحفوظة")
            },
            onDismiss = { showHistorySheet = false },
        )
    }
}

@Composable
private fun AiBuilderWelcomeCard(
    mode: AiChatMode,
    onPickPrompt: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlassSlab(
                                cornerRadius = 16.dp,
                                fillColor = LiquidGlassFillDense,
                                rimWidth = 1.2.dp,
                                rimAlpha = 0.85f,
                                elevation = 6.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "محرك سريع بـ Gemini 3.5 Flash-Lite",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                        )
                        Text(
                            text = mode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                        )
                    }
                }
                Text(
                    text = "يظهر الشرح والكود الملوّن لحظياً أثناء الكتابة المباشرة، مع فحص سرعة الاتصال وتحويل تلقائي عند التأخر وحفظ محلي لجميع محادثاتك ومشاريعك للعودة إليها لاحقاً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IdeTextSecondary,
                )
            }
        }

        Text(
            text = "أفكار سريعة للبدء الفوري",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = IdeTextSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        QUICK_PROJECT_PROMPTS.forEach { preset ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                rimAlpha = 0.50f,
                onClick = { onPickPrompt(preset.prompt) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = LiquidRimCyan,
                        modifier = Modifier.size(19.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = IdeTextPrimary,
                        )
                        Text(
                            text = preset.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                        )
                    }
                }
            }
        }
    }
}
