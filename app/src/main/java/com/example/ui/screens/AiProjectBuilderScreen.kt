package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiChatMode
import com.example.ai.AiModelTier
import com.example.ai.AiProjectBuilderViewModel
import com.example.ai.AiProjectClipboardFormatter
import com.example.ai.ConnectionStatus
import com.example.ai.GeneratedPhpProject
import com.example.ai.ProAiCodeContext
import com.example.ai.ProAiExportHelper
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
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
    val icon: ImageVector,
    val accent: Color,
    val prompt: String,
)

private val QUICK_PROJECT_PROMPTS = listOf(
    QuickProjectPrompt(
        title = "نظام مهام SQLite",
        subtitle = "إضافة وحذف وإنجاز المهام محلياً",
        icon = Icons.Default.CheckCircle,
        accent = ServerEmerald,
        prompt = "أنشئ لي مشروع نظام إدارة مهام (To-Do) خفيف وسريع بـ PHP و SQLite PDO مع تصميم عربي داكن حديث وإضافة وحذف وتبديل حالة المهام.",
    ),
    QuickProjectPrompt(
        title = "متجر وسلة مشتريات",
        subtitle = "منتجات وسلة تفاعلية بالجلسات",
        icon = Icons.Default.ShoppingBag,
        accent = LiquidRimCyan,
        prompt = "أنشئ لي مشروع متجر إلكتروني خفيف بـ PHP يحتوي على صفحة منتجات وسلة مشتريات بالجلسات وحساب المجموع النهائي بتصميم أنيق.",
    ),
    QuickProjectPrompt(
        title = "حاسبة فواتير وضريبة",
        subtitle = "بنود وخصم وضريبة جاهزة للطباعة",
        icon = Icons.Default.ReceiptLong,
        accent = Color(0xFFF59E0B),
        prompt = "أنشئ لي مشروع حاسبة فواتير بـ PHP مع إمكانية إضافة بنود وحساب الخصم وضريبة القيمة المضافة وعرض الفاتورة الجاهزة للطباعة.",
    ),
    QuickProjectPrompt(
        title = "تسجيل دخول ولوحة تحكم",
        subtitle = "حسابات آمنة بـ SQLite PDO",
        icon = Icons.Default.Lock,
        accent = LiquidRimViolet,
        prompt = "أنشئ لي مشروع نظام تسجيل حساب جديد وتسجيل دخول ولوحة تحكم بسيطة باستخدام PHP و SQLite PDO وكلمات مرور مشفرة.",
    ),
)

@Composable
fun AiProjectBuilderScreen(
    aiViewModel: AiProjectBuilderViewModel,
    onBack: () -> Unit,
    onInstallGeneratedProject: (GeneratedPhpProject, WorkspaceTab) -> Unit,
    onShowMessage: (String) -> Unit,
    embeddedInHub: Boolean = false,
    codeContext: ProAiCodeContext? = null,
) {
    val context = LocalContext.current
    val state by aiViewModel.uiState.collectAsStateWithLifecycle()
    val savedSessions by aiViewModel.savedSessions.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    var inputText by remember { mutableStateOf("") }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showConnectionSettingsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var projectPendingDownload by remember { mutableStateOf<GeneratedPhpProject?>(null) }
    var filePendingDownload by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(state.health.status, state.health.technicalErrorDetail) {
        if (state.health.status == ConnectionStatus.ERROR && !state.health.technicalErrorDetail.isNullOrBlank()) {
            showDiagnostics = true
        }
    }

    LaunchedEffect(codeContext) {
        if (codeContext != null) {
            aiViewModel.updateCodeContext(codeContext)
        }
    }

    // Zero-permission Android Photo/Video Picker (Google Play policy compliant)
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            aiViewModel.attachFileFromUri(uri = uri) { msg -> onShowMessage(msg) }
        }
    }

    // Zero-permission SAF Document Picker for ZIP archives & text/code files
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            aiViewModel.attachFileFromUri(uri = uri) { msg -> onShowMessage(msg) }
        }
    }

    // SAF Download launcher for saving generated project as ZIP
    val zipDownloader = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val project = projectPendingDownload
        projectPendingDownload = null
        if (uri != null && project != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ProAiExportHelper.writeProjectZip(project, out)
                }
            }.onSuccess {
                onShowMessage("تم حفظ المشروع '${project.name}' كملف ZIP بنجاح")
            }.onFailure {
                onShowMessage("تعذر حفظ ملف ZIP")
            }
        }
    }

    // SAF Download launcher for saving an individual generated file
    val singleFileDownloader = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val pending = filePendingDownload
        filePendingDownload = null
        if (uri != null && pending != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pending.second.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onShowMessage("تم حفظ الملف ${pending.first} بنجاح")
            }.onFailure {
                onShowMessage("تعذر حفظ الملف")
            }
        }
    }

    LaunchedEffect(
        state.messages.size,
        state.messages.lastOrNull()?.text?.length,
        state.messages.lastOrNull()?.generatedProject?.files?.size,
    ) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val screenContent: @Composable () -> Unit = {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                LiquidGlassTopBarContainer(applyStatusBarPadding = true) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!embeddedInHub) {
                                LiquidGlassIconButton(
                                    onClick = onBack,
                                    size = 38.dp,
                                    cornerRadius = 13.dp,
                                    modifier = Modifier.testTag("ai_builder_back_btn"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "رجوع",
                                        tint = IdeTextPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // ProAi Brand Emblem + Title
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    LiquidRimCyan.copy(alpha = 0.25f),
                                                    LiquidRimBlue.copy(alpha = 0.28f),
                                                    LiquidRimViolet.copy(alpha = 0.25f),
                                                ),
                                            ),
                                        )
                                        .border(
                                            1.2.dp,
                                            Brush.linearGradient(listOf(LiquidRimCyan, LiquidRimViolet)),
                                            RoundedCornerShape(12.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "شعار ProAi",
                                        tint = LiquidRimCyan,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = "ProAi",
                                                style = TextStyle(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 17.sp,
                                                    brush = Brush.horizontalGradient(
                                                        listOf(LiquidRimCyan, Color(0xFFA5B4FC), LiquidRimViolet),
                                                    ),
                                                ),
                                                modifier = Modifier.testTag("pro_ai_brand_title"),
                                            )
                                        }
                                        Surface(
                                            color = ServerEmerald.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(100.dp),
                                            border = BorderStroke(0.8.dp, ServerEmerald.copy(alpha = 0.5f)),
                                        ) {
                                            Text(
                                                text = "PHP Studio",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ServerEmerald,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = state.modelTier.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.5.sp,
                                        color = IdeTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            ConnectionHealthPill(
                                health = state.health,
                                onClick = {
                                    showDiagnostics = !showDiagnostics
                                    if (state.health.status == ConnectionStatus.IDLE) {
                                        aiViewModel.checkConnectionHealth(isExplicitRetry = false)
                                    }
                                },
                            )

                            LiquidGlassIconButton(
                                onClick = { showHistorySheet = true },
                                size = 38.dp,
                                cornerRadius = 13.dp,
                                modifier = Modifier.testTag("ai_history_btn"),
                            ) {
                                if (savedSessions.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = LiquidRimBlue, contentColor = Color.White) {
                                                Text(savedSessions.size.coerceAtMost(99).toString(), fontSize = 9.sp)
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = "سجل محادثات ProAi",
                                            tint = IdeTextPrimary,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "سجل محادثات ProAi",
                                        tint = IdeTextSecondary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }

                            if (state.messages.isNotEmpty()) {
                                LiquidGlassIconButton(
                                    onClick = { aiViewModel.startNewSession() },
                                    size = 38.dp,
                                    cornerRadius = 13.dp,
                                    modifier = Modifier.testTag("ai_new_chat_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddComment,
                                        contentDescription = "محادثة جديدة مع ProAi",
                                        tint = LiquidRimCyan,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }

                        // Sleek Mode & Engine Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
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
                                    onShowMessage("تم تبديل محرك ProAi إلى ${nextTier.badgeLabel}")
                                },
                                modifier = Modifier.testTag("ai_model_tier_toggle"),
                            )
                        }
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
                        onRetest = { aiViewModel.checkConnectionHealth(isExplicitRetry = true) },
                        onOpenConnectionSettings = { showConnectionSettingsSheet = true },
                        onCopyTechnicalError = { _ ->
                            clipboard.setText(AnnotatedString(aiViewModel.buildDiagnosticClipboardReport()))
                            onShowMessage("تم نسخ تقرير الخطأ التقني إلى الحافظة")
                        },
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
                                        imageVector = Icons.Default.AutoAwesome,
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

                    // Scrollable Conversation Thread (includes Structured Errors & Context Suggestions at top so composer stays pinned)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("ai_chat_thread"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (state.structuredErrors.isNotEmpty()) {
                            item(key = "structured_errors_card") {
                                ProAiStructuredErrorsCard(
                                    errors = state.structuredErrors,
                                    onFixError = { errItem -> aiViewModel.sendFixForError(errItem) },
                                    onRetryCloud = if (state.lastFailedPrompt != null) ({ aiViewModel.retryLastPrompt() }) else null,
                                    onDismissCloudError = if (state.errorMessage != null) ({ aiViewModel.dismissError() }) else null,
                                )
                            }
                        }

                        if (!state.codeContext?.activeFilePath.isNullOrBlank() && state.smartSuggestions.isNotEmpty()) {
                            item(key = "context_suggestions_strip") {
                                ProAiContextSuggestionsStrip(
                                    activeFilePath = state.codeContext?.activeFilePath,
                                    includeContext = state.includeCodeContext,
                                    suggestions = state.smartSuggestions,
                                    onToggleIncludeContext = { aiViewModel.toggleIncludeCodeContext() },
                                    onPickSuggestion = { suggestion ->
                                        aiViewModel.selectMode(if (suggestion.forceBuild) AiChatMode.PROJECT_BUILDER else AiChatMode.QUICK_CHAT)
                                        aiViewModel.sendMessage(suggestion.prompt, forceProjectBuild = suggestion.forceBuild)
                                    },
                                )
                            }
                        }

                        if (state.messages.isEmpty()) {
                            item(key = "welcome_header") {
                                ProAiHeroWelcome(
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
                                onDownloadProjectZip = { proj ->
                                    projectPendingDownload = proj
                                    val safeName = proj.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_').ifBlank { "proai_project" }
                                    zipDownloader.launch("$safeName.zip")
                                },
                                onDownloadSingleFile = { path, content ->
                                    filePendingDownload = path to content
                                    singleFileDownloader.launch(path.substringAfterLast('/'))
                                },
                                onConfirmBuildProject = { idea ->
                                    aiViewModel.confirmBuildProject(idea)
                                },
                            )
                        }
                    }

                    // Elevated Floating Glass Composer with Multimodal Upload Pickers
                    val composerModifier = if (embeddedInHub) {
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (isImeVisible) 0.dp else 94.dp)
                            .windowInsetsPadding(WindowInsets.ime)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .background(LiquidGlassFillHeavy)
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    }

                    Column(modifier = composerModifier) {
                        if (!embeddedInHub) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                LiquidRimCyan.copy(alpha = 0.45f),
                                                LiquidRimBlue.copy(alpha = 0.38f),
                                                LiquidRimViolet.copy(alpha = 0.45f),
                                            ),
                                        ),
                                    ),
                            )
                        }

                        ProAiPendingAttachmentsRow(
                            attachments = state.pendingAttachments,
                            isProcessing = state.isProcessingAttachment,
                            onRemove = { id -> aiViewModel.removePendingAttachment(id) },
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Upload Images / Video (Zero-Permission Photo Picker)
                            LiquidGlassIconButton(
                                onClick = {
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                    )
                                },
                                size = 44.dp,
                                cornerRadius = 16.dp,
                                modifier = Modifier.testTag("pro_ai_attach_media_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PermMedia,
                                    contentDescription = "رفع صورة أو فيديو لـ ProAi",
                                    tint = LiquidRimViolet,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            // Upload ZIP Archives, PHP/HTML/CSS/JS/SQL/Text Files (SAF OpenDocument)
                            LiquidGlassIconButton(
                                onClick = {
                                    filePicker.launch(
                                        arrayOf(
                                            "application/zip",
                                            "application/x-zip-compressed",
                                            "text/*",
                                            "application/json",
                                            "application/javascript",
                                            "application/octet-stream",
                                            "*/*",
                                        ),
                                    )
                                },
                                size = 44.dp,
                                cornerRadius = 16.dp,
                                modifier = Modifier.testTag("pro_ai_attach_file_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = "رفع ملف مضغوط ZIP أو نصي لـ ProAi",
                                    tint = LiquidRimCyan,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            LiquidGlassTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = if (state.mode == AiChatMode.PROJECT_BUILDER) {
                                    "اطلب من ProAi أو أرفق ZIP/صورة/فيديو..."
                                } else {
                                    "اسأل ProAi أو أرفق ملفاً للتحليل..."
                                },
                                singleLine = false,
                                maxLines = 4,
                                cornerRadius = 22.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_chat_input"),
                            )

                            val canSend = inputText.isNotBlank() || state.pendingAttachments.isNotEmpty()
                            if (state.isGenerating) {
                                LiquidGlassPrimaryButton(
                                    onClick = { aiViewModel.cancelGeneration() },
                                    cornerRadius = 18.dp,
                                    accentStart = LogError,
                                    accentEnd = LogError,
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(48.dp)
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
                                        if (prompt.isNotEmpty() || state.pendingAttachments.isNotEmpty()) {
                                            inputText = ""
                                            aiViewModel.sendMessage(prompt)
                                        }
                                    },
                                    enabled = canSend,
                                    cornerRadius = 18.dp,
                                    accentStart = LiquidRimCyan,
                                    accentEnd = LiquidRimViolet,
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("ai_chat_send_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "إرسال إلى ProAi",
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

    if (embeddedInHub) {
        Box(modifier = Modifier.fillMaxSize()) {
            screenContent()
        }
    } else {
        LiquidGlassBackdrop {
            screenContent()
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
                onShowMessage("تم مسح سجل محادثات ProAi")
            },
            onDismiss = { showHistorySheet = false },
        )
    }

    if (showConnectionSettingsSheet) {
        ProAiConnectionSettingsSheet(
            health = state.health,
            selectedTier = state.modelTier,
            initialCustomDebugToken = aiViewModel.getSavedCustomDebugToken(),
            onSelectTier = { tier ->
                aiViewModel.selectModelTier(tier)
                aiViewModel.checkConnectionHealth(isExplicitRetry = true)
            },
            onRetestConnection = { aiViewModel.checkConnectionHealth(isExplicitRetry = true) },
            onCopyFullReport = {
                clipboard.setText(AnnotatedString(aiViewModel.buildDiagnosticClipboardReport()))
                onShowMessage("تم نسخ التقرير التشخيصي الكامل إلى الحافظة")
            },
            onGeneratePhoneDebugToken = {
                val token = aiViewModel.generateAndActivatePhoneDebugToken()
                clipboard.setText(AnnotatedString(token))
                onShowMessage("تم توليد ونسخ رمز App Check Debug — أضفه في لوحة Firebase ثم اضغط فحص")
                token
            },
            onCopyDebugToken = { token ->
                clipboard.setText(AnnotatedString(token))
                onShowMessage("تم نسخ رمز App Check Debug إلى الحافظة")
            },
            onApplyCustomDebugToken = { token -> aiViewModel.applyCustomAppCheckDebugToken(token) },
            onClearCustomDebugToken = { aiViewModel.clearCustomAppCheckDebugToken() },
            onShowMessage = onShowMessage,
            onDismiss = { showConnectionSettingsSheet = false },
        )
    }
}

@Composable
private fun ProAiHeroWelcome(
    mode: AiChatMode,
    onPickPrompt: (String) -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pro_ai_halo")
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pro_ai_halo_scale",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Luxury Ambient ProAi Emblem Hero Card
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 30.dp,
            isHighlighted = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        LiquidRimCyan.copy(alpha = 0.30f),
                                        LiquidRimViolet.copy(alpha = 0.14f),
                                        Color.Transparent,
                                    ),
                                ),
                                radius = (size.minDimension * 0.72f) * haloScale,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .scale(haloScale.coerceIn(0.97f, 1.03f))
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        LiquidRimCyan.copy(alpha = 0.28f),
                                        LiquidRimBlue.copy(alpha = 0.34f),
                                        LiquidRimViolet.copy(alpha = 0.30f),
                                    ),
                                ),
                            )
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(listOf(LiquidRimCyan, LiquidRimViolet)),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "ProAi",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "ProAi",
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            brush = Brush.horizontalGradient(
                                listOf(LiquidRimCyan, Color(0xFFC4B5FD), LiquidRimViolet),
                            ),
                        ),
                    )
                }

                Text(
                    text = "مساعدك الاحترافي لبناء وتطوير مشاريع PHP 8.3 وSQLite لحظياً",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = IdeTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = IdeTextSecondary,
                    textAlign = TextAlign.Center,
                )

                // Capability Badges Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    listOf(
                        "بناء مشاريع كاملة" to LiquidRimCyan,
                        "كتابة كود لحظي" to ServerEmerald,
                        "تعديل وإصلاح ذكي" to LiquidRimViolet,
                    ).forEach { (label, accent) ->
                        Surface(
                            color = accent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(100.dp),
                            border = BorderStroke(0.8.dp, accent.copy(alpha = 0.42f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Code, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IdeTextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ابدأ بفكرة سريعة",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = IdeTextPrimary,
            )
            Text(
                text = "اضغط للتوليد الفوري",
                style = MaterialTheme.typography.labelSmall,
                color = LiquidRimCyan,
            )
        }

        // Sleek 2x2 Visual Prompt Grid
        QUICK_PROJECT_PROMPTS.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { preset ->
                    LiquidGlassCard(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 22.dp,
                        rimAlpha = 0.55f,
                        onClick = { onPickPrompt(preset.prompt) },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(preset.accent.copy(alpha = 0.16f))
                                    .border(1.dp, preset.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = preset.icon,
                                    contentDescription = null,
                                    tint = preset.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = IdeTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
