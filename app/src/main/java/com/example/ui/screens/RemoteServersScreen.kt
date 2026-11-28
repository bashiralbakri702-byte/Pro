package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RemoteServerProfileEntity
import com.example.data.local.RemoteServerType
import com.example.data.repository.RemoteProbeResult
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidGlassTopBarContainer
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteServersScreen(
    viewModel: PhpStudioViewModel,
    profiles: List<RemoteServerProfileEntity>,
    probeResult: Pair<String, RemoteProbeResult>?,
    onBack: () -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    LiquidGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                LiquidGlassTopBarContainer {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = IdeTextPrimary,
                        ),
                        title = {
                            Column(modifier = Modifier.padding(start = 6.dp)) {
                                Text("الخوادم الخارجية (XAMPP / VPS)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("ربط واختبار خوادم PHP البعيدة والشبكة المحلية", style = MaterialTheme.typography.labelSmall, color = IdeTextSecondary)
                            }
                        },
                        navigationIcon = {
                            Box(modifier = Modifier.padding(start = 8.dp)) {
                                LiquidGlassIconButton(
                                    onClick = onBack,
                                    size = 40.dp,
                                    modifier = Modifier.testTag("remote_back_btn"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = IdeTextPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                    )
                }
            },
            floatingActionButton = {
                LiquidGlassPrimaryButton(
                    onClick = { showAddDialog = true },
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .size(56.dp)
                        .testTag("add_remote_server_fab"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة خادم", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 820.dp),
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 26.dp,
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "تكامل XAMPP وVPS",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LiquidRimCyan,
                                )
                                Text(
                                    text = "اربط خادم XAMPP على شبكتك المحلية (مثل http://192.168.1.15/app) أو خادم VPS بعيد لاختبار زمن الاستجابة ومعاينة المشاريع الثقيلة مباشرة من إعدادات المشروع.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IdeTextSecondary,
                                )
                            }
                        }
                    }

                    if (profiles.isEmpty()) {
                        item {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 28.dp,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = LiquidRimCyan,
                                        modifier = Modifier.size(34.dp),
                                    )
                                    Text("لا توجد خوادم خارجية مضافة بعد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                                    LiquidGlassPrimaryButton(
                                        onClick = { showAddDialog = true },
                                        cornerRadius = 18.dp,
                                    ) {
                                        Text("إضافة خادم XAMPP أو VPS", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(profiles, key = { it.id }) { profile ->
                            val liveProbe = if (probeResult?.first == profile.id) probeResult.second else null
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 26.dp,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(profile.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                                                Surface(
                                                    color = LiquidGlassFillClear,
                                                    shape = RoundedCornerShape(100.dp),
                                                    border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.45f)),
                                                ) {
                                                    Text(
                                                        text = profile.serverType,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = LiquidRimCyan,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = profile.baseUrl,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 11.5.sp,
                                                    color = IdeTextSecondary,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteRemoteServerProfile(profile.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الخادم", tint = LogError)
                                        }
                                    }

                                    val statusText = liveProbe?.statusLine ?: profile.lastStatus
                                    if (statusText.isNotBlank()) {
                                        val ok = liveProbe?.success ?: !statusText.startsWith("فشل")
                                        Surface(
                                            color = (if (ok) ServerEmerald else LogError).copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, (if (ok) ServerEmerald else LogError).copy(alpha = 0.4f)),
                                        ) {
                                            Text(
                                                text = buildString {
                                                    append(statusText)
                                                    liveProbe?.serverHeader?.let { append(" • $it") }
                                                    liveProbe?.poweredBy?.let { append(" • $it") }
                                                },
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 11.sp,
                                                color = if (ok) ServerEmerald else LogError,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }

                                    LiquidGlassSecondaryButton(
                                        onClick = { viewModel.testRemoteServer(profile) },
                                        cornerRadius = 16.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("اختبار الاتصال وزمن الاستجابة", color = LiquidRimCyan, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("XAMPP المحلي") }
        var baseUrl by remember { mutableStateOf("http://192.168.1.10/myproject") }
        var type by remember { mutableStateOf(RemoteServerType.XAMPP) }
        var authHeader by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("إضافة خادم خارجي", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RemoteServerType.entries.forEach { t ->
                            LiquidGlassChip(
                                label = t.name,
                                selected = type == t,
                                onClick = { type = t },
                            )
                        }
                    }
                    LiquidGlassTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "اسم الخادم",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LiquidGlassTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            placeholder = "Base URL",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LiquidGlassTextField(
                            value = authHeader,
                            onValueChange = { authHeader = it },
                            placeholder = "Authorization Header (اختياري)",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        viewModel.saveRemoteServerProfile(null, name, baseUrl, type, authHeader)
                        showAddDialog = false
                    },
                    cornerRadius = 16.dp,
                ) {
                    Text("حفظ", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }
}
