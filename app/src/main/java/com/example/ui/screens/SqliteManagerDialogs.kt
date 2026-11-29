package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.ui.sqlite.SqliteColumnInfo
import com.example.ui.sqlite.SqliteStarterPreset
import com.example.ui.sqlite.SqliteTableInfo
import com.example.ui.sqlite.SqliteTableRow
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LogError

@Composable
fun CreateSqliteDatabaseDialog(
    onDismiss: () -> Unit,
    onCreate: (fileName: String, preset: SqliteStarterPreset) -> Unit,
) {
    var dbName by remember { mutableStateOf("database.db") }
    var selectedPreset by remember { mutableStateOf(SqliteStarterPreset.TASKS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        shape = RoundedCornerShape(28.dp),
        title = { Text("إنشاء قاعدة بيانات SQLite", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LiquidGlassTextField(
                        value = dbName,
                        onValueChange = { dbName = it },
                        placeholder = "Database file (e.g. app.db or data.sqlite)",
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_db_name_input"),
                    )
                }

                Text("قالب الجداول المبدئي:", style = MaterialTheme.typography.labelMedium, color = IdeTextSecondary)

                SqliteStarterPreset.entries.forEach { preset ->
                    val isSelected = selectedPreset == preset
                    LiquidGlassCard(
                        cornerRadius = 16.dp,
                        isHighlighted = isSelected,
                        onClick = { selectedPreset = preset },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("db_preset_${preset.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedPreset = preset },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = LiquidRimCyan,
                                    unselectedColor = IdeTextSecondary,
                                ),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.title, style = MaterialTheme.typography.titleSmall, color = IdeTextPrimary)
                                Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = IdeTextSecondary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            LiquidGlassPrimaryButton(
                onClick = { onCreate(dbName, selectedPreset) },
                cornerRadius = 16.dp,
                modifier = Modifier.testTag("confirm_create_db_btn"),
            ) {
                Text("إنشاء القاعدة", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = IdeTextSecondary) }
        },
    )
}

@Composable
fun CreateSqliteTableDialog(
    onDismiss: () -> Unit,
    onCreate: (tableName: String, columns: List<SqliteColumnInfo>) -> Unit,
) {
    var tableName by remember { mutableStateOf("users") }
    val columns = remember {
        mutableStateListOf(
            SqliteColumnInfo("id", "INTEGER", notNull = true, isPrimaryKey = true),
            SqliteColumnInfo("name", "TEXT", notNull = true, isPrimaryKey = false),
            SqliteColumnInfo("email", "TEXT", notNull = false, isPrimaryKey = false),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_table_name_input"),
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
                                        "REAL" -> "BLOB"
                                        else -> "INTEGER"
                                    }
                                    columns[idx] = col.copy(type = nextType)
                                },
                            )
                            if (columns.size > 1) {
                                IconButton(
                                    onClick = { columns.removeAt(idx) },
                                    modifier = Modifier.size(34.dp),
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
                onClick = { onCreate(tableName, columns.toList()) },
                cornerRadius = 16.dp,
                modifier = Modifier.testTag("confirm_create_table_btn"),
            ) {
                Text("إنشاء الجدول", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = IdeTextSecondary) }
        },
    )
}

@Composable
fun AddSqliteColumnDialog(
    tableName: String,
    onDismiss: () -> Unit,
    onAddColumn: (SqliteColumnInfo) -> Unit,
) {
    var colName by remember { mutableStateOf("") }
    var colType by remember { mutableStateOf("TEXT") }
    var notNull by remember { mutableStateOf(false) }
    var defaultVal by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        shape = RoundedCornerShape(28.dp),
        title = { Text("إضافة عمود إلى $tableName", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LiquidGlassTextField(
                        value = colName,
                        onValueChange = { colName = it },
                        placeholder = "Column name (e.g. phone)",
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_column_name_input"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("TEXT", "INTEGER", "REAL", "BLOB").forEach { t ->
                        LiquidGlassChip(
                            label = t,
                            selected = colType == t,
                            onClick = { colType = t },
                        )
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LiquidGlassTextField(
                        value = defaultVal,
                        onValueChange = { defaultVal = it },
                        placeholder = "Default value (optional)",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = notNull, onCheckedChange = { notNull = it })
                    Text("NOT NULL (قيمة مطلوبة)", style = MaterialTheme.typography.bodySmall, color = IdeTextPrimary)
                }
            }
        },
        confirmButton = {
            LiquidGlassPrimaryButton(
                onClick = {
                    onAddColumn(
                        SqliteColumnInfo(
                            name = colName,
                            type = colType,
                            notNull = notNull,
                            isPrimaryKey = false,
                            defaultValue = defaultVal.takeIf { it.isNotBlank() },
                        ),
                    )
                },
                cornerRadius = 16.dp,
                modifier = Modifier.testTag("confirm_add_column_btn"),
            ) {
                Text("إضافة العمود", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = IdeTextSecondary) }
        },
    )
}

@Composable
fun SqliteRowEditorDialog(
    table: SqliteTableInfo,
    existingRow: SqliteTableRow? = null,
    onDismiss: () -> Unit,
    onSave: (values: Map<String, String>, nullColumns: Set<String>) -> Unit,
) {
    val isEdit = existingRow != null
    val editableCols = remember(table, isEdit) {
        if (isEdit) {
            table.columns
        } else {
            table.columns.filterNot { it.isPrimaryKey && it.type.equals("INTEGER", true) }
                .ifEmpty { table.columns }
        }
    }

    var fieldValues by remember(table, existingRow) {
        val initial = editableCols.associate { col ->
            val colIdx = table.columns.indexOfFirst { it.name == col.name }
            val value = if (existingRow != null && colIdx in existingRow.values.indices) {
                if (existingRow.nullMask.getOrElse(colIdx) { false }) "" else existingRow.values[colIdx]
            } else {
                ""
            }
            col.name to value
        }
        mutableStateOf(initial)
    }

    var nullCols by remember(table, existingRow) {
        val initialNulls = if (existingRow != null) {
            editableCols.mapNotNull { col ->
                val idx = table.columns.indexOfFirst { it.name == col.name }
                if (idx >= 0 && existingRow.nullMask.getOrElse(idx) { false }) col.name else null
            }.toSet()
        } else {
            emptySet()
        }
        mutableStateOf(initialNulls)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = if (isEdit) "تعديل صف في ${table.name} (#${existingRow?.rowId})" else "إضافة صف إلى ${table.name}",
                color = IdeTextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                editableCols.forEach { col ->
                    val isNullChecked = col.name in nullCols
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${col.name} (${col.type})" + if (col.isPrimaryKey) " • PK" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidRimCyan,
                            )
                            if (!col.notNull && !col.isPrimaryKey) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = isNullChecked,
                                        onCheckedChange = { checked ->
                                            nullCols = if (checked) nullCols + col.name else nullCols - col.name
                                        },
                                    )
                                    Text("NULL", fontSize = 10.sp, color = IdeTextSecondary)
                                }
                            }
                        }
                        LiquidGlassTextField(
                            value = if (isNullChecked) "" else fieldValues[col.name].orEmpty(),
                            onValueChange = { v ->
                                nullCols = nullCols - col.name
                                fieldValues = fieldValues + (col.name to v)
                            },
                            placeholder = if (isNullChecked) "NULL" else "أدخل قيمة ${col.name}",
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("row_editor_input_${col.name}"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            LiquidGlassPrimaryButton(
                onClick = { onSave(fieldValues, nullCols) },
                cornerRadius = 16.dp,
                modifier = Modifier.testTag("confirm_row_editor_btn"),
            ) {
                Text(if (isEdit) "حفظ التعديلات" else "إدراج الصف", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = IdeTextSecondary) }
        },
    )
}

@Composable
fun RenameSqliteTableDialog(
    oldName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
) {
    var nextName by remember(oldName) { mutableStateOf(oldName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        shape = RoundedCornerShape(28.dp),
        title = { Text("إعادة تسمية الجدول", color = IdeTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LiquidGlassTextField(
                    value = nextName,
                    onValueChange = { nextName = it },
                    placeholder = "New table name",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            LiquidGlassPrimaryButton(
                onClick = { onRename(nextName) },
                cornerRadius = 16.dp,
            ) { Text("حفظ", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = IdeTextSecondary) }
        },
    )
}
