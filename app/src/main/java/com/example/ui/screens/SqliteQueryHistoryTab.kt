package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.sqlite.SqliteQueryHistoryEntry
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
import com.example.ui.theme.LogWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class QueryHistoryFilter(val label: String, val tagSuffix: String) {
    ALL("الكل", "all"),
    SQL("SQL", "sql"),
    PDO("PDO", "pdo"),
    PINNED("المثبّتة", "pinned"),
    ERRORS("الأخطاء", "errors"),
}

@Composable
fun SqliteQueryHistoryTab(
    entries: List<SqliteQueryHistoryEntry>,
    onRerunEntry: (SqliteQueryHistoryEntry) -> Unit,
    onEditEntry: (SqliteQueryHistoryEntry) -> Unit,
    onCopyEntry: (SqliteQueryHistoryEntry) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearHistory: (keepPinned: Boolean) -> Unit,
    onGoToEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchText by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(QueryHistoryFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filteredEntries = remember(entries, searchText, activeFilter) {
        val q = searchText.trim()
        entries.filter { item ->
            val matchesFilter = when (activeFilter) {
                QueryHistoryFilter.ALL -> true
                QueryHistoryFilter.SQL -> !item.isPdo
                QueryHistoryFilter.PDO -> item.isPdo
                QueryHistoryFilter.PINNED -> item.isPinned
                QueryHistoryFilter.ERRORS -> item.isError
            }
            val matchesSearch = q.isEmpty() ||
                item.query.contains(q, ignoreCase = true) ||
                item.summary.contains(q, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val pinnedCount = remember(entries) { entries.count { it.isPinned } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("db_query_history_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header + Search + Filters Card
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = LiquidRimCyan,
                            modifier = Modifier.size(19.dp),
                        )
                        Column {
                            Text(
                                text = "سجل الاستعلامات (${entries.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = IdeTextPrimary,
                            )
                            Text(
                                text = "أعد تشغيل أي استعلام فوراً أو افتحه للتعديل",
                                style = MaterialTheme.typography.labelSmall,
                                color = IdeTextSecondary,
                            )
                        }
                    }
                    if (entries.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("history_clear_all_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = LogError,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("مسح", color = LogError, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (entries.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "ابحث في أوامر SQL أو PDO...",
                                fontSize = 12.sp,
                                color = IdeTextMuted,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "بحث في السجل",
                                tint = LiquidRimCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchText.isNotEmpty()) {
                                IconButton(onClick = { searchText = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "مسح البحث",
                                        tint = IdeTextSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = LiquidGlassRecessed,
                            unfocusedContainerColor = LiquidGlassRecessed,
                            focusedBorderColor = LiquidRimCyan,
                            unfocusedBorderColor = Color(0x339FB2D9),
                            focusedTextColor = IdeTextPrimary,
                            unfocusedTextColor = IdeTextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_search_input"),
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(QueryHistoryFilter.entries, key = { it.name }) { filter ->
                            val countLabel = when (filter) {
                                QueryHistoryFilter.ALL -> "${filter.label} (${entries.size})"
                                QueryHistoryFilter.PINNED -> "${filter.label} ($pinnedCount)"
                                else -> filter.label
                            }
                            val accent = when (filter) {
                                QueryHistoryFilter.SQL -> LiquidRimViolet
                                QueryHistoryFilter.PDO -> LiquidRimCyan
                                QueryHistoryFilter.PINNED -> LogWarning
                                QueryHistoryFilter.ERRORS -> LogError
                                QueryHistoryFilter.ALL -> ServerEmerald
                            }
                            LiquidGlassChip(
                                label = countLabel,
                                selected = activeFilter == filter,
                                accentColor = accent,
                                onClick = { activeFilter = filter },
                                modifier = Modifier.testTag("history_filter_${filter.tagSuffix}"),
                            )
                        }
                    }
                }
            }
        }

        // Entries List or Empty State
        if (entries.isEmpty()) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_empty_state"),
                cornerRadius = 24.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = LiquidRimCyan.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = "لا يوجد سجل استعلامات بعد",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                    Text(
                        text = "كل استعلام SQL أو PHP PDO تقوم بتنفيذه على هذه القاعدة سيُحفظ هنا تلقائياً لتتمكن من إعادة تشغيله أو تعديله بسرعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                    LiquidGlassSecondaryButton(
                        onClick = onGoToEditor,
                        cornerRadius = 15.dp,
                        modifier = Modifier.testTag("history_go_to_editor_btn"),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = LiquidRimCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("كتابة استعلام الآن", color = LiquidRimCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (filteredEntries.isEmpty()) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "لا توجد نتائج مطابقة للفلتر أو البحث الحالي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                    )
                    TextButton(
                        onClick = {
                            searchText = ""
                            activeFilter = QueryHistoryFilter.ALL
                        },
                    ) {
                        Text("إعادة ضبط الفلتر", color = LiquidRimCyan)
                    }
                }
            }
        } else {
            filteredEntries.forEachIndexed { idx, entry ->
                QueryHistoryEntryCard(
                    entry = entry,
                    index = idx,
                    onRerun = { onRerunEntry(entry) },
                    onEdit = { onEditEntry(entry) },
                    onCopy = { onCopyEntry(entry) },
                    onTogglePin = { onTogglePin(entry.id) },
                    onDelete = { onDeleteEntry(entry.id) },
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = LiquidGlassFillHeavy,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text("مسح سجل الاستعلامات", color = IdeTextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = if (pinnedCount > 0) {
                        "هل تريد مسح جميع الاستعلامات بما فيها ($pinnedCount) المثبّتة أم الاحتفاظ بالمثبّتة؟"
                    } else {
                        "هل تريد مسح جميع الاستعلامات المحفوظة لهذه القاعدة؟"
                    },
                    color = IdeTextSecondary,
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pinnedCount > 0) {
                        LiquidGlassSecondaryButton(
                            onClick = {
                                onClearHistory(true)
                                showClearConfirm = false
                            },
                            cornerRadius = 14.dp,
                        ) {
                            Text("إبقاء المثبّتة", color = LiquidRimCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    LiquidGlassPrimaryButton(
                        accentStart = LogError,
                        accentEnd = LogError,
                        cornerRadius = 14.dp,
                        onClick = {
                            onClearHistory(false)
                            showClearConfirm = false
                        },
                        modifier = Modifier.testTag("confirm_clear_history_btn"),
                    ) {
                        Text("مسح الكل", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("إلغاء", color = IdeTextSecondary)
                }
            },
        )
    }
}

@Composable
private fun QueryHistoryEntryCard(
    entry: SqliteQueryHistoryEntry,
    index: Int,
    onRerun: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val modeAccent = if (entry.isPdo) LiquidRimCyan else LiquidRimViolet
    val statusColor = if (entry.isError) LogError else ServerEmerald
    val timeLabel = remember(entry.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(entry.timestampMs))
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_entry_card_$index"),
        cornerRadius = 22.dp,
        isHighlighted = entry.isPinned,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Top Meta Row: Mode badge, status, duration, timestamp, pin & delete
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
                        color = modeAccent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.8.dp, modeAccent.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = if (entry.isPdo) "PDO" else "SQL",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = modeAccent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Icon(
                        imageVector = if (entry.isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                        contentDescription = if (entry.isError) "خطأ" else "نجاح",
                        tint = statusColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "${entry.durationMs}ms • $timeLabel",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.5.sp,
                        color = IdeTextMuted,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("history_pin_btn_$index"),
                    ) {
                        Icon(
                            imageVector = if (entry.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (entry.isPinned) "إلغاء التثبيت" else "تثبيت الاستعلام",
                            tint = if (entry.isPinned) LogWarning else IdeTextMuted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("history_delete_btn_$index"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف من السجل",
                            tint = IdeTextMuted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            // Code Preview Block (tap to open in editor)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = LiquidGlassRecessed,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        0.8.dp,
                        if (entry.isError) LogError.copy(alpha = 0.4f) else Color(0x309FB2D9),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onEdit() },
                ) {
                    Text(
                        text = entry.query,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = IdeTextPrimary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                    )
                }
            }

            // Execution Summary
            if (entry.summary.isNotBlank()) {
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Quick Action Buttons: Re-run | Edit | Copy
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassPrimaryButton(
                    onClick = onRerun,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("history_rerun_btn_$index"),
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("إعادة تشغيل", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                LiquidGlassSecondaryButton(
                    onClick = onEdit,
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("history_edit_btn_$index"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = LiquidRimCyan,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("تعديل", color = LiquidRimCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                LiquidGlassIconButton(
                    onClick = onCopy,
                    size = 42.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.testTag("history_copy_btn_$index"),
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "نسخ الاستعلام",
                        tint = IdeTextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
