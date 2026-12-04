package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.php.engine.ServerRuntimeState
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidGlassTopBarContainer
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.sqlite.SqliteStarterPreset
import com.example.ui.sqlite.WorkspacePreviewMode
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.WorkspaceUiState
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

private enum class PreviewViewportMode(val label: String) {
    MOBILE("Mobile"),
    TABLET("Tablet"),
    DESKTOP("Desktop"),
}

private enum class DevToolsTab(val label: String) {
    CONSOLE("Console"),
    NETWORK("Network"),
    SOURCE("HTML"),
}

private data class DevToolsConsoleEntry(
    val id: Long,
    val level: String,
    val message: String,
    val source: String,
    val lineNumber: Int,
    val time: String,
)

private data class DevToolsNetworkEntry(
    val id: Long,
    val method: String,
    val url: String,
    val status: String,
    val isError: Boolean,
    val time: String,
)

internal fun sanitizePreviewHttpUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase()
    return when {
        scheme == "http" || scheme == "https" -> trimmed
        scheme == null && !trimmed.contains(':') -> "http://$trimmed"
        else -> null // Reject javascript:, file://, content://, intent://, data:, etc.
    }
}

private fun decodeJsStringResult(raw: String?): String {
    if (raw.isNullOrBlank() || raw == "null") return ""
    return runCatching {
        JSONArray("[$raw]").getString(0)
    }.getOrElse {
        raw.trim('"')
            .replace("\\n", "\n")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\u003C", "<")
            .replace("\\u003E", ">")
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewPane(
    state: WorkspaceUiState,
    serverState: ServerRuntimeState = ServerRuntimeState.Stopped,
    allowLanServer: Boolean = false,
    onToggleLanServer: (Boolean) -> Unit = {},
    onNavigateUrl: (String) -> Unit,
    onReload: () -> Unit,
    onStartServer: () -> Unit,
    onSelectPreviewMode: (WorkspacePreviewMode) -> Unit = {},
    onSelectSqliteFile: (String) -> Unit = {},
    onCreateSqliteDb: (String, SqliteStarterPreset) -> Unit = { _, _ -> },
    onRunActiveSql: () -> Unit = {},
    onQuickPreviewTable: (String) -> Unit = {},
    onOpenSqlEditorFile: () -> Unit = {},
    onOpenDatabaseManager: () -> Unit = {},
    onWebViewScroll: (scrollY: Int, oldScrollY: Int) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    var showCreateSqlDbDialog by remember { mutableStateOf(false) }
    var urlBarText by remember(state.previewUrl) { mutableStateOf(state.previewUrl) }
    var progress by remember { mutableIntStateOf(100) }
    var viewportMode by remember { mutableStateOf(PreviewViewportMode.MOBILE) }
    var webViewInitError by remember { mutableStateOf<String?>(null) }

    // Mini DevTools state
    var showDevTools by remember { mutableStateOf(false) }
    var activeDevToolsTab by remember { mutableStateOf(DevToolsTab.CONSOLE) }
    var consoleLogs by remember { mutableStateOf<List<DevToolsConsoleEntry>>(emptyList()) }
    var networkLogs by remember { mutableStateOf<List<DevToolsNetworkEntry>>(emptyList()) }
    var htmlSource by remember { mutableStateOf("") }
    var entrySeq by remember { mutableStateOf(0L) }

    // Use non-Compose AtomicReferences so AndroidView factory/update/onRelease never trigger
    // re-entrant Compose state mutations or destroy an attached WebView prematurely.
    val webViewHolder = remember { AtomicReference<WebView?>(null) }
    val lastLoadedRequest = remember { AtomicReference<Pair<String, Int>?>(null) }

    val runningLanUrl = (serverState as? ServerRuntimeState.Running)?.lanUrl
    val consoleErrorCount = remember(consoleLogs) {
        consoleLogs.count { it.level == "ERROR" }
    }
    val networkErrorCount = remember(networkLogs) {
        networkLogs.count { it.isError }
    }
    val totalDevToolsErrors = consoleErrorCount + networkErrorCount

    fun refreshHtmlSource() {
        val wv = webViewHolder.get() ?: return
        runCatching {
            wv.evaluateJavascript(
                "(function(){return document.documentElement ? document.documentElement.outerHTML : '';})()",
            ) { raw ->
                val decoded = decodeJsStringResult(raw)
                mainHandler.post { htmlSource = decoded }
            }
        }
    }

    LaunchedEffect(state.previewUrl, state.previewReloadNonce) {
        val safeTarget = sanitizePreviewHttpUrl(state.previewUrl)
        if (!safeTarget.isNullOrBlank()) {
            urlBarText = safeTarget
            val requestKey = safeTarget to state.previewReloadNonce
            if (lastLoadedRequest.get() != requestKey) {
                webViewHolder.get()?.let { wv ->
                    lastLoadedRequest.set(requestKey)
                    runCatching { wv.loadUrl(safeTarget) }
                }
            }
        }
    }

    fun applyViewport(mode: PreviewViewportMode) {
        viewportMode = mode
        val wide = mode != PreviewViewportMode.MOBILE
        webViewHolder.get()?.let { wv ->
            runCatching {
                wv.settings.useWideViewPort = wide
                wv.settings.loadWithOverviewMode = wide
                wv.settings.userAgentString = when (mode) {
                    PreviewViewportMode.DESKTOP ->
                        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
                    PreviewViewportMode.TABLET ->
                        "Mozilla/5.0 (Linux; Android 14; Pixel Tablet) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
                    PreviewViewportMode.MOBILE -> null
                }
                wv.reload()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        // Dual-Mode Preview Switcher: Web Preview (PHP/HTML) | SQL Live Preview (Local SQLite)
        Surface(
            color = LiquidGlassFillHeavy.copy(alpha = 0.72f),
            border = BorderStroke(0.6.dp, Color(0x285CCBFF)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WorkspacePreviewMode.entries.forEach { mode ->
                    val selected = state.previewMode == mode
                    val accent = if (mode == WorkspacePreviewMode.SQL) ServerEmerald else LiquidRimCyan
                    val icon = if (mode == WorkspacePreviewMode.SQL) Icons.Default.Storage else Icons.Default.Web
                    val tag = if (mode == WorkspacePreviewMode.SQL) "preview_mode_sql_btn" else "preview_mode_web_btn"
                    Surface(
                        color = if (selected) accent.copy(alpha = 0.22f) else LiquidGlassFillClear,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            if (selected) 1.2.dp else 0.8.dp,
                            if (selected) accent else Color(0x309FB2D9),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPreviewMode(mode) }
                            .testTag(tag),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) accent else IdeTextSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = mode.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) IdeTextPrimary else IdeTextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (state.previewMode == WorkspacePreviewMode.SQL) {
            SqlLivePreviewPane(
                state = state,
                onSelectDbFile = onSelectSqliteFile,
                onCreateLocalDb = { showCreateSqlDbDialog = true },
                onRunActiveSql = onRunActiveSql,
                onQuickPreviewTable = onQuickPreviewTable,
                onOpenSqlEditorFile = onOpenSqlEditorFile,
                onOpenFullDatabaseManager = onOpenDatabaseManager,
            )
            if (showCreateSqlDbDialog) {
                CreateSqliteDatabaseDialog(
                    onDismiss = { showCreateSqlDbDialog = false },
                    onCreate = { dbName, preset ->
                        showCreateSqlDbDialog = false
                        onCreateSqliteDb(dbName, preset)
                    },
                )
            }
            return
        }

        LiquidGlassTopBarContainer {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LiquidGlassIconButton(
                        onClick = {
                            runCatching {
                                webViewHolder.get()?.let { if (it.canGoBack()) it.goBack() }
                            }
                        },
                        size = 36.dp,
                        cornerRadius = 12.dp,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع بالمتصفح",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    LiquidGlassIconButton(
                        onClick = {
                            runCatching {
                                webViewHolder.get()?.let { if (it.canGoForward()) it.goForward() }
                            }
                        },
                        size = 36.dp,
                        cornerRadius = 12.dp,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "تقدم بالمتصفح",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    LiquidGlassIconButton(
                        onClick = {
                            val wv = webViewHolder.get()
                            if (wv != null) {
                                runCatching { wv.reload() }.onFailure { onReload() }
                            } else {
                                onReload()
                            }
                        },
                        size = 36.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.testTag("preview_refresh_btn"),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "تحديث المعاينة",
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LiquidGlassTextField(
                            value = urlBarText,
                            onValueChange = { urlBarText = it },
                            placeholder = "http://127.0.0.1:8080/",
                            singleLine = true,
                            cornerRadius = 14.dp,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = IdeTextPrimary,
                            ),
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (state.previewUrl.isNotBlank()) ServerEmerald else IdeTextMuted),
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    sanitizePreviewHttpUrl(urlBarText)?.let { onNavigateUrl(it) }
                                },
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    LiquidGlassIconButton(
                        onClick = {
                            val next = when (viewportMode) {
                                PreviewViewportMode.MOBILE -> PreviewViewportMode.TABLET
                                PreviewViewportMode.TABLET -> PreviewViewportMode.DESKTOP
                                PreviewViewportMode.DESKTOP -> PreviewViewportMode.MOBILE
                            }
                            applyViewport(next)
                        },
                        size = 36.dp,
                        cornerRadius = 12.dp,
                        isActive = viewportMode != PreviewViewportMode.MOBILE,
                        modifier = Modifier.testTag("preview_viewport_btn"),
                    ) {
                        Icon(
                            imageVector = when (viewportMode) {
                                PreviewViewportMode.MOBILE -> Icons.Default.PhoneAndroid
                                PreviewViewportMode.TABLET -> Icons.Default.TabletMac
                                PreviewViewportMode.DESKTOP -> Icons.Default.DesktopWindows
                            },
                            contentDescription = "تبديل وضع العرض (${viewportMode.label})",
                            tint = if (viewportMode == PreviewViewportMode.MOBILE) IdeTextSecondary else LiquidRimCyan,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    LiquidGlassIconButton(
                        onClick = {
                            val safeUrl = sanitizePreviewHttpUrl(urlBarText)
                            if (safeUrl != null) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                }
                            }
                        },
                        size = 36.dp,
                        cornerRadius = 12.dp,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "فتح بالمتصفح الخارجي",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Compact DevTools + Wi-Fi LAN + Viewport strip
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Mini DevTools toggle button with live error counter
                            Surface(
                                onClick = {
                                    showDevTools = !showDevTools
                                    if (showDevTools) refreshHtmlSource()
                                },
                                color = if (showDevTools) {
                                    LiquidRimCyan.copy(alpha = 0.22f)
                                } else if (totalDevToolsErrors > 0) {
                                    LogError.copy(alpha = 0.16f)
                                } else {
                                    LiquidGlassFillClear
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        showDevTools -> LiquidRimCyan
                                        totalDevToolsErrors > 0 -> LogError.copy(alpha = 0.7f)
                                        else -> Color(0x389FB2D9)
                                    },
                                ),
                                modifier = Modifier.testTag("preview_devtools_toggle_btn"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Default.BugReport,
                                        contentDescription = "أدوات المطورين",
                                        tint = if (totalDevToolsErrors > 0) LogError else LiquidRimCyan,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (totalDevToolsErrors > 0) "DevTools ($totalDevToolsErrors)" else "DevTools",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (totalDevToolsErrors > 0) LogError else IdeTextPrimary,
                                    )
                                }
                            }

                            // Wi-Fi LAN Preview toggle pill
                            Surface(
                                onClick = { onToggleLanServer(!allowLanServer) },
                                color = if (allowLanServer) ServerEmerald.copy(alpha = 0.18f) else LiquidGlassFillClear,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (allowLanServer) ServerEmerald.copy(alpha = 0.7f) else Color(0x389FB2D9),
                                ),
                                modifier = Modifier.testTag("preview_lan_toggle_btn"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (allowLanServer) Icons.Default.Wifi else Icons.Default.WifiOff,
                                        contentDescription = "معاينة عبر شبكة Wi-Fi",
                                        tint = if (allowLanServer) ServerEmerald else IdeTextMuted,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "LAN",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (allowLanServer) ServerEmerald else IdeTextSecondary,
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PreviewViewportMode.entries.forEach { mode ->
                                LiquidGlassChip(
                                    label = mode.label,
                                    selected = viewportMode == mode,
                                    accentColor = LiquidRimViolet,
                                    onClick = { applyViewport(mode) },
                                )
                            }
                        }
                    }
                }

                // Active Wi-Fi LAN URL strip when enabled and server is running
                AnimatedVisibility(visible = allowLanServer && !runningLanUrl.isNullOrBlank()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ServerEmerald.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("preview_lan_url_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Wifi, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(14.dp))
                                Text(
                                    text = runningLanUrl.orEmpty(),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ServerEmerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = {
                                        runningLanUrl?.let { clipboard.setText(AnnotatedString(it)) }
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "نسخ رابط الشبكة", tint = ServerEmerald, modifier = Modifier.size(14.dp))
                                }
                                IconButton(
                                    onClick = {
                                        runningLanUrl?.let { url ->
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, url)
                                            }
                                            runCatching { context.startActivity(Intent.createChooser(share, "مشاركة رابط المعاينة")) }
                                        }
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "مشاركة رابط الشبكة", tint = ServerEmerald, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { (progress.coerceIn(0, 100)) / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = LiquidRimCyan,
                trackColor = LiquidGlassFillClear,
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.previewUrl.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.widthIn(max = 400.dp),
                        cornerRadius = 28.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                "الخادم غير مشغل بعد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                            Text(
                                "شغّل خادم PHP 8.3 المحلي لمعاينة صفحات المشروع مباشرة داخل DevTools.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                            LiquidGlassPrimaryButton(
                                onClick = onStartServer,
                                cornerRadius = 18.dp,
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تشغيل الخادم الآن", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (webViewInitError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.widthIn(max = 400.dp),
                        cornerRadius = 28.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                "تعذر تشغيل متصفح المعاينة الداخلي",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                            Text(
                                webViewInitError ?: "تأكد من تفعيل Android System WebView أو افتح المعاينة في المتصفح الخارجي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                            LiquidGlassPrimaryButton(
                                onClick = {
                                    val safeUrl = sanitizePreviewHttpUrl(urlBarText)
                                    if (safeUrl != null) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                        }
                                    }
                                },
                                cornerRadius = 18.dp,
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("فتح بالمتصفح الخارجي", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("preview_webview"),
                    factory = { ctx ->
                        val container = FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                        val created = runCatching {
                            WebView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                runCatching {
                                    val cm = CookieManager.getInstance()
                                    cm.setAcceptCookie(true)
                                    cm.setAcceptThirdPartyCookies(this, true)
                                }

                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                                setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                                    onWebViewScroll(scrollY, oldScrollY)
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                        val scheme = request?.url?.scheme?.lowercase()
                                        return scheme != "http" && scheme != "https"
                                    }

                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): WebResourceResponse? {
                                        val reqUrl = request?.url?.toString()
                                        val method = request?.method ?: "GET"
                                        if (!reqUrl.isNullOrBlank()) {
                                            val now = timeFmt.format(Date())
                                            mainHandler.post {
                                                entrySeq += 1
                                                val item = DevToolsNetworkEntry(
                                                    id = entrySeq,
                                                    method = method,
                                                    url = reqUrl,
                                                    status = "REQ",
                                                    isError = false,
                                                    time = now,
                                                )
                                                networkLogs = (networkLogs + item).takeLast(120)
                                            }
                                        }
                                        return super.shouldInterceptRequest(view, request)
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?,
                                    ) {
                                        val reqUrl = request?.url?.toString() ?: ""
                                        val code = errorResponse?.statusCode ?: 500
                                        val now = timeFmt.format(Date())
                                        mainHandler.post {
                                            entrySeq += 1
                                            val item = DevToolsNetworkEntry(
                                                id = entrySeq,
                                                method = request?.method ?: "GET",
                                                url = reqUrl,
                                                status = "HTTP $code",
                                                isError = true,
                                                time = now,
                                            )
                                            networkLogs = (networkLogs + item).takeLast(120)
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        val reqUrl = request?.url?.toString() ?: ""
                                        val desc = error?.description?.toString() ?: "Error"
                                        val now = timeFmt.format(Date())
                                        mainHandler.post {
                                            entrySeq += 1
                                            val item = DevToolsNetworkEntry(
                                                id = entrySeq,
                                                method = request?.method ?: "GET",
                                                url = reqUrl,
                                                status = desc,
                                                isError = true,
                                                time = now,
                                            )
                                            networkLogs = (networkLogs + item).takeLast(120)
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (!url.isNullOrBlank()) {
                                            view?.post { urlBarText = url }
                                        }
                                        view?.evaluateJavascript(
                                            "(function(){return document.documentElement ? document.documentElement.outerHTML : '';})()",
                                        ) { raw ->
                                            val decoded = decodeJsStringResult(raw)
                                            mainHandler.post { htmlSource = decoded }
                                        }
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        val clamped = newProgress.coerceIn(0, 100)
                                        view?.post { progress = clamped }
                                    }

                                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                        if (consoleMessage != null) {
                                            val level = when (consoleMessage.messageLevel()) {
                                                ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                                                ConsoleMessage.MessageLevel.WARNING -> "WARN"
                                                ConsoleMessage.MessageLevel.DEBUG -> "DEBUG"
                                                else -> "LOG"
                                            }
                                            val msg = consoleMessage.message().orEmpty()
                                            val src = consoleMessage.sourceId().orEmpty().substringAfterLast('/')
                                            val line = consoleMessage.lineNumber()
                                            val now = timeFmt.format(Date())
                                            mainHandler.post {
                                                entrySeq += 1
                                                val entry = DevToolsConsoleEntry(
                                                    id = entrySeq,
                                                    level = level,
                                                    message = msg,
                                                    source = src,
                                                    lineNumber = line,
                                                    time = now,
                                                )
                                                consoleLogs = (consoleLogs + entry).takeLast(150)
                                            }
                                        }
                                        return super.onConsoleMessage(consoleMessage)
                                    }
                                }
                                webViewHolder.set(this)
                                sanitizePreviewHttpUrl(state.previewUrl)?.let { initialUrl ->
                                    lastLoadedRequest.set(initialUrl to state.previewReloadNonce)
                                    loadUrl(initialUrl)
                                }
                            }
                        }
                        created.onSuccess { wv ->
                            container.addView(wv)
                        }.onFailure { err ->
                            container.post {
                                webViewInitError = err.localizedMessage ?: "تعذر تهيئة مكون WebView على هذا الجهاز."
                            }
                        }
                        container
                    },
                    update = { container ->
                        val wv = container.getChildAt(0) as? WebView
                        if (wv != null) {
                            webViewHolder.set(wv)
                            val safeTarget = sanitizePreviewHttpUrl(state.previewUrl)
                            val requestKey = safeTarget?.let { it to state.previewReloadNonce }
                            if (safeTarget != null && requestKey != null && lastLoadedRequest.get() != requestKey) {
                                lastLoadedRequest.set(requestKey)
                                runCatching { wv.loadUrl(safeTarget) }
                            }
                        }
                    },
                    onRelease = { container ->
                        val wv = (container.getChildAt(0) as? WebView) ?: webViewHolder.get()
                        webViewHolder.set(null)
                        lastLoadedRequest.set(null)
                        if (wv != null) {
                            runCatching {
                                wv.stopLoading()
                                wv.webViewClient = WebViewClient()
                                wv.webChromeClient = null
                                wv.loadUrl("about:blank")
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                wv.removeAllViews()
                                wv.destroy()
                            }
                        }
                    },
                )
            }
        }

        // Collapsible Mini DevTools Drawer (Console / Network / Live HTML Source)
        AnimatedVisibility(visible = showDevTools) {
            Surface(
                color = LiquidGlassFillHeavy,
                border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .testTag("preview_devtools_drawer"),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(LiquidGlassFillDense)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DevToolsTab.entries.forEach { tab ->
                                    val countBadge = when (tab) {
                                        DevToolsTab.CONSOLE -> if (consoleLogs.isNotEmpty()) " (${consoleLogs.size})" else ""
                                        DevToolsTab.NETWORK -> if (networkLogs.isNotEmpty()) " (${networkLogs.size})" else ""
                                        DevToolsTab.SOURCE -> ""
                                    }
                                    val selected = activeDevToolsTab == tab
                                    Surface(
                                        onClick = {
                                            activeDevToolsTab = tab
                                            if (tab == DevToolsTab.SOURCE) refreshHtmlSource()
                                        },
                                        color = if (selected) LiquidRimCyan.copy(alpha = 0.22f) else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp),
                                        border = if (selected) BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.6f)) else null,
                                        modifier = Modifier.testTag("devtools_tab_${tab.name.lowercase()}"),
                                    ) {
                                        Text(
                                            text = "${tab.label}$countBadge",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) LiquidRimCyan else IdeTextSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (activeDevToolsTab == DevToolsTab.SOURCE) {
                                    IconButton(
                                        onClick = { refreshHtmlSource() },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "تحديث مصدر HTML", tint = LiquidRimCyan, modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (htmlSource.isNotEmpty()) clipboard.setText(AnnotatedString(htmlSource))
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "نسخ مصدر HTML", tint = IdeTextSecondary, modifier = Modifier.size(15.dp))
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            if (activeDevToolsTab == DevToolsTab.CONSOLE) consoleLogs = emptyList()
                                            else networkLogs = emptyList()
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(Icons.Default.DeleteSweep, contentDescription = "مسح السجل", tint = IdeTextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                IconButton(
                                    onClick = { showDevTools = false },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "إغلاق أدوات المطورين", tint = IdeTextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Color(0x339FB2D9))

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        when (activeDevToolsTab) {
                            DevToolsTab.CONSOLE -> {
                                if (consoleLogs.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "لا توجد رسائل Console أو أخطاء JavaScript حتى الآن",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IdeTextMuted,
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        items(consoleLogs.asReversed(), key = { it.id }) { entry ->
                                            val accent = when (entry.level) {
                                                "ERROR" -> LogError
                                                "WARN" -> Color(0xFFF59E0B)
                                                else -> LiquidRimCyan
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(accent.copy(alpha = 0.08f))
                                                    .clickable { clipboard.setText(AnnotatedString(entry.message)) }
                                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.Top,
                                            ) {
                                                Text(
                                                    text = entry.level,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accent,
                                                )
                                                Text(
                                                    text = entry.message,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 11.sp,
                                                    color = IdeTextPrimary,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = if (entry.source.isNotBlank()) "${entry.source}:${entry.lineNumber}" else entry.time,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 9.5.sp,
                                                    color = IdeTextMuted,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            DevToolsTab.NETWORK -> {
                                if (networkLogs.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "لا توجد طلبات شبكة مسجلة بعد — أعد تحميل الصفحة للرصد",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IdeTextMuted,
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        items(networkLogs.asReversed(), key = { it.id }) { entry ->
                                            val badgeColor = if (entry.isError) LogError else ServerEmerald
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(badgeColor.copy(alpha = 0.08f))
                                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = entry.method,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LiquidRimCyan,
                                                )
                                                Text(
                                                    text = entry.status,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor,
                                                )
                                                Text(
                                                    text = entry.url,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.5.sp,
                                                    color = IdeTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = entry.time,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 9.5.sp,
                                                    color = IdeTextMuted,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            DevToolsTab.SOURCE -> {
                                if (htmlSource.isBlank()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "جاري قراءة مصدر HTML للصفحة...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IdeTextMuted,
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .horizontalScroll(rememberScrollState())
                                            .padding(8.dp),
                                    ) {
                                        Text(
                                            text = htmlSource.take(25_000),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.5.sp,
                                            lineHeight = 15.sp,
                                            color = IdeTextPrimary,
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
}
