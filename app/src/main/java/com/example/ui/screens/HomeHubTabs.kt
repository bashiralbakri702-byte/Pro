package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PhpProjectEntity
import com.example.data.local.StarterTemplate
import com.example.php.engine.LocalPhpHttpServer
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.editor.EditorThemeId
import com.example.ui.editor.EditorThemeRegistry
import com.example.ui.theme.AppUiThemeMode
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassSwitch
import com.example.ui.theme.LiquidRimBlue
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.ServerEmerald
import com.example.ui.theme.liquidGlassSlab

/**
 * Dedicated Ready-Made Templates Gallery Tab inside the Home Hub.
 */
@Composable
fun HomeTemplatesTab(
    onCreateBlank: () -> Unit,
    onSelectTemplate: (StarterTemplate) -> Unit,
    onOpenProAi: () -> Unit,
    proAiEnabled: Boolean = com.example.AppFeatures.isProAiEnabled,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hub_templates_tab"),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                isHighlighted = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .liquidGlassSlab(
                                    cornerRadius = 14.dp,
                                    fillColor = LiquidGlassFillDense,
                                    rimWidth = 1.2.dp,
                                    rimAlpha = 0.9f,
                                    elevation = 6.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(21.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "القوالب الجاهزة والمشاريع السريعة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                            Text(
                                text = if (proAiEnabled) {
                                    "ابدأ من قالب PHP/SQLite جاهز أو اطلب من ProAi بناء مشروع مخصص"
                                } else {
                                    "ابدأ من قالب PHP/SQLite جاهز أو أنشئ مشروعاً فارغاً من الصفر"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassPrimaryButton(
                            onClick = onCreateBlank,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("مشروع فارغ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        if (proAiEnabled) {
                            LiquidGlassSecondaryButton(
                                onClick = onOpenProAi,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("توليد بـ ProAi", color = LiquidRimCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        items(StarterTemplate.entries, key = { it.name }) { template ->
            val accent = when (template) {
                StarterTemplate.SQLITE_PDO_TASKS -> ServerEmerald
                StarterTemplate.JSON_REST_API -> LiquidRimCyan
                StarterTemplate.HELLO_PHP_SITE -> LiquidRimBlue
                StarterTemplate.PHP_FULLSTACK_MVC -> LiquidRimViolet
                StarterTemplate.HTML_CSS_JS_SITE -> Color(0xFFF59E0B)
                StarterTemplate.LANDING_PAGE -> Color(0xFFEC4899)
                StarterTemplate.SQL_LOCAL_LAB -> ServerEmerald
            }
            val icon = when (template) {
                StarterTemplate.SQLITE_PDO_TASKS -> Icons.Default.Storage
                StarterTemplate.JSON_REST_API -> Icons.Default.Code
                StarterTemplate.HELLO_PHP_SITE -> Icons.Default.Terminal
                StarterTemplate.PHP_FULLSTACK_MVC -> Icons.Default.FolderOpen
                StarterTemplate.HTML_CSS_JS_SITE -> Icons.Default.Code
                StarterTemplate.LANDING_PAGE -> Icons.Default.PlayArrow
                StarterTemplate.SQL_LOCAL_LAB -> Icons.Default.Storage
            }
            val tagText = when (template) {
                StarterTemplate.SQLITE_PDO_TASKS -> "PHP + SQLite"
                StarterTemplate.JSON_REST_API -> "REST API"
                StarterTemplate.HELLO_PHP_SITE -> "PHP 8.3"
                StarterTemplate.PHP_FULLSTACK_MVC -> "Full-Stack MVC"
                StarterTemplate.HTML_CSS_JS_SITE -> "HTML5 + JS"
                StarterTemplate.LANDING_PAGE -> "Modern UI"
                StarterTemplate.SQL_LOCAL_LAB -> "SQLite Lab"
            }

            LiquidGlassCard(
                cornerRadius = 24.dp,
                rimAlpha = 0.58f,
                onClick = { onSelectTemplate(template) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_gallery_${template.name.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .liquidGlassSlab(
                                cornerRadius = 16.dp,
                                fillColor = accent.copy(alpha = 0.16f),
                                rimWidth = 1.1.dp,
                                rimAlpha = 0.85f,
                                elevation = 4.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Surface(
                                color = accent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(100.dp),
                                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = tagText,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = template.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(LiquidRimCyan.copy(alpha = 0.14f))
                            .border(1.dp, LiquidRimCyan.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "إنشاء من القالب", tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Dedicated Backup & Restore Center Tab inside the Home Hub.
 */
@Composable
fun HomeBackupTab(
    projects: List<PhpProjectEntity>,
    remoteProfileCount: Int,
    onExportFullBackup: () -> Unit,
    onRestoreFullBackup: () -> Unit,
    onImportFolder: () -> Unit,
    onImportZip: () -> Unit,
    onExportSingleProject: (PhpProjectEntity) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hub_backup_tab"),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LiquidGlassCard(
                cornerRadius = 28.dp,
                isHighlighted = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlassSlab(
                                    cornerRadius = 16.dp,
                                    fillColor = ServerEmerald.copy(alpha = 0.16f),
                                    rimWidth = 1.2.dp,
                                    rimAlpha = 0.9f,
                                    elevation = 6.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مركز النسخ الاحتياطي والاستعادة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                            Text(
                                text = "حفظ جميع مشاريعك وملفاتك والعلامات المرجعية وإعدادات VPS في ملف ZIP واحد آمن",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BackupStatPill(
                            label = "المشاريع",
                            value = projects.size.toString(),
                            accent = LiquidRimCyan,
                            modifier = Modifier.weight(1f),
                        )
                        BackupStatPill(
                            label = "إجمالي الملفات",
                            value = projects.sumOf { it.fileCount }.toString(),
                            accent = ServerEmerald,
                            modifier = Modifier.weight(1f),
                        )
                        BackupStatPill(
                            label = "خوادم VPS",
                            value = remoteProfileCount.toString(),
                            accent = LiquidRimViolet,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    LiquidGlassPrimaryButton(
                        onClick = onExportFullBackup,
                        cornerRadius = 18.dp,
                        accentStart = LiquidRimCyan,
                        accentEnd = LiquidRimBlue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_export_all_btn"),
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إنشاء نسخة احتياطية شاملة (ZIP)", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    LiquidGlassSecondaryButton(
                        onClick = onRestoreFullBackup,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_restore_all_btn"),
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("استعادة نسخة احتياطية من ملف ZIP", color = ServerEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "استيراد مشروع خارجي",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassSecondaryButton(
                            onClick = onImportFolder,
                            cornerRadius = 16.dp,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = LiquidRimViolet, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استيراد مجلد", color = IdeTextPrimary, fontSize = 12.sp)
                        }
                        LiquidGlassSecondaryButton(
                            onClick = onImportZip,
                            cornerRadius = 16.dp,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Archive, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استيراد ZIP", color = IdeTextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (projects.isNotEmpty()) {
            item {
                Text(
                    text = "تصدير مشروع محدد (${projects.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = IdeTextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            items(projects, key = { "export_${it.id}" }) { project ->
                LiquidGlassCard(
                    cornerRadius = 20.dp,
                    rimAlpha = 0.45f,
                    onClick = { onExportSingleProject(project) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(project.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = IdeTextPrimary)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "${project.entryFile} • ${project.fileCount} files",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.5.sp,
                                    color = IdeTextSecondary,
                                )
                            }
                        }
                        Icon(Icons.Default.Share, contentDescription = "تصدير ZIP", tint = LiquidRimCyan, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = accent.copy(alpha = 0.11f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = IdeTextSecondary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Dedicated Global App & Editor Settings Tab inside the Home Hub.
 */
@Composable
fun HomeAppSettingsTab(
    config: CodeEditorConfig,
    onUpdateConfig: ((CodeEditorConfig) -> CodeEditorConfig) -> Unit,
    onToggleLanServer: (Boolean) -> Unit,
    onOpenRemoteServers: () -> Unit,
    proAiEnabled: Boolean = com.example.AppFeatures.isProAiEnabled,
) {
    val detectedLanIp = remember { LocalPhpHttpServer.detectLocalLanIpv4() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hub_settings_tab"),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 0. App UI Theme Switcher (Classic Glass vs Dark Liquid Glass)
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                isHighlighted = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مظهر وثيم واجهة التطبيق",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                            Text(
                                text = "بدّل فوراً بين الثيم الكلاسيكي الحالي ولغة Dark Liquid Glass السائلة",
                                style = MaterialTheme.typography.labelSmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val isClassic = config.appUiThemeMode == AppUiThemeMode.CLASSIC_GLASS
                        val isLiquid = config.appUiThemeMode == AppUiThemeMode.DARK_LIQUID_GLASS

                        UiThemeModeOptionCard(
                            title = "الشكل الحالي",
                            subtitle = "الزجاج الداكن الكلاسيكي المتوازن",
                            previewColors = listOf(Color(0xFF0A1022), Color(0xFF1A2A52), Color(0xFF38BDF8)),
                            selected = isClassic,
                            onClick = {
                                onUpdateConfig { it.copy(appUiThemeMode = AppUiThemeMode.CLASSIC_GLASS) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ui_theme_classic_btn"),
                        )

                        UiThemeModeOptionCard(
                            title = "Dark Liquid Glass",
                            subtitle = "زجاج سائل فائق الشفافية بتفاعل حي",
                            previewColors = listOf(Color(0xFF050B1F), Color(0xFF1D4ED8), Color(0xFF7C3AED)),
                            selected = isLiquid,
                            onClick = {
                                onUpdateConfig { it.copy(appUiThemeMode = AppUiThemeMode.DARK_LIQUID_GLASS) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ui_theme_dark_liquid_glass_btn"),
                        )
                    }
                }
            }
        }

        // 1. Editor Theme Picker
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(20.dp))
                        Text("سمة محرر الأكواد والألوان", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EditorThemeId.entries, key = { it.name }) { themeId ->
                            val palette = EditorThemeRegistry.paletteFor(themeId)
                            val selected = config.themeId == themeId
                            Surface(
                                onClick = { onUpdateConfig { it.copy(themeId = themeId) } },
                                color = palette.editorBg,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.8.dp else 1.dp,
                                    color = if (selected) LiquidRimCyan else Color(0x389FB2D9),
                                ),
                                modifier = Modifier.testTag("app_settings_theme_${themeId.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        listOf(palette.accent, palette.syntaxKeyword, palette.syntaxString, palette.syntaxVariable).forEach { dot ->
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dot),
                                            )
                                        }
                                        if (selected) {
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.Default.Check, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                    Text(
                                        text = themeId.displayName,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = palette.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Smart Coding & Workspace Preferences
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = LiquidRimViolet, modifier = Modifier.size(20.dp))
                        Text("تخصيص محرر الأكواد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                    }

                    // Font Size Stepper
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("حجم خط الكود", style = MaterialTheme.typography.bodyMedium, color = IdeTextPrimary)
                            Text("يتحكم في راحة القراءة أثناء البرمجة", style = MaterialTheme.typography.labelSmall, color = IdeTextSecondary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassIconButton(
                                onClick = {
                                    onUpdateConfig { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(10f)) }
                                },
                                size = 34.dp,
                                cornerRadius = 11.dp,
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "تصغير الخط", tint = IdeTextPrimary, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "${config.fontSizeSp.toInt()}sp",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = LiquidRimCyan,
                            )
                            LiquidGlassIconButton(
                                onClick = {
                                    onUpdateConfig { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(24f)) }
                                },
                                size = 34.dp,
                                cornerRadius = 11.dp,
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "تكبير الخط", tint = IdeTextPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    HorizontalDivider(color = IdeOutline)

                    AppSettingSwitchRow(
                        title = "إغلاق الأقواس والوسوم تلقائياً",
                        subtitle = "تغليف النص المحدد وإكمال (), {}, \"\", ووسوم HTML",
                        checked = config.autoClosePairs,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(autoClosePairs = v) } },
                    )
                    AppSettingSwitchRow(
                        title = "التفاف الأسطر (Word Wrap)",
                        subtitle = "عرض الأسطر الطويلة داخل عرض الشاشة دون تمرير أفقي",
                        checked = config.wordWrap,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(wordWrap = v) } },
                    )
                    AppSettingSwitchRow(
                        title = "الإكمال الذكي (IntelliSense)",
                        subtitle = "اقتراح الدوال والمتغيرات واختصارات Emmet أثناء الكتابة",
                        checked = config.enableIntelliSense,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(enableIntelliSense = v) } },
                    )
                    AppSettingSwitchRow(
                        title = "الكرة العائمة على اليسار",
                        subtitle = if (config.shortcutOrbOnLeft) "موضعها الحالي: يسار الشاشة" else "موضعها الحالي: يمين الشاشة",
                        checked = config.shortcutOrbOnLeft,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(shortcutOrbOnLeft = v) } },
                    )
                    AppSettingSwitchRow(
                        title = "فحص الأخطاء الفوري (Live Linter)",
                        subtitle = if (proAiEnabled) {
                            "إظهار شريط تنبيه الأخطاء وزر إصلاح ProAi داخل المحرر"
                        } else {
                            "إظهار شريط تنبيه الأخطاء والإصلاح الفوري داخل المحرر"
                        },
                        checked = config.showLiveLinterBar,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(showLiveLinterBar = v) } },
                    )
                }
            }
        }

        // 3. Network & Remote Servers
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(20.dp))
                        Text("الشبكة والخوادم الخارجية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                    }
                    AppSettingSwitchRow(
                        title = "المعاينة عبر شبكة Wi-Fi (LAN)",
                        subtitle = detectedLanIp?.let { "افتح مشروعك من الحاسوب على http://$it:<port>" }
                            ?: "يسمح بالوصول إلى الخادم المحلي من الأجهزة على نفس الشبكة",
                        checked = config.allowLanServer,
                        onCheckedChange = onToggleLanServer,
                    )
                    LiquidGlassSecondaryButton(
                        onClick = onOpenRemoteServers,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_vps_btn"),
                    ) {
                        Icon(Icons.Default.CloudQueue, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إدارة خوادم XAMPP / VPS الخارجية", color = LiquidRimCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 4. App Signature Card
        item {
            Surface(
                color = LiquidGlassFillClear,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(listOf(LiquidRimCyan.copy(alpha = 0.45f), LiquidRimViolet.copy(alpha = 0.45f))),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (proAiEnabled) "professional IDE • ProAi" else "professional IDE",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                        )
                        Text(
                            text = "PHP 8.3 • SQLite PDO • DevTools • Auto-Save",
                            style = MaterialTheme.typography.labelSmall,
                            color = IdeTextMuted,
                        )
                    }
                    LiquidGlassChip(
                        label = "Pro Edition",
                        selected = true,
                        onClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun AppSettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = IdeTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = IdeTextSecondary)
        }
        LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun UiThemeModeOptionCard(
    title: String,
    subtitle: String,
    previewColors: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (selected) LiquidRimCyan.copy(alpha = 0.14f) else LiquidGlassFillClear,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) LiquidRimCyan else Color(0x389FB2D9),
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Miniature live glass swatch preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(previewColors))
                    .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(LiquidRimCyan),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "مفعّل",
                            tint = Color(0xFF050B1F),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) LiquidRimCyan else IdeTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = IdeTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
