package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.editor.CodeEditorView
import com.example.ui.editor.CodeLanguage
import com.example.ui.sqlite.PdoQueryTemplate
import com.example.ui.sqlite.SqliteTableInfo
import com.example.ui.sqlite.SqliteTableRow
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassRecessed
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceUiState
import java.io.File

private enum class DatabaseManagerSection(val label: String) {
    BROWSER("المتصفح المرئي"),
    SCHEMA("البنية"),
    QUERY("استعلام SQL / PDO"),
}

private enum class QueryRunnerMode {
    DIRECT_SQL,
    PHP_PDO,
    HISTORY,
}

@Composable
fun DatabasePane(
    viewModel: PhpStudioViewModel,
    state: WorkspaceUiState,
) {
    val clipboard = LocalClipboardManager.current
    var activeSection by remember { mutableStateOf(DatabaseManagerSection.BROWSER) }
    var runnerMode by remember { mutableStateOf(QueryRunnerMode.DIRECT_SQL) }

    var showCreateDbDialog by remember { mutableStateOf(false) }
    var showCreateTableDialog by remember { mutableStateOf(false) }
    var showAddColumnTable by remember { mutableStateOf<String?>(null) }
    var showRenameTable by remember { mutableStateOf<String?>(null) }
    var showInsertRowTable by remember { mutableStateOf<SqliteTableInfo?>(null) }
    var rowToEdit by remember { mutableStateOf<Pair<SqliteTableInfo, SqliteTableRow>?>(null) }
    var rowToDelete by remember { mutableStateOf<Pair<String, SqliteTableRow>?>(null) }
    var tableToTruncate by remember { mutableStateOf<String?>(null) }
    var tableToDrop by remember { mutableStateOf<String?>(null) }
    var confirmDeleteDb by remember { mutableStateOf(false) }

    var browserFilter by remember(state.selectedSqliteFile, state.selectedSqliteTable) {
        mutableStateOf("")
    }

    val selectedTable = remember(state.sqliteTables, state.selectedSqliteTable) {
        state.sqliteTables.firstOrNull { it.name == state.selectedSqliteTable }
    }

    var sqlTfv by remember(state.selectedSqliteFile) { mutableStateOf(TextFieldValue(state.sqlInput)) }
    LaunchedEffect(state.sqlInput) {
        if (sqlTfv.text != state.sqlInput) {
            sqlTfv = TextFieldValue(state.sqlInput, TextRange(state.sqlInput.length))
        }
    }

    var pdoTfv by remember(state.selectedSqliteFile) { mutableStateOf(TextFieldValue(state.pdoCodeInput)) }
    LaunchedEffect(state.pdoCodeInput) {
        if (pdoTfv.text != state.pdoCodeInput) {
            pdoTfv = TextFieldValue(state.pdoCodeInput, TextRange(state.pdoCodeInput.length))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Module Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "مدير قواعد بيانات SQLite المحلي",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = IdeTextPrimary,
                )
                Text(
                    text = "إنشاء، تصفح مرئي للجداول، وتنفيذ استعلامات SQL و PHP PDO",
                    style = MaterialTheme.typography.bodySmall,
                    color = IdeTextSecondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LiquidGlassSecondaryButton(
                    onClick = { showCreateDbDialog = true },
                    cornerRadius = 15.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                    modifier = Modifier.testTag("create_sqlite_db_btn"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("قاعدة جديدة", color = LiquidRimCyan, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                LiquidGlassIconButton(
                    onClick = { viewModel.refreshSqliteFiles() },
                    size = 40.dp,
                    modifier = Modifier.testTag("refresh_sqlite_btn"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "تحديث قواعد البيانات", tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (state.sqliteFiles.isEmpty()) {
            // Empty State Card
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(34.dp))
                    Text(
                        text = "لا توجد قواعد بيانات SQLite في المشروع حالياً",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                    Text(
                        text = "أنشئ قاعدة بيانات محلية جديدة (فارغة أو بقوالب جاهزة) أو شغّل مشروع PHP يستخدم new PDO('sqlite:' . __DIR__ . '/data.db') لتظهر هنا تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                    LiquidGlassPrimaryButton(
                        onClick = { showCreateDbDialog = true },
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_create_db_btn"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إنشاء قاعدة بيانات SQLite جديدة", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // 2. Database Switcher + Metrics + Actions Card
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.sqliteFiles, key = { it }) { dbPath ->
                            val sizeLabel = remember(state.project?.rootPath, dbPath, state.sqliteDbSummary?.fileSizeBytes) {
                                val bytes = state.project?.rootPath?.let { File(it, dbPath).length() } ?: 0L
                                if (bytes < 1024L) "${bytes}B" else "${bytes / 1024L}KB"
                            }
                            LiquidGlassChip(
                                label = "$dbPath ($sizeLabel)",
                                selected = state.selectedSqliteFile == dbPath,
                                leadingIcon = Icons.Default.Storage,
                                onClick = { viewModel.selectSqliteFile(dbPath) },
                                modifier = Modifier.testTag("db_file_chip_$dbPath"),
                            )
                        }
                    }

                    // Compact Database Metrics Strip
                    state.sqliteDbSummary?.let { summary ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DbMetricPill("الجداول", summary.tableCount.toString(), LiquidRimCyan, Modifier.weight(1f))
                            DbMetricPill("الفهارس", summary.indexCount.toString(), LiquidRimViolet, Modifier.weight(1f))
                            DbMetricPill("SQLite", summary.sqliteVersion, ServerEmerald, Modifier.weight(1f))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LiquidGlassSecondaryButton(
                            onClick = { viewModel.generatePdoConnectionFile() },
                            cornerRadius = 15.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("generate_pdo_file_btn"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("ملف PDO", color = LiquidRimCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        LiquidGlassSecondaryButton(
                            onClick = { viewModel.exportSqliteDumpToProject() },
                            cornerRadius = 15.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_sql_dump_btn"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = ServerEmerald, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("تصدير SQL", color = ServerEmerald, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        LiquidGlassIconButton(
                            onClick = { confirmDeleteDb = true },
                            size = 44.dp,
                            cornerRadius = 15.dp,
                            modifier = Modifier.testTag("delete_sqlite_db_btn"),
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف القاعدة", tint = LogError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // 3. Table Selector Ribbon
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "جداول القاعدة (${state.sqliteTables.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                        )
                        TextButton(
                            onClick = { showCreateTableDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("create_table_btn"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("جدول جديد", color = LiquidRimCyan, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (state.sqliteTables.isEmpty()) {
                        Text(
                            text = "لا توجد جداول داخل هذه القاعدة بعد. أنشئ جدولاً جديداً أو نفّذ CREATE TABLE.",
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextSecondary,
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.sqliteTables, key = { it.name }) { table ->
                                val isSel = table.name == state.selectedSqliteTable
                                LiquidGlassChip(
                                    label = "${table.name} (${table.rowCount})",
                                    selected = isSel,
                                    leadingIcon = Icons.Default.TableChart,
                                    accentColor = if (isSel) LiquidRimCyan else ServerEmerald,
                                    onClick = { viewModel.selectSqliteTable(table.name) },
                                    modifier = Modifier.testTag("db_table_chip_${table.name}"),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Segmented Mode Bar (Visual Table Browser | Schema | SQL/PDO Query)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DatabaseManagerSection.entries.forEach { sec ->
                    val isSelected = activeSection == sec
                    val icon = when (sec) {
                        DatabaseManagerSection.BROWSER -> Icons.Default.TableChart
                        DatabaseManagerSection.SCHEMA -> Icons.Default.Schema
                        DatabaseManagerSection.QUERY -> Icons.Default.Terminal
                    }
                    val accent = when (sec) {
                        DatabaseManagerSection.BROWSER -> LiquidRimCyan
                        DatabaseManagerSection.SCHEMA -> ServerEmerald
                        DatabaseManagerSection.QUERY -> LiquidRimViolet
                    }
                    Surface(
                        color = if (isSelected) accent.copy(alpha = 0.22f) else LiquidGlassRecessed,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            if (isSelected) 1.2.dp else 0.8.dp,
                            if (isSelected) accent else Color(0x309FB2D9),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { activeSection = sec }
                            .testTag("db_tab_${sec.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) accent else IdeTextSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = sec.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) IdeTextPrimary else IdeTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 5. Active Section Body
            AnimatedContent(
                targetState = activeSection,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                label = "db_manager_section",
            ) { section ->
                when (section) {
                    DatabaseManagerSection.BROWSER -> {
                        if (selectedTable != null) {
                            SqliteVisualTableBrowser(
                                table = selectedTable,
                                page = state.sqliteTablePage,
                                isLoading = state.sqliteBrowserLoading,
                                filterText = browserFilter,
                                onFilterChange = { browserFilter = it },
                                onApplyFilter = { q ->
                                    viewModel.browseSelectedTable(
                                        tableName = selectedTable.name,
                                        page = 0,
                                        filterQuery = q,
                                    )
                                },
                                onSortColumn = { colName ->
                                    val currentPage = state.sqliteTablePage
                                    val nextAsc = if (currentPage?.sortColumn == colName) !currentPage.sortAsc else true
                                    viewModel.browseSelectedTable(
                                        tableName = selectedTable.name,
                                        page = 0,
                                        sortColumn = colName,
                                        sortAsc = nextAsc,
                                        filterQuery = browserFilter,
                                    )
                                },
                                onPageChange = { nextPage ->
                                    viewModel.browseSelectedTable(
                                        tableName = selectedTable.name,
                                        page = nextPage,
                                        filterQuery = browserFilter,
                                    )
                                },
                                onReload = {
                                    viewModel.browseSelectedTable(
                                        tableName = selectedTable.name,
                                        page = state.sqliteTablePage?.page ?: 0,
                                        filterQuery = browserFilter,
                                    )
                                },
                                onInsertRow = { showInsertRowTable = selectedTable },
                                onEditRow = { row -> rowToEdit = selectedTable to row },
                                onDeleteRow = { row -> rowToDelete = selectedTable.name to row },
                                onExportCsv = { viewModel.exportSqliteTableToCsv(selectedTable.name) },
                            )
                        } else {
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("اختر جدولاً لتصفح بياناته مرئياً", style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                    Text("أو اضغط «جدول جديد» لبناء جدول وإضافة صفوف مباشرة.", style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                                }
                            }
                        }
                    }

                    DatabaseManagerSection.SCHEMA -> {
                        if (selectedTable != null) {
                            SqliteSchemaInspectorSection(
                                table = selectedTable,
                                onAddColumn = { showAddColumnTable = selectedTable.name },
                                onRenameTable = { showRenameTable = selectedTable.name },
                                onTruncateTable = { tableToTruncate = selectedTable.name },
                                onDropTable = { tableToDrop = selectedTable.name },
                                onCopiedDdl = { viewModel.showToast("تم نسخ كود CREATE TABLE إلى الحافظة") },
                            )
                        } else {
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "أنشئ أو اختر جدولاً لعرض بنيته وتعديل أعمدته.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IdeTextSecondary,
                                    modifier = Modifier.padding(18.dp),
                                )
                            }
                        }
                    }

                    DatabaseManagerSection.QUERY -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // Sub-tab Bar inside SQL Query Interface: Direct SQL | PHP PDO | History
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val subTabs = listOf(
                                    Triple(QueryRunnerMode.DIRECT_SQL, "SQL مباشر", LiquidRimViolet),
                                    Triple(QueryRunnerMode.PHP_PDO, "PHP PDO", LiquidRimCyan),
                                    Triple(
                                        QueryRunnerMode.HISTORY,
                                        if (state.sqliteQueryHistory.isNotEmpty()) "السجل (${state.sqliteQueryHistory.size})" else "السجل",
                                        ServerEmerald,
                                    ),
                                )
                                subTabs.forEach { (mode, label, accent) ->
                                    val selected = runnerMode == mode
                                    val tag = when (mode) {
                                        QueryRunnerMode.DIRECT_SQL -> "mode_direct_sql_chip"
                                        QueryRunnerMode.PHP_PDO -> "mode_php_pdo_chip"
                                        QueryRunnerMode.HISTORY -> "mode_query_history_chip"
                                    }
                                    val icon = when (mode) {
                                        QueryRunnerMode.DIRECT_SQL -> Icons.Default.Terminal
                                        QueryRunnerMode.PHP_PDO -> Icons.Default.Code
                                        QueryRunnerMode.HISTORY -> Icons.Default.History
                                    }
                                    Surface(
                                        color = if (selected) accent.copy(alpha = 0.22f) else LiquidGlassRecessed,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            if (selected) 1.2.dp else 0.8.dp,
                                            if (selected) accent else Color(0x309FB2D9),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { runnerMode = mode }
                                            .testTag(tag),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (selected) accent else IdeTextSecondary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = label,
                                                fontSize = 11.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) IdeTextPrimary else IdeTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }

                            if (runnerMode == QueryRunnerMode.HISTORY) {
                                SqliteQueryHistoryTab(
                                    entries = state.sqliteQueryHistory,
                                    onRerunEntry = { entry ->
                                        runnerMode = if (entry.isPdo) QueryRunnerMode.PHP_PDO else QueryRunnerMode.DIRECT_SQL
                                        viewModel.rerunSqliteHistoryEntry(entry)
                                    },
                                    onEditEntry = { entry ->
                                        if (entry.isPdo) {
                                            runnerMode = QueryRunnerMode.PHP_PDO
                                            viewModel.onPdoCodeInputChange(entry.query)
                                        } else {
                                            runnerMode = QueryRunnerMode.DIRECT_SQL
                                            viewModel.onSqlInputChange(entry.query)
                                        }
                                        viewModel.showToast("تم تحميل الاستعلام في المحرر للتعديل")
                                    },
                                    onCopyEntry = { entry ->
                                        clipboard.setText(AnnotatedString(entry.query))
                                        viewModel.showToast("تم نسخ الاستعلام إلى الحافظة")
                                    },
                                    onTogglePin = { entryId -> viewModel.togglePinSqliteHistoryEntry(entryId) },
                                    onDeleteEntry = { entryId -> viewModel.deleteSqliteHistoryEntry(entryId) },
                                    onClearHistory = { keepPinned -> viewModel.clearSqliteQueryHistory(keepPinned) },
                                    onGoToEditor = { runnerMode = QueryRunnerMode.DIRECT_SQL },
                                )
                            } else {
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 26.dp,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "قوالب استعلامات سريعة (تتكيف مع الجدول المحدد):",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = IdeTextSecondary,
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(PdoQueryTemplate.entries) { tmpl ->
                                                LiquidGlassChip(
                                                    label = tmpl.label,
                                                    selected = false,
                                                    onClick = { viewModel.applyPdoTemplate(tmpl) },
                                                )
                                            }
                                        }

                                        if (runnerMode == QueryRunnerMode.PHP_PDO) {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(1.dp, Color(0x385CCBFF)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(210.dp),
                                            ) {
                                                CodeEditorView(
                                                    value = pdoTfv,
                                                    onValueChange = { next ->
                                                        pdoTfv = next
                                                        viewModel.onPdoCodeInputChange(next.text)
                                                    },
                                                    language = CodeLanguage.PHP,
                                                    config = CodeEditorConfig(
                                                        fontSizeSp = 12.5f,
                                                        wordWrap = true,
                                                        showStatusBar = false,
                                                        showMinimap = false,
                                                    ),
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                LiquidGlassPrimaryButton(
                                                    onClick = { viewModel.runPhpPdoQuery() },
                                                    cornerRadius = 16.dp,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("run_pdo_btn"),
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("تشغيل عبر PHP PDO", color = Color.White, fontWeight = FontWeight.Bold)
                                                }
                                                LiquidGlassIconButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(pdoTfv.text))
                                                        viewModel.showToast("تم نسخ كود PDO")
                                                    },
                                                    size = 48.dp,
                                                    cornerRadius = 16.dp,
                                                    modifier = Modifier.testTag("copy_pdo_btn"),
                                                ) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = "نسخ كود PDO", tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(1.dp, Color(0x385CCBFF)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(170.dp),
                                            ) {
                                                CodeEditorView(
                                                    value = sqlTfv,
                                                    onValueChange = { next ->
                                                        sqlTfv = next
                                                        viewModel.onSqlInputChange(next.text)
                                                    },
                                                    language = CodeLanguage.SQL,
                                                    config = CodeEditorConfig(
                                                        fontSizeSp = 12.5f,
                                                        wordWrap = true,
                                                        showStatusBar = false,
                                                        showMinimap = false,
                                                    ),
                                                )
                                            }

                                            // Quick SQL keyword insertion strip for faster mobile editing
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    items(
                                                        listOf(
                                                            "SELECT * FROM ",
                                                            "WHERE ",
                                                            "INNER JOIN ",
                                                            "ORDER BY ",
                                                            "GROUP BY ",
                                                            "LIMIT 25;",
                                                            "CREATE TABLE ",
                                                            "INSERT INTO ",
                                                            "UPDATE ",
                                                            "DELETE FROM ",
                                                        ),
                                                    ) { kw ->
                                                        Surface(
                                                            color = LiquidGlassRecessed,
                                                            shape = RoundedCornerShape(9.dp),
                                                            border = BorderStroke(0.8.dp, Color(0x385CCBFF)),
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(9.dp))
                                                                .clickable {
                                                                    val s = sqlTfv.selection.start.coerceIn(0, sqlTfv.text.length)
                                                                    val e = sqlTfv.selection.end.coerceIn(s, sqlTfv.text.length)
                                                                    val nextTxt = sqlTfv.text.substring(0, s) + kw + sqlTfv.text.substring(e)
                                                                    sqlTfv = TextFieldValue(nextTxt, TextRange(s + kw.length))
                                                                    viewModel.onSqlInputChange(nextTxt)
                                                                },
                                                        ) {
                                                            Text(
                                                                text = kw.trim(),
                                                                fontFamily = JetBrainsMonoFamily,
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = LiquidRimCyan,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                LiquidGlassPrimaryButton(
                                                    onClick = { viewModel.runSqliteQuery() },
                                                    cornerRadius = 16.dp,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("run_sql_btn"),
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("تنفيذ استعلام SQL", color = Color.White, fontWeight = FontWeight.Bold)
                                                }
                                                LiquidGlassSecondaryButton(
                                                    onClick = { viewModel.saveCurrentSqlQueryAsFile() },
                                                    cornerRadius = 16.dp,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                                    modifier = Modifier.testTag("save_sql_to_editor_btn"),
                                                ) {
                                                    Icon(Icons.Default.Code, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("ملف .sql", color = LiquidRimCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Query Output Card
                                state.sqlResult?.let { res ->
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sql_query_result_card"),
                                        cornerRadius = 24.dp,
                                        isHighlighted = !res.isError,
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = res.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (res.isError) LogError else ServerEmerald,
                                            )

                                            res.rawPdoOutput?.let { output ->
                                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                    Surface(
                                                        color = LiquidGlassRecessed,
                                                        shape = RoundedCornerShape(14.dp),
                                                        border = BorderStroke(1.dp, Color(0x339FB2D9)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState()),
                                                    ) {
                                                        Text(
                                                            text = output,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = IdeTextPrimary,
                                                            modifier = Modifier.padding(12.dp),
                                                        )
                                                    }
                                                }
                                            }

                                            if (res.columns.isNotEmpty()) {
                                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                    Surface(
                                                        color = LiquidGlassRecessed,
                                                        shape = RoundedCornerShape(14.dp),
                                                        border = BorderStroke(1.dp, Color(0x339FB2D9)),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState()),
                                                    ) {
                                                        Column(modifier = Modifier.padding(8.dp)) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .background(IdeSurfaceElevated)
                                                                    .padding(vertical = 6.dp),
                                                            ) {
                                                                res.columns.forEach { col ->
                                                                    Text(
                                                                        text = col,
                                                                        fontFamily = JetBrainsMonoFamily,
                                                                        fontWeight = FontWeight.Bold,
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        color = LiquidRimCyan,
                                                                        modifier = Modifier
                                                                            .width(136.dp)
                                                                            .padding(horizontal = 8.dp),
                                                                    )
                                                                }
                                                            }
                                                            HorizontalDivider(color = IdeOutline)
                                                            if (res.rows.isEmpty()) {
                                                                Text(
                                                                    text = "(لا توجد صفوف)",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = IdeTextMuted,
                                                                    modifier = Modifier.padding(10.dp),
                                                                )
                                                            } else {
                                                                res.rows.forEach { row ->
                                                                    Row(modifier = Modifier.padding(vertical = 6.dp)) {
                                                                        row.forEach { cell ->
                                                                            Text(
                                                                                text = cell,
                                                                                fontFamily = JetBrainsMonoFamily,
                                                                                style = MaterialTheme.typography.bodySmall,
                                                                                color = IdeTextPrimary,
                                                                                modifier = Modifier
                                                                                    .width(136.dp)
                                                                                    .padding(horizontal = 8.dp),
                                                                            )
                                                                        }
                                                                    }
                                                                    HorizontalDivider(color = IdeOutline.copy(alpha = 0.4f))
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
                }
            }
        }
    }

    // Dialogs
    if (showCreateDbDialog) {
        CreateSqliteDatabaseDialog(
            onDismiss = { showCreateDbDialog = false },
            onCreate = { dbName, preset ->
                viewModel.createNewSqliteDatabaseWithPreset(dbName, preset)
                showCreateDbDialog = false
            },
        )
    }

    if (showCreateTableDialog) {
        CreateSqliteTableDialog(
            onDismiss = { showCreateTableDialog = false },
            onCreate = { tableName, cols ->
                viewModel.createSqliteTable(tableName, cols)
                showCreateTableDialog = false
            },
        )
    }

    showAddColumnTable?.let { tblName ->
        AddSqliteColumnDialog(
            tableName = tblName,
            onDismiss = { showAddColumnTable = null },
            onAddColumn = { col ->
                viewModel.addSqliteColumn(tblName, col)
                showAddColumnTable = null
            },
        )
    }

    showRenameTable?.let { oldName ->
        RenameSqliteTableDialog(
            oldName = oldName,
            onDismiss = { showRenameTable = null },
            onRename = { nextName ->
                viewModel.renameSqliteTable(oldName, nextName)
                showRenameTable = null
            },
        )
    }

    showInsertRowTable?.let { tbl ->
        SqliteRowEditorDialog(
            table = tbl,
            existingRow = null,
            onDismiss = { showInsertRowTable = null },
            onSave = { vals, nulls ->
                viewModel.insertSqliteRow(tbl.name, vals, nulls)
                showInsertRowTable = null
            },
        )
    }

    rowToEdit?.let { (tbl, row) ->
        SqliteRowEditorDialog(
            table = tbl,
            existingRow = row,
            onDismiss = { rowToEdit = null },
            onSave = { vals, nulls ->
                val rid = row.rowId
                if (rid != null) {
                    viewModel.updateSqliteRow(tbl.name, rid, vals, nulls)
                }
                rowToEdit = null
            },
        )
    }

    rowToDelete?.let { (tblName, row) ->
        AlertDialog(
            onDismissRequest = { rowToDelete = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("حذف الصف", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف الصف #${row.rowId} من الجدول '$tblName' نهائياً؟", color = IdeTextSecondary) },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    accentStart = LogError,
                    accentEnd = LogError,
                    cornerRadius = 16.dp,
                    onClick = {
                        row.rowId?.let { viewModel.deleteSqliteRow(tblName, it) }
                        rowToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_row_btn"),
                ) { Text("حذف", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { rowToDelete = null }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    tableToTruncate?.let { tblName ->
        AlertDialog(
            onDismissRequest = { tableToTruncate = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("تفريغ الجدول", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف جميع الصفوف داخل '$tblName' مع الإبقاء على بنية الجدول؟", color = IdeTextSecondary) },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    accentStart = LogError,
                    accentEnd = LogError,
                    cornerRadius = 16.dp,
                    onClick = {
                        viewModel.truncateSqliteTable(tblName)
                        tableToTruncate = null
                    },
                ) { Text("تفريغ البيانات", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { tableToTruncate = null }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    tableToDrop?.let { tblName ->
        AlertDialog(
            onDismissRequest = { tableToDrop = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("حذف الجدول", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف الجدول '$tblName' وجميع بياناته نهائياً؟", color = IdeTextSecondary) },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    accentStart = LogError,
                    accentEnd = LogError,
                    cornerRadius = 16.dp,
                    onClick = {
                        viewModel.dropSqliteTable(tblName)
                        tableToDrop = null
                    },
                ) { Text("حذف", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { tableToDrop = null }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    if (confirmDeleteDb && state.selectedSqliteFile != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDb = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("حذف قاعدة البيانات", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("هل تريد حذف الملف '${state.selectedSqliteFile}' من المشروع نهائياً؟", color = IdeTextSecondary) },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    accentStart = LogError,
                    accentEnd = LogError,
                    cornerRadius = 16.dp,
                    onClick = {
                        viewModel.deleteSelectedSqliteDatabase()
                        confirmDeleteDb = false
                    },
                ) { Text("حذف", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDb = false }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }
}

@Composable
private fun DbMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = accent.copy(alpha = 0.11f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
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
