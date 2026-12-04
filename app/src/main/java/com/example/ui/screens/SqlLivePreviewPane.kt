package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.sqlite.SqlScriptExecutionPreview
import com.example.ui.sqlite.SqlStatementPreviewResult
import com.example.ui.sqlite.SqliteTableInfo
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillClear
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassRecessed
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.LogWarning
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.WorkspaceUiState

/**
 * Interactive Live SQL Preview Studio displayed inside the Workspace Preview tab
 * when previewing SQL scripts and local SQLite databases.
 */
@Composable
fun SqlLivePreviewPane(
    state: WorkspaceUiState,
    onSelectDbFile: (String) -> Unit,
    onCreateLocalDb: () -> Unit,
    onRunActiveSql: () -> Unit,
    onQuickPreviewTable: (String) -> Unit,
    onOpenSqlEditorFile: () -> Unit,
    onOpenFullDatabaseManager: () -> Unit,
) {
    val preview = state.sqlScriptPreview
    val isActiveFileSql = state.activeFilePath?.endsWith(".sql", ignoreCase = true) == true
    val sqlFilesInProject = state.fileTree.filter { !it.isDirectory && it.relativePath.endsWith(".sql", ignoreCase = true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sql_live_preview_pane"),
    ) {
        if (state.isSqlPreviewRunning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = LiquidRimCyan,
                trackColor = LiquidGlassFillClear,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Local SQLite Environment Control Card
            item(key = "sql_env_header") {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    isHighlighted = preview != null && !preview.hasErrors,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "بيئة معاينة SQLite المحلية",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = IdeTextPrimary,
                                )
                                Text(
                                    text = state.selectedSqliteFile?.let { "القاعدة النشطة: $it" }
                                        ?: "سيتم إنشاء local.db تلقائياً عند التشغيل",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IdeTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LiquidGlassIconButton(
                                    onClick = onCreateLocalDb,
                                    size = 36.dp,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.testTag("sql_preview_new_db_btn"),
                                ) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "قاعدة محلية جديدة",
                                        tint = ServerEmerald,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                LiquidGlassIconButton(
                                    onClick = onOpenFullDatabaseManager,
                                    size = 36.dp,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier.testTag("sql_preview_open_db_manager_btn"),
                                ) {
                                    Icon(
                                        Icons.Default.Storage,
                                        contentDescription = "إدارة الجداول والبيانات",
                                        tint = LiquidRimViolet,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        if (state.sqliteFiles.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(state.sqliteFiles, key = { it }) { dbPath ->
                                    LiquidGlassChip(
                                        label = dbPath,
                                        selected = state.selectedSqliteFile == dbPath,
                                        leadingIcon = Icons.Default.Storage,
                                        accentColor = LiquidRimCyan,
                                        onClick = { onSelectDbFile(dbPath) },
                                        modifier = Modifier.testTag("sql_preview_db_chip_$dbPath"),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassPrimaryButton(
                                onClick = onRunActiveSql,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sql_preview_run_btn"),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isActiveFileSql) "تشغيل ${state.activeFilePath}" else "تشغيل ومعاينة SQL",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            LiquidGlassSecondaryButton(
                                onClick = onOpenSqlEditorFile,
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                modifier = Modifier.testTag("sql_preview_open_editor_btn"),
                            ) {
                                Icon(Icons.Default.Code, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (sqlFilesInProject.isEmpty()) "ملف SQL جديد" else "محرر SQL",
                                    color = LiquidRimCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Execution Results Banner & Multi-Statement Cards
            if (preview != null) {
                item(key = "sql_preview_summary") {
                    SqlExecutionSummaryCard(
                        preview = preview,
                        onRerun = onRunActiveSql,
                    )
                }

                items(
                    items = preview.statements,
                    key = { "stmt_${it.index}_${it.sql.hashCode()}" },
                ) { stmtResult ->
                    SqlStatementResultCard(result = stmtResult)
                }
            } else {
                item(key = "sql_preview_empty") {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Default.TableChart,
                                contentDescription = null,
                                tint = LiquidRimCyan,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "جاهز لمعاينة استعلامات SQL",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                            Text(
                                text = "اكتب أوامر CREATE TABLE و INSERT و SELECT في ملف .sql ثم اضغط «تشغيل»، أو اختر أي جدول من قاعدة البيانات أدناه لمعاينته فوراً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                }
            }

            // 3. Live Local Database Tables Strip (1-tap table preview)
            if (state.sqliteTables.isNotEmpty()) {
                item(key = "sql_preview_tables_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "جداول القاعدة الحية (${state.sqliteTables.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                        )
                        Text(
                            text = "اضغط على أي جدول للمعاينة الفورية",
                            style = MaterialTheme.typography.labelSmall,
                            color = IdeTextMuted,
                        )
                    }
                }

                items(state.sqliteTables, key = { "live_tbl_${it.name}" }) { table ->
                    LiveDatabaseTablePreviewCard(
                        table = table,
                        onPreviewTable = { onQuickPreviewTable(table.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SqlExecutionSummaryCard(
    preview: SqlScriptExecutionPreview,
    onRerun: () -> Unit,
) {
    val accent = if (preview.hasErrors) LogError else ServerEmerald
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sql_preview_summary_card"),
        cornerRadius = 22.dp,
        rimAlpha = 0.72f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (preview.hasErrors) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (preview.hasErrors) {
                            "اكتمل التنفيذ مع أخطاء (${preview.successCount}/${preview.statements.size})"
                        } else {
                            "تم تنفيذ ${preview.statements.size} أمر بنجاح (${preview.resultSetCount} جدول نتائج)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Text(
                        text = "${preview.sourceLabel} • ${preview.dbRelativePath} • ${preview.totalDurationMs}ms",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.5.sp,
                        color = IdeTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            LiquidGlassIconButton(
                onClick = onRerun,
                size = 34.dp,
                cornerRadius = 11.dp,
                modifier = Modifier.testTag("sql_preview_rerun_btn"),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "إعادة تنفيذ SQL", tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SqlStatementResultCard(result: SqlStatementPreviewResult) {
    val accent = when {
        result.isError -> LogError
        result.columns.isNotEmpty() -> LiquidRimCyan
        else -> ServerEmerald
    }
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sql_statement_result_${result.index}"),
        cornerRadius = 22.dp,
        isHighlighted = !result.isError && result.columns.isNotEmpty(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    Surface(
                        color = accent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = "#${result.index}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
                Text(
                    text = "${result.durationMs}ms",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = IdeTextMuted,
                )
            }

            // Executed SQL snippet header
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = LiquidGlassRecessed,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, Color(0x2E9FB2D9)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = result.sql.trim(),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = IdeTextPrimary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            // Rendered result data grid for SELECT / PRAGMA / EXPLAIN queries
            if (!result.isError && result.columns.isNotEmpty()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Surface(
                        color = LiquidGlassRecessed,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("sql_result_table_${result.index}"),
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(IdeSurfaceElevated)
                                    .padding(vertical = 7.dp, horizontal = 4.dp),
                            ) {
                                result.columns.forEach { col ->
                                    Text(
                                        text = col,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = LiquidRimCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .width(126.dp)
                                            .padding(horizontal = 6.dp),
                                    )
                                }
                            }
                            HorizontalDivider(color = IdeOutline.copy(alpha = 0.55f))
                            if (result.rows.isEmpty()) {
                                Text(
                                    text = "(لا توجد صفوف مطابقة)",
                                    fontSize = 11.sp,
                                    color = IdeTextMuted,
                                    modifier = Modifier.padding(10.dp),
                                )
                            } else {
                                result.rows.forEachIndexed { rowIdx, rowVals ->
                                    val rowBg = if (rowIdx % 2 == 1) Color(0x105CCBFF) else Color.Transparent
                                    Row(
                                        modifier = Modifier
                                            .background(rowBg)
                                            .padding(vertical = 6.dp, horizontal = 4.dp),
                                    ) {
                                        rowVals.forEach { cell ->
                                            val isNull = cell == "NULL"
                                            Text(
                                                text = cell,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 11.sp,
                                                fontStyle = if (isNull) FontStyle.Italic else FontStyle.Normal,
                                                color = if (isNull) IdeTextMuted else IdeTextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .width(126.dp)
                                                    .padding(horizontal = 6.dp),
                                            )
                                        }
                                    }
                                    if (rowIdx < result.rows.lastIndex) {
                                        HorizontalDivider(color = IdeOutline.copy(alpha = 0.25f))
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

@Composable
private fun LiveDatabaseTablePreviewCard(
    table: SqliteTableInfo,
    onPreviewTable: () -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreviewTable)
            .testTag("sql_live_table_card_${table.name}"),
        cornerRadius = 20.dp,
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    Icon(Icons.Default.TableChart, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(17.dp))
                    Text(
                        text = table.name,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = IdeTextPrimary,
                    )
                    Surface(
                        color = ServerEmerald.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "${table.rowCount} صف",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ServerEmerald,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Surface(
                    color = LiquidRimCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, LiquidRimCyan.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "معاينة SELECT ▸",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LiquidRimCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (table.columns.isNotEmpty()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(table.columns, key = { it.name }) { col ->
                            val badgeColor = if (col.isPrimaryKey) LogWarning else IdeTextSecondary
                            Surface(
                                color = LiquidGlassRecessed,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    0.7.dp,
                                    if (col.isPrimaryKey) LogWarning.copy(alpha = 0.5f) else Color(0x2A9FB2D9),
                                ),
                            ) {
                                Text(
                                    text = buildString {
                                        if (col.isPrimaryKey) append("PK ")
                                        append(col.name)
                                        append(": ")
                                        append(col.type)
                                    },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact SQL Code Editor toolbar rendered inside [EditorPane] whenever the active file is `.sql`.
 * Provides 1-tap local SQLite execution + live preview, active DB switcher, SQL formatting,
 * and quick SQL keyword insertion chips.
 */
@Composable
fun SqlEditorQuickBar(
    activeDbName: String,
    onRunSqlPreview: () -> Unit,
    onOpenDbManager: () -> Unit,
    onFormatSql: () -> Unit,
    onInsertKeyword: (String) -> Unit,
) {
    Surface(
        color = LiquidGlassFillClear,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sql_editor_action_bar"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = ServerEmerald.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.9.dp, ServerEmerald.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenDbManager)
                        .testTag("sql_editor_db_badge"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(13.dp))
                        Text(
                            text = activeDbName,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ServerEmerald,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = LiquidGlassRecessed,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, Color(0x389FB2D9)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onFormatSql)
                            .testTag("editor_format_sql_btn"),
                    ) {
                        Text(
                            text = "تنسيق SQL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IdeTextPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }

                    Surface(
                        color = ServerEmerald.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ServerEmerald),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onRunSqlPreview)
                            .testTag("editor_run_sql_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(14.dp))
                            Text(
                                text = "معاينة SQL",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(
                        listOf(
                            "SELECT ",
                            "FROM ",
                            "WHERE ",
                            "JOIN ",
                            "ON ",
                            "CREATE TABLE ",
                            "INSERT INTO ",
                            "VALUES ",
                            "UPDATE ",
                            "SET ",
                            "DELETE FROM ",
                            "ORDER BY ",
                            "GROUP BY ",
                            "LIMIT ",
                            "PRAGMA ",
                        ),
                    ) { kw ->
                        Surface(
                            color = LiquidGlassRecessed,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.7.dp, Color(0x305CCBFF)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onInsertKeyword(kw) },
                        ) {
                            Text(
                                text = kw.trim(),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LiquidRimCyan,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
