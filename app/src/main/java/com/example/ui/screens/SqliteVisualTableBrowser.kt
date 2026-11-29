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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.sqlite.SqliteTableInfo
import com.example.ui.sqlite.SqliteTablePage
import com.example.ui.sqlite.SqliteTableRow
import com.example.ui.theme.IdeOutline
import com.example.ui.theme.IdeSurfaceElevated
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassFillClear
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

/**
 * Interactive Visual Table Browser for browsing, searching, sorting, paginating,
 * inserting, editing, and deleting SQLite rows visually.
 */
@Composable
fun SqliteVisualTableBrowser(
    table: SqliteTableInfo,
    page: SqliteTablePage?,
    isLoading: Boolean,
    filterText: String,
    onFilterChange: (String) -> Unit,
    onApplyFilter: (String) -> Unit,
    onSortColumn: (String) -> Unit,
    onPageChange: (Int) -> Unit,
    onReload: () -> Unit,
    onInsertRow: () -> Unit,
    onEditRow: (SqliteTableRow) -> Unit,
    onDeleteRow: (SqliteTableRow) -> Unit,
    onExportCsv: () -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("visual_table_browser_card"),
        cornerRadius = 26.dp,
        isHighlighted = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Browser Header + Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.TableRows,
                        contentDescription = null,
                        tint = LiquidRimCyan,
                        modifier = Modifier.size(19.dp),
                    )
                    Column {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = table.name,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val statsText = if (page != null) {
                            "${page.totalRows} صف • ${table.columns.size} أعمدة • ${page.durationMs}ms"
                        } else {
                            "${table.rowCount} صف • ${table.columns.size} أعمدة"
                        }
                        Text(
                            text = statsText,
                            style = MaterialTheme.typography.labelSmall,
                            color = IdeTextSecondary,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassPrimaryButton(
                        onClick = onInsertRow,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        modifier = Modifier.testTag("insert_row_btn"),
                    ) {
                        Icon(Icons.Default.PostAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("صف جديد", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    LiquidGlassIconButton(
                        onClick = onExportCsv,
                        size = 40.dp,
                        cornerRadius = 13.dp,
                        modifier = Modifier.testTag("db_export_csv_btn"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "تصدير الجدول CSV", tint = ServerEmerald, modifier = Modifier.size(18.dp))
                    }
                    LiquidGlassIconButton(
                        onClick = onReload,
                        size = 40.dp,
                        cornerRadius = 13.dp,
                        modifier = Modifier.testTag("db_browser_reload_btn"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث الصفوف", tint = LiquidRimCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Live Search / Filter Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LiquidGlassTextField(
                    value = filterText,
                    onValueChange = { next ->
                        onFilterChange(next)
                        onApplyFilter(next)
                    },
                    placeholder = "ابحث وفلتر في صفوف ${table.name}...",
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = IdeTextMuted, modifier = Modifier.size(17.dp))
                    },
                    trailingIcon = if (filterText.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = {
                                    onFilterChange("")
                                    onApplyFilter("")
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "مسح البحث", tint = IdeTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("db_browser_search_input"),
                )
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(100.dp)),
                    color = LiquidRimCyan,
                    trackColor = LiquidGlassFillClear,
                )
            }

            if (page?.errorMessage != null) {
                Text(
                    text = page.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = LogError,
                )
            }

            // Visual Scrollable Data Grid
            val columns = page?.columns?.takeIf { it.isNotEmpty() } ?: table.columns
            val rows = page?.rows.orEmpty()
            val canMutateRows = page?.hasRowId != false

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = LiquidGlassRecessed,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0x385CCBFF)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("visual_table_data_grid"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        // Header Row with Click-to-Sort Columns
                        Row(
                            modifier = Modifier
                                .background(IdeSurfaceElevated.copy(alpha = 0.92f))
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (canMutateRows) {
                                Box(
                                    modifier = Modifier.width(86.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Actions",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IdeTextMuted,
                                    )
                                }
                            }
                            columns.forEach { col ->
                                val isSorted = page?.sortColumn == col.name
                                Row(
                                    modifier = Modifier
                                        .width(148.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSortColumn(col.name) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("db_col_header_${col.name}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (col.isPrimaryKey) {
                                        Icon(
                                            Icons.Default.Key,
                                            contentDescription = "Primary Key",
                                            tint = LogWarning,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = col.name,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSorted) Color.White else LiquidRimCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = col.type,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 9.sp,
                                            color = LiquidRimViolet.copy(alpha = 0.9f),
                                            maxLines = 1,
                                        )
                                    }
                                    if (isSorted) {
                                        Icon(
                                            imageVector = if (page?.sortAsc != false) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                            contentDescription = if (page?.sortAsc != false) "تصاعدي" else "تنازلي",
                                            tint = LiquidRimCyan,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = IdeOutline)

                        // Data Rows or Empty State
                        if (rows.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 22.dp),
                            ) {
                                Text(
                                    text = if (filterText.isNotBlank()) {
                                        "No rows match \"$filterText\""
                                    } else {
                                        "Table is empty — tap '+ صف جديد' to insert a row."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IdeTextMuted,
                                )
                            }
                        } else {
                            rows.forEachIndexed { rowIdx, row ->
                                val zebraBg = if (rowIdx % 2 == 0) {
                                    Color.Transparent
                                } else {
                                    Color(0x1478AAFF)
                                }
                                Row(
                                    modifier = Modifier
                                        .background(zebraBg)
                                        .clickable(enabled = canMutateRows && row.rowId != null) {
                                            onEditRow(row)
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                        .testTag("db_browser_row_$rowIdx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (canMutateRows) {
                                        Row(
                                            modifier = Modifier.width(86.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            IconButton(
                                                onClick = { onEditRow(row) },
                                                enabled = row.rowId != null,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("db_edit_row_$rowIdx"),
                                            ) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = "تعديل الصف",
                                                    tint = LiquidRimCyan,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteRow(row) },
                                                enabled = row.rowId != null,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("db_delete_row_$rowIdx"),
                                            ) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "حذف الصف",
                                                    tint = LogError,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }

                                    row.values.forEachIndexed { colIdx, cellVal ->
                                        val isNull = row.nullMask.getOrElse(colIdx) { false }
                                        Box(
                                            modifier = Modifier
                                                .width(148.dp)
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            if (isNull) {
                                                Surface(
                                                    color = IdeTextMuted.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp),
                                                ) {
                                                    Text(
                                                        text = "NULL",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 10.sp,
                                                        fontStyle = FontStyle.Italic,
                                                        color = IdeTextMuted,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = cellVal,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 11.5.sp,
                                                    color = IdeTextPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = IdeOutline.copy(alpha = 0.35f))
                            }
                        }
                    }
                }
            }

            // Pagination Bar
            if (page != null) {
                val currentPage = page.page
                val totalPages = page.totalPages
                val startIdx = if (page.totalRows == 0L) 0L else (currentPage.toLong() * page.pageSize) + 1L
                val endIdx = minOf((currentPage.toLong() + 1L) * page.pageSize, page.totalRows)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (page.totalRows > 0L) {
                            "عرض $startIdx–$endIdx من ${page.totalRows} • صفحة ${currentPage + 1} / $totalPages"
                        } else {
                            "0 صفوف"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = IdeTextSecondary,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassIconButton(
                            onClick = { if (currentPage > 0) onPageChange(currentPage - 1) },
                            size = 40.dp,
                            cornerRadius = 12.dp,
                            isActive = currentPage > 0,
                            modifier = Modifier.testTag("db_page_prev_btn"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "الصفحة السابقة",
                                tint = if (currentPage > 0) IdeTextPrimary else IdeTextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        LiquidGlassIconButton(
                            onClick = { if (currentPage + 1 < totalPages) onPageChange(currentPage + 1) },
                            size = 40.dp,
                            cornerRadius = 12.dp,
                            isActive = currentPage + 1 < totalPages,
                            modifier = Modifier.testTag("db_page_next_btn"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "الصفحة التالية",
                                tint = if (currentPage + 1 < totalPages) IdeTextPrimary else IdeTextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Detailed Table Schema Inspector & Structure Actions (Add Column, Rename, Truncate, Drop, Copy DDL).
 */
@Composable
fun SqliteSchemaInspectorSection(
    table: SqliteTableInfo,
    onAddColumn: () -> Unit,
    onRenameTable: () -> Unit,
    onTruncateTable: () -> Unit,
    onDropTable: () -> Unit,
    onCopiedDdl: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sqlite_schema_inspector_card"),
        cornerRadius = 26.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "بنية الجدول والأعمدة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${table.name} • ${table.columns.size} cols • ${table.indexNames.size} indexes",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidRimCyan,
                        )
                    }
                }
                LiquidGlassSecondaryButton(
                    onClick = onAddColumn,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                    modifier = Modifier.testTag("db_add_column_btn"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إضافة عمود", color = LiquidRimCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Column Cards List
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                table.columns.forEach { col ->
                    Surface(
                        color = LiquidGlassRecessed,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x309FB2D9)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (col.isPrimaryKey) {
                                        Icon(
                                            Icons.Default.Key,
                                            contentDescription = "Primary Key",
                                            tint = LogWarning,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    Text(
                                        text = col.name,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IdeTextPrimary,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SchemaTagBadge(text = col.type, accent = LiquidRimViolet)
                                    if (col.isPrimaryKey) {
                                        SchemaTagBadge(text = "PK", accent = LogWarning)
                                    }
                                    if (col.notNull && !col.isPrimaryKey) {
                                        SchemaTagBadge(text = "NOT NULL", accent = LiquidRimCyan)
                                    }
                                    if (!col.defaultValue.isNullOrBlank()) {
                                        SchemaTagBadge(text = "DEF: ${col.defaultValue}", accent = ServerEmerald)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Table Maintenance Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassSecondaryButton(
                    onClick = onRenameTable,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).testTag("db_rename_table_btn"),
                ) {
                    Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إعادة تسمية", color = IdeTextPrimary, fontSize = 11.sp, maxLines = 1)
                }
                LiquidGlassSecondaryButton(
                    onClick = onTruncateTable,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).testTag("db_truncate_table_btn"),
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, tint = LogWarning, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تفريغ", color = LogWarning, fontSize = 11.sp, maxLines = 1)
                }
                LiquidGlassSecondaryButton(
                    onClick = onDropTable,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).testTag("db_drop_table_btn"),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = LogError, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("حذف الجدول", color = LogError, fontSize = 11.sp, maxLines = 1)
                }
            }

            // Raw CREATE TABLE DDL Preview
            if (table.createSql.isNotBlank()) {
                HorizontalDivider(color = IdeOutline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "تعريف DDL (CREATE TABLE)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = IdeTextSecondary,
                    )
                    LiquidGlassIconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(table.createSql))
                            onCopiedDdl()
                        },
                        size = 36.dp,
                        cornerRadius = 11.dp,
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "نسخ DDL", tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Surface(
                        color = LiquidGlassRecessed,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x2E9FB2D9)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = table.createSql,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = IdeTextPrimary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SchemaTagBadge(
    text: String,
    accent: Color,
) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.42f)),
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
