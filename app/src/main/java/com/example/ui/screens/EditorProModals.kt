package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiQuickFixUiState
import com.example.data.local.DiffLine
import com.example.data.local.DiffLineKind
import com.example.data.local.FileHistorySnapshot
import com.example.data.local.LocalHistoryAndBookmarksStore
import com.example.ui.theme.IdeTextMuted
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.IdeTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidGlassPrimaryButton
import com.example.ui.theme.LiquidGlassSecondaryButton
import com.example.ui.theme.LiquidGlassTextField
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class QuickReplExecutionResult(
    val stdout: String = "",
    val errors: List<String> = emptyList(),
    val durationMs: Long = 0L,
    val isRunning: Boolean = false,
)

/**
 * Dialog for whole-file Smart Variable / Identifier Rename.
 */
@Composable
fun SmartRenameDialog(
    oldSymbol: String,
    occurrenceCount: Int,
    onDismiss: () -> Unit,
    onConfirmRename: (String) -> Unit,
) {
    var newName by remember(oldSymbol) { mutableStateOf(oldSymbol) }
    val normalizedPreview = remember(oldSymbol, newName) {
        val trimmed = newName.trim()
        if (oldSymbol.startsWith("$") && trimmed.isNotEmpty() && !trimmed.startsWith("$")) "$$trimmed" else trimmed
    }
    val isValid = remember(oldSymbol, normalizedPreview) {
        val body = if (oldSymbol.startsWith("$")) normalizedPreview.drop(1) else normalizedPreview
        body.isNotEmpty() &&
            (body[0].isLetter() || body[0] == '_') &&
            body.all { it.isLetterOrDigit() || it == '_' } &&
            normalizedPreview != oldSymbol
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        icon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null, tint = ServerEmerald) },
        title = {
            Text(
                text = "إعادة تسمية المتغير في كامل الملف",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = IdeTextPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("الاسم الحالي:", style = MaterialTheme.typography.bodySmall, color = IdeTextSecondary)
                    Surface(
                        color = LiquidRimCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, LiquidRimCyan.copy(alpha = 0.45f)),
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = oldSymbol,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = LiquidRimCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text("($occurrenceCount موضع)", style = MaterialTheme.typography.labelSmall, color = ServerEmerald)
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LiquidGlassTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = "الاسم الجديد...",
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_rename_input"),
                    )
                }
            }
        },
        confirmButton = {
            LiquidGlassPrimaryButton(
                onClick = { if (isValid) onConfirmRename(normalizedPreview) },
                enabled = isValid,
                cornerRadius = 14.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.testTag("smart_rename_confirm_btn"),
            ) {
                Text("تغيير الكل ($occurrenceCount)", fontWeight = FontWeight.Bold, color = IdeTextPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = IdeTextSecondary)
            }
        },
    )
}

/**
 * ModalBottomSheet for Local File History snapshots with color-coded line diff preview and 1-tap restore.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalHistoryDiffSheet(
    filePath: String,
    currentContent: String,
    snapshots: List<FileHistorySnapshot>,
    onDismiss: () -> Unit,
    onRestoreSnapshot: (FileHistorySnapshot) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedSnap by remember(snapshots) { mutableStateOf(snapshots.firstOrNull()) }
    val fmt = remember { SimpleDateFormat("HH:mm:ss · dd/MM", Locale.getDefault()) }

    val diffLines = remember(selectedSnap, currentContent) {
        val snap = selectedSnap ?: return@remember emptyList()
        LocalHistoryAndBookmarksStore.computeLineDiff(snap.content, currentContent)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LiquidGlassFillHeavy,
        contentColor = IdeTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 24.dp)
                .testTag("local_history_sheet"),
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
                    Icon(Icons.Default.History, contentDescription = null, tint = LiquidRimViolet)
                    Column {
                        Text(
                            text = "سجل الإصدارات المحلي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IdeTextPrimary,
                        )
                        Text(
                            text = "$filePath • ${snapshots.size} لقطة محفوظة",
                            style = MaterialTheme.typography.labelSmall,
                            color = IdeTextSecondary,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = IdeTextSecondary)
                }
            }

            if (snapshots.isEmpty()) {
                Surface(
                    color = LiquidGlassFillDense,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "لم تُسجّل لقطات سابقة لهذا الملف بعد. يتم تسجيل النسخ تلقائياً أثناء التعديل والحفظ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IdeTextSecondary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                // Horizontal selectable snapshot pills
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(snapshots, key = { it.id }) { snap ->
                        val isSelected = snap.id == selectedSnap?.id
                        Surface(
                            color = if (isSelected) LiquidRimViolet.copy(alpha = 0.24f) else LiquidGlassFillDense,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) LiquidRimViolet else Color(0x339FB2D9),
                            ),
                            modifier = Modifier.clickable { selectedSnap = snap },
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    text = snap.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) LiquidRimCyan else IdeTextPrimary,
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = "${fmt.format(Date(snap.timestamp))} · ${snap.lineCount}L",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.5.sp,
                                        color = IdeTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Diff viewer comparing selected snapshot -> current version
                val snap = selectedSnap
                if (snap != null) {
                    DiffLinesPreviewBox(
                        diffLines = diffLines,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 260.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        LiquidGlassPrimaryButton(
                            onClick = { onRestoreSnapshot(snap) },
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("restore_history_snapshot_btn"),
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استعادة هذه النسخة", fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable color-coded line Diff preview box used by both Local History and AI Quick Fix.
 */
@Composable
fun DiffLinesPreviewBox(
    diffLines: List<DiffLine>,
    modifier: Modifier = Modifier,
) {
    val addedCount = remember(diffLines) { diffLines.count { it.kind == DiffLineKind.ADDED } }
    val removedCount = remember(diffLines) { diffLines.count { it.kind == DiffLineKind.REMOVED } }

    Surface(
        color = Color(0xFF070B16),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0x339FB2D9)),
        modifier = modifier,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LiquidGlassFillDense)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("معاينة الفروقات (Diff)", style = MaterialTheme.typography.labelSmall, color = IdeTextSecondary)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("+$addedCount", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ServerEmerald)
                        Text("-$removedCount", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LogError)
                    }
                }
            }
            HorizontalDivider(color = Color(0x229FB2D9))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    itemsIndexed(diffLines.take(250)) { _, line ->
                        val bg = when (line.kind) {
                            DiffLineKind.ADDED -> ServerEmerald.copy(alpha = 0.16f)
                            DiffLineKind.REMOVED -> LogError.copy(alpha = 0.16f)
                            DiffLineKind.UNCHANGED -> Color.Transparent
                        }
                        val prefix = when (line.kind) {
                            DiffLineKind.ADDED -> "+"
                            DiffLineKind.REMOVED -> "-"
                            DiffLineKind.UNCHANGED -> " "
                        }
                        val fg = when (line.kind) {
                            DiffLineKind.ADDED -> ServerEmerald
                            DiffLineKind.REMOVED -> LogError
                            DiffLineKind.UNCHANGED -> IdeTextSecondary
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bg)
                                .padding(horizontal = 8.dp, vertical = 1.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = prefix,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                            )
                            Text(
                                text = line.text,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = if (line.kind == DiffLineKind.UNCHANGED) IdeTextSecondary else IdeTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Quick PHP REPL Playground sheet backed by the real in-app PhpInterpreter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickPhpReplSheet(
    initialCode: String,
    result: QuickReplExecutionResult,
    onRunCode: (String) -> Unit,
    onInsertIntoEditor: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    var code by remember(initialCode) {
        mutableStateOf(
            initialCode.ifBlank {
                "<?php\n\$nums = [1, 2, 3, 4, 5];\necho 'المجموع: ' . array_sum(\$nums) . \"\\n\";\necho 'التاريخ: ' . date('Y-m-d H:i:s');\n"
            },
        )
    }

    val presets = remember {
        listOf(
            "مصفوفة" to "<?php\n\$arr = ['PHP', 'SQLite', 'HTML'];\nprint_r(array_map('strtoupper', \$arr));",
            "JSON" to "<?php\n\$data = ['user' => 'Ali', 'active' => true, 'score' => 98];\necho json_encode(\$data, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE);",
            "تاريخ" to "<?php\necho date('Y-m-d H:i:s');",
            "تشفير" to "<?php\necho hash('sha256', 'hello_php');",
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LiquidGlassFillHeavy,
        contentColor = IdeTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 24.dp)
                .testTag("quick_php_repl_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "مختبر PHP السريع (Quick REPL)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IdeTextPrimary,
                    )
                    Text(
                        text = "جرّب أي سطر أو دالة PHP فوراً دون تعديل ملفات مشروعك",
                        style = MaterialTheme.typography.labelSmall,
                        color = IdeTextSecondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = IdeTextSecondary)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(presets) { (title, snippet) ->
                    LiquidGlassChip(
                        label = title,
                        selected = false,
                        onClick = { code = snippet },
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LiquidGlassTextField(
                    value = code,
                    onValueChange = { code = it },
                    placeholder = "<?php echo 'Hello';",
                    singleLine = false,
                    maxLines = 8,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = IdeTextPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .testTag("quick_repl_input"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassPrimaryButton(
                    onClick = { onRunCode(code) },
                    enabled = !result.isRunning && code.isNotBlank(),
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                    modifier = Modifier.testTag("quick_repl_run_btn"),
                ) {
                    if (result.isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = IdeTextPrimary)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("تشغيل فوري", fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                }

                LiquidGlassSecondaryButton(
                    onClick = { onInsertIntoEditor(code) },
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text("إدراج بالمحرر", style = MaterialTheme.typography.labelMedium, color = LiquidRimCyan)
                }

                Spacer(Modifier.weight(1f))
                if (result.durationMs > 0L) {
                    Text(
                        text = "${result.durationMs}ms",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = ServerEmerald,
                    )
                }
            }

            // Output card
            Surface(
                color = Color(0xFF070B16),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (result.errors.isNotEmpty()) LogError.copy(alpha = 0.55f) else ServerEmerald.copy(alpha = 0.35f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("المخرجات", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = IdeTextSecondary)
                        if (result.stdout.isNotEmpty()) {
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(result.stdout)) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "نسخ الناتج", tint = LiquidRimCyan, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = when {
                                result.isRunning -> "جاري التنفيذ..."
                                result.errors.isNotEmpty() -> result.errors.joinToString("\n")
                                result.stdout.isNotEmpty() -> result.stdout
                                else -> "(اضغط تشغيل فوري لرؤية النتيجة هنا)"
                            },
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = if (result.errors.isNotEmpty()) LogError else ServerEmerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp, max = 180.dp)
                                .testTag("quick_repl_output"),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dialog displaying AI Quick Fix progress, real error state, or diff preview + 1-tap Apply.
 */
@Composable
fun AiQuickFixPreviewDialog(
    state: AiQuickFixUiState,
    onApplyFix: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (state is AiQuickFixUiState.Idle) return

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = LiquidRimCyan) },
        title = {
            Text(
                text = "إصلاح الكود بالذكاء الاصطناعي",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = IdeTextPrimary,
            )
        },
        text = {
            when (state) {
                is AiQuickFixUiState.Loading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                    ) {
                        CircularProgressIndicator(color = LiquidRimCyan, strokeWidth = 2.5.dp)
                        Text(
                            text = "جاري تحليل الخطأ وإعداد الإصلاح لملف ${state.filePath}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextPrimary,
                        )
                        if (state.diagnosticSummary.isNotBlank()) {
                            Text(
                                text = state.diagnosticSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = IdeTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                is AiQuickFixUiState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "تعذر الحصول على الإصلاح الذكي:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = LogError,
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = IdeTextPrimary,
                        )
                    }
                }

                is AiQuickFixUiState.Ready -> {
                    val diff = remember(state.originalCode, state.fixedCode) {
                        LocalHistoryAndBookmarksStore.computeLineDiff(state.originalCode, state.fixedCode)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = ServerEmerald.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ServerEmerald.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = state.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = IdeTextPrimary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                        DiffLinesPreviewBox(
                            diffLines = diff,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 100.dp, max = 230.dp),
                        )
                    }
                }

                AiQuickFixUiState.Idle -> Unit
            }
        },
        confirmButton = {
            when (state) {
                is AiQuickFixUiState.Ready -> {
                    LiquidGlassPrimaryButton(
                        onClick = { onApplyFix(state.fixedCode) },
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("ai_quick_fix_apply_btn"),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("تطبيق الإصلاح", fontWeight = FontWeight.Bold, color = IdeTextPrimary)
                    }
                }
                is AiQuickFixUiState.Error -> {
                    LiquidGlassSecondaryButton(
                        onClick = onRetry,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("إعادة المحاولة", color = LiquidRimCyan, fontWeight = FontWeight.Bold)
                    }
                }
                else -> Unit
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = IdeTextSecondary)
            }
        },
    )
}

/**
 * Dialog listing all Bookmarked lines in the active file for 1-tap navigation.
 */
@Composable
fun BookmarksListDialog(
    filePath: String,
    sourceText: String,
    bookmarkedLines: Set<Int>,
    onJumpToLine: (Int) -> Unit,
    onRemoveBookmark: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val lines = remember(sourceText) { sourceText.split('\n') }
    val sorted = remember(bookmarkedLines) { bookmarkedLines.sorted() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LiquidGlassFillHeavy,
        icon = { Icon(Icons.Default.Bookmark, contentDescription = null, tint = Color(0xFFFBBF24)) },
        title = {
            Text(
                text = "العلامات المرجعية ($filePath)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = IdeTextPrimary,
            )
        },
        text = {
            if (sorted.isEmpty()) {
                Text(
                    text = "لا توجد علامات مرجعية في هذا الملف. انقر على أي رقم سطر في الهامش لإضافة علامة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = IdeTextSecondary,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(sorted) { ln ->
                        val preview = lines.getOrNull(ln - 1)?.trim().orEmpty().ifBlank { "(سطر فارغ)" }
                        Surface(
                            color = LiquidGlassFillDense,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0x44FBBF24)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJumpToLine(ln)
                                    onDismiss()
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "★ $ln",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFBBF24),
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = preview,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        color = IdeTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveBookmark(ln) },
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "حذف العلامة", tint = IdeTextMuted, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = LiquidRimCyan)
            }
        },
    )
}
