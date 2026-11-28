package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidGlassTopBarContainer
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.WorkspaceUiState

private enum class PreviewViewportMode(val label: String) {
    MOBILE("Mobile"),
    TABLET("Tablet"),
    DESKTOP("Desktop"),
}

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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewPane(
    state: WorkspaceUiState,
    onNavigateUrl: (String) -> Unit,
    onReload: () -> Unit,
    onStartServer: () -> Unit,
) {
    val context = LocalContext.current
    var urlBarText by remember(state.previewUrl) { mutableStateOf(state.previewUrl) }
    var progress by remember { mutableIntStateOf(100) }
    var viewportMode by remember { mutableStateOf(PreviewViewportMode.MOBILE) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Prevent WebView memory/context leaks when switching away from Preview tab
    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                webChromeClient = WebChromeClient()
                destroy()
            }
            webViewRef = null
        }
    }

    LaunchedEffect(state.previewUrl, state.previewReloadNonce) {
        val safeTarget = sanitizePreviewHttpUrl(state.previewUrl)
        if (!safeTarget.isNullOrBlank()) {
            urlBarText = safeTarget
            webViewRef?.loadUrl(safeTarget)
        }
    }

    fun applyViewport(mode: PreviewViewportMode) {
        viewportMode = mode
        val wide = mode != PreviewViewportMode.MOBILE
        webViewRef?.apply {
            settings.useWideViewPort = wide
            settings.loadWithOverviewMode = wide
            settings.userAgentString = when (mode) {
                PreviewViewportMode.DESKTOP ->
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
                PreviewViewportMode.TABLET ->
                    "Mozilla/5.0 (Linux; Android 14; Pixel Tablet) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
                PreviewViewportMode.MOBILE -> null
            }
            reload()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        LiquidGlassTopBarContainer {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LiquidGlassIconButton(
                        onClick = { webViewRef?.goBack() },
                        size = 38.dp,
                        cornerRadius = 13.dp,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع بالمتصفح",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    LiquidGlassIconButton(
                        onClick = { webViewRef?.goForward() },
                        size = 38.dp,
                        cornerRadius = 13.dp,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "تقدم بالمتصفح",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    LiquidGlassIconButton(
                        onClick = { webViewRef?.reload() ?: onReload() },
                        size = 38.dp,
                        cornerRadius = 13.dp,
                        modifier = Modifier.testTag("preview_refresh_btn"),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "تحديث المعاينة",
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(17.dp),
                        )
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LiquidGlassTextField(
                            value = urlBarText,
                            onValueChange = { urlBarText = it },
                            placeholder = "http://127.0.0.1:8080/",
                            singleLine = true,
                            cornerRadius = 15.dp,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.5.sp,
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
                        size = 38.dp,
                        cornerRadius = 13.dp,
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
                            modifier = Modifier.size(17.dp),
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
                        size = 38.dp,
                        cornerRadius = 13.dp,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "فتح بالمتصفح الخارجي",
                            tint = IdeTextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                // Flat Glass Viewport Mode Strip
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "DevTools • ${viewportMode.label}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            color = IdeTextMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = LiquidRimCyan,
                trackColor = LiquidGlassFillClear,
            )
        }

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
                        Text("الخادم غير مشغل بعد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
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
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("preview_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val scheme = request?.url?.scheme?.lowercase()
                                // Allow only http:// and https:// navigations; block file://, content://, javascript:, intent://
                                return scheme != "http" && scheme != "https"
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) urlBarText = url
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        webViewRef = this
                        sanitizePreviewHttpUrl(state.previewUrl)?.let { loadUrl(it) }
                    }
                },
                update = { view ->
                    webViewRef = view
                },
            )
        }
    }
}
