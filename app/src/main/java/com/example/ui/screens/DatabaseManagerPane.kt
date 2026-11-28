package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.editor.CodeEditorConfig
import com.example.ui.editor.CodeEditorView
import com.example.ui.editor.CodeLanguage
import com.example.ui.sqlite.PdoQueryTemplate
import com.example.ui.sqlite.SqliteColumnInfo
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
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassRecessed
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.LogWarning
import com.example.ui.theme.ServerEmerald
import com.example.ui.viewmodel.PhpStudioViewModel
import com.example.ui.viewmodel.WorkspaceUiState
import java.io.File

private enum class QueryRunnerMode {
    PHP_PDO,
    DIRECT_SQL,
}

@Composable
fun DatabasePane(
    viewModel: PhpStudioViewModel,
    state: WorkspaceUiState,
) {
    val clipboard = LocalClipboardManager.current
    var runnerMode by remember { mutableStateOf(QueryRunnerMode.PHP_PDO) }
    var showCreateDbDialog by remember { mutableStateOf(false) }
    var showCreateTableDialog by remember { mutableStateOf(false) }
    var showInsertRowTable by remember { mutableStateOf<SqliteTableInfo?>(null) }
    var tableToDrop by remember { mutableStateOf<String?>(null) }
    var confirmDeleteDb by remember { mutableStateOf(false) }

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
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("إدارة قواعد بيانات SQLite و PDO", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                Text(
                    "عرض الجداول، البنية، وتنفيذ استعلامات PDO مباشرة",
                    style = MaterialTheme.typography.bodySmall,
                    color = IdeTextSecondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LiquidGlassSecondaryButton(
                    onClick = { showCreateDbDialog = true },
                    cornerRadius = 15.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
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
                    Icon(Icons.Default.Storage, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(32.dp))
                    Text("لا توجد قواعد بيانات SQLite في المشروع حالياً", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                    Text(
                        "أنشئ قاعدة بيانات جديدة الآن أو شغّل مشروع PHP يستخدم new PDO('sqlite:' . __DIR__ . '/data.db') لتظهر هنا تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                    LiquidGlassPrimaryButton(
                        onClick = { showCreateDbDialog = true },
                        cornerRadius = 18.dp,
                        modifier = Modifier.fillMaxWidth().testTag("empty_create_db_btn"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إنشاء قاعدة بيانات SQLite جديدة", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.sqliteFiles) { dbPath ->
                            val sizeKb = remember(state.project?.rootPath, dbPath) {
                                val f = state.project?.rootPath?.let { File(it, dbPath) }
                                val bytes = f?.length() ?: 0L
                                if (bytes < 1024) "${bytes}B" else "${bytes / 1024}KB"
                            }
                            LiquidGlassChip(
                                label = "$dbPath ($sizeKb)",
                                selected = state.selectedSqliteFile == dbPath,
                                leadingIcon = Icons.Default.Storage,
                                onClick = { viewModel.selectSqliteFile(dbPath) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassSecondaryButton(
                            onClick = { viewModel.generatePdoConnectionFile() },
                            cornerRadius = 16.dp,
                            modifier = Modifier.weight(1f).testTag("generate_pdo_file_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("توليد ملف اتصال PDO", color = LiquidRimCyan, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        LiquidGlassIconButton(
                            onClick = { confirmDeleteDb = true },
                            size = 48.dp,
                            cornerRadius = 16.dp,
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف القاعدة", tint = LogError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            modifier = Modifier.testTag("create_table_btn"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("جدول جديد", color = LiquidRimCyan)
                        }
                    }

                    if (state.sqliteTables.isEmpty()) {
                        Text(
                            "لا توجد جداول داخل هذه القاعدة بعد. أنشئ جدولاً جديداً أو نفّذ CREATE TABLE عبر PDO.",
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
                                )
                            }
                        }

                        selectedTable?.let { tbl ->
                            HorizontalDivider(color = IdeOutline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = "Schema: ${tbl.name} (${tbl.columns.size} cols)",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidRimCyan,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { showInsertRowTable = tbl },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("insert_row_btn"),
                                    ) {
                                        Icon(Icons.Default.PostAdd, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("إضافة صف", color = LiquidRimCyan, style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(
                                        onClick = { tableToDrop = tbl.name },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text("حذف الجدول", color = LogError, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(tbl.columns, key = { it.name }) { col ->
                                    Surface(
                                        color = LiquidGlassRecessed,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, Color(0x339FB2D9)),
                                    ) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                if (col.isPrimaryKey) {
                                                    Icon(
                                                        Icons.Default.Key,
                                                        contentDescription = "Primary Key",
                                                        tint = LogWarning,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                                Text(
                                                    text = col.name,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = IdeTextPrimary,
                                                )
                                                Text(
                                                    text = col.type,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LiquidRimViolet,
                                                )
                                                if (col.notNull && !col.isPrimaryKey) {
                                                    Text(
                                                        text = "NN",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = IdeTextMuted,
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

            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassChip(
                            label = "استعلامات PDO (PHP)",
                            selected = runnerMode == QueryRunnerMode.PHP_PDO,
                            onClick = { runnerMode = QueryRunnerMode.PHP_PDO },
                            modifier = Modifier.testTag("mode_php_pdo_chip"),
                        )
                        LiquidGlassChip(
                            label = "SQL مباشر",
                            selected = runnerMode == QueryRunnerMode.DIRECT_SQL,
                            accentColor = LiquidRimViolet,
                            onClick = { runnerMode = QueryRunnerMode.DIRECT_SQL },
                            modifier = Modifier.testTag("mode_direct_sql_chip"),
                        )
                    }

                    Text(
                        text = "قوالب استعلامات أساسية (تتكيف مع الجدول المحدد):",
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
                                modifier = Modifier.weight(1f).testTag("run_pdo_btn"),
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تشغيل عبر PHP PDO", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            LiquidGlassIconButton(
                                onClick = { clipboard.setText(AnnotatedString(pdoTfv.text)) },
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
                                .height(140.dp),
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

                        LiquidGlassPrimaryButton(
                            onClick = { viewModel.runSqliteQuery() },
                            cornerRadius = 16.dp,
                            modifier = Modifier.fillMaxWidth().testTag("run_sql_btn"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تنفيذ استعلام SQL", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            state.sqlResult?.let { res ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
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
                                                    modifier = Modifier.width(136.dp).padding(horizontal = 8.dp),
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
                                                            modifier = Modifier.width(136.dp).padding(horizontal = 8.dp),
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
        Spacer(Modifier.height(16.dp))
    }

    if (showCreateDbDialog) {
        var dbName by remember { mutableStateOf("database.db") }
        var createSampleTable by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showCreateDbDialog = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("إنشاء قاعدة بيانات SQLite", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LiquidGlassTextField(
                            value = dbName,
                            onValueChange = { dbName = it },
                            placeholder = "Database file (e.g. app.db)",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = createSampleTable, onCheckedChange = { createSampleTable = it })
                        Text("إنشاء جدول مبدئي (items)", style = MaterialTheme.typography.bodyMedium, color = IdeTextPrimary)
                    }
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        viewModel.createNewSqliteDatabase(dbName, createSampleTable)
                        showCreateDbDialog = false
                    },
                    cornerRadius = 16.dp,
                ) { Text("إنشاء", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDbDialog = false }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    if (showCreateTableDialog) {
        var tableName by remember { mutableStateOf("users") }
        val columns = remember {
            mutableStateListOf(
                SqliteColumnInfo("id", "INTEGER", notNull = true, isPrimaryKey = true),
                SqliteColumnInfo("name", "TEXT", notNull = true, isPrimaryKey = false),
                SqliteColumnInfo("email", "TEXT", notNull = false, isPrimaryKey = false),
            )
        }
        AlertDialog(
            onDismissRequest = { showCreateTableDialog = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("إنشاء جدول جديد", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LiquidGlassTextField(
                            value = tableName,
                            onValueChange = { tableName = it },
                            placeholder = "Table name",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text("الأعمدة:", style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                    columns.forEachIndexed { idx, col ->
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LiquidGlassTextField(
                                    value = col.name,
                                    onValueChange = { columns[idx] = col.copy(name = it) },
                                    placeholder = "Col",
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                LiquidGlassChip(
                                    label = col.type,
                                    selected = true,
                                    onClick = {
                                        val nextType = when (col.type) {
                                            "INTEGER" -> "TEXT"
                                            "TEXT" -> "REAL"
                                            else -> "INTEGER"
                                        }
                                        columns[idx] = col.copy(type = nextType)
                                    },
                                )
                                if (columns.size > 1) {
                                    IconButton(
                                        onClick = { columns.removeAt(idx) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف العمود", tint = LogError)
                                    }
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            columns.add(SqliteColumnInfo("col_${columns.size + 1}", "TEXT", notNull = false, isPrimaryKey = false))
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة عمود", color = LiquidRimCyan)
                    }
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        viewModel.createSqliteTable(tableName, columns.toList())
                        showCreateTableDialog = false
                    },
                    cornerRadius = 16.dp,
                ) { Text("إنشاء الجدول", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateTableDialog = false }) { Text("إلغاء", color = IdeTextSecondary) }
            },
        )
    }

    showInsertRowTable?.let { tbl ->
        val editableCols = remember(tbl) { tbl.columns.filterNot { it.isPrimaryKey } }
        val fieldValues = remember(tbl) {
            mutableStateOf(editableCols.associate { it.name to "" })
        }
        AlertDialog(
            onDismissRequest = { showInsertRowTable = null },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(28.dp),
            title = { Text("إضافة صف إلى ${tbl.name}", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    editableCols.forEach { col ->
                        LiquidGlassTextField(
                            value = fieldValues.value[col.name].orEmpty(),
                            onValueChange = { v ->
                                fieldValues.value = fieldValues.value + (col.name to v)
                            },
                            placeholder = "${col.name} (${col.type})",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                LiquidGlassPrimaryButton(
                    onClick = {
                        viewModel.insertSqliteRow(tbl.name, fieldValues.value)
                        showInsertRowTable = null
                    },
                    cornerRadius = 16.dp,
                ) { Text("إدراج", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showInsertRowTable = null }) { Text("إلغاء", color = IdeTextSecondary) }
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
