package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.editor.DiagnosticSeverity
import com.example.ui.editor.EditorDiagnostic
import com.example.ui.editor.EditorThemePalette
import com.example.ui.editor.LinterQuickFix
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LogError
import com.example.ui.theme.LogWarning
import com.example.ui.theme.PhpIndigo

/**
 * Compact, real-time Live Linter alert strip pinned at the bottom of the code editor.
 * Displays syntax errors and warnings instantly while typing, supports jumping directly
 * to the offending line, cycling across multiple diagnostics, expanding the full bottom
 * list, and applying 1-tap quick-fixes (such as inserting a missing `;` or `<?php`).
 */
@Composable
fun LiveLinterBottomBar(
    diagnostics: List<EditorDiagnostic>,
    theme: EditorThemePalette,
    onJumpToLine: (Int) -> Unit,
    onApplyQuickFix: (LinterQuickFix) -> Unit,
    onDismiss: () -> Unit,
    onRequestAiFix: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (diagnostics.isEmpty()) return

    var activeIndex by remember(diagnostics) { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }

    val safeIndex = activeIndex.coerceIn(0, diagnostics.lastIndex)
    val current = diagnostics[safeIndex]
    val errCount = remember(diagnostics) { diagnostics.count { it.severity == DiagnosticSeverity.ERROR } }
    val warnCount = remember(diagnostics) { diagnostics.count { it.severity == DiagnosticSeverity.WARNING } }

    val accentColor = when (current.severity) {
        DiagnosticSeverity.ERROR -> LogError
        DiagnosticSeverity.WARNING -> LogWarning
        DiagnosticSeverity.INFO -> PhpIndigo
    }
    val severityIcon = when (current.severity) {
        DiagnosticSeverity.ERROR -> Icons.Default.ErrorOutline
        DiagnosticSeverity.WARNING -> Icons.Default.WarningAmber
        DiagnosticSeverity.INFO -> Icons.Default.Info
    }

    Surface(
        color = theme.sidebarBg,
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_linter_bottom_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top colored hairline matching highest/active severity
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(accentColor.copy(alpha = 0.85f)),
            )

            // Primary collapsed real-time alert row (ultra-compact height)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentColor.copy(alpha = 0.11f))
                    .clickable { onJumpToLine(current.line) }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = severityIcon,
                    contentDescription = if (current.severity == DiagnosticSeverity.ERROR) "خطأ نحوي" else "تحذير",
                    tint = accentColor,
                    modifier = Modifier.size(15.dp),
                )

                // Exact line pill
                Surface(
                    color = accentColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "سطر ${current.line}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }

                // Clear localized error message
                Text(
                    text = current.message,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = theme.textPrimary,
                    maxLines = if (expanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_linter_message"),
                )

                // Optional 1-tap rule Quick-Fix chip
                current.quickFix?.let { fix ->
                    Surface(
                        color = theme.accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clickable { onApplyQuickFix(fix) }
                            .testTag("live_linter_quick_fix_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = "إصلاح سريع",
                                tint = theme.accent,
                                modifier = Modifier.size(10.dp),
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = fix.label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = theme.accent,
                                )
                            }
                        }
                    }
                }

                // 1-tap AI Quick-Fix chip powered by Firebase AI Logic
                if (onRequestAiFix != null) {
                    Surface(
                        color = PhpIndigo.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, PhpIndigo.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .clickable { onRequestAiFix() }
                            .testTag("live_linter_ai_fix_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "إصلاح بالذكاء الاصطناعي",
                                tint = Color(0xFF7DD3FC),
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = "إصلاح AI",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF7DD3FC),
                            )
                        }
                    }
                }

                // Multi-diagnostic navigation controls
                if (diagnostics.size > 1) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${safeIndex + 1}/${diagnostics.size}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = theme.textSecondary,
                        )
                    }
                    IconButton(
                        onClick = {
                            val nextIdx = (safeIndex - 1 + diagnostics.size) % diagnostics.size
                            activeIndex = nextIdx
                            onJumpToLine(diagnostics[nextIdx].line)
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "الخطأ السابق",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            val nextIdx = (safeIndex + 1) % diagnostics.size
                            activeIndex = nextIdx
                            onJumpToLine(diagnostics[nextIdx].line)
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "الخطأ التالي",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Expand / collapse bottom list
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("live_linter_expand_btn"),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = if (expanded) "طي التنبيهات" else "عرض كل التنبيهات",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }

                // Dismiss current alert snapshot
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("live_linter_dismiss_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إخفاء التنبيه",
                        tint = theme.textMuted,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            // Expandable bottom diagnostics tray
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = theme.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(theme.editorBg.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "الفاحص اللحظي (Live Linter)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = theme.textSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (errCount > 0) {
                                Text(
                                    text = "أخطاء: $errCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LogError,
                                )
                            }
                            if (warnCount > 0) {
                                Text(
                                    text = "تحذيرات: $warnCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LogWarning,
                                )
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 152.dp)
                            .background(theme.editorBg),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        itemsIndexed(diagnostics) { index, diag ->
                            val rowColor = when (diag.severity) {
                                DiagnosticSeverity.ERROR -> LogError
                                DiagnosticSeverity.WARNING -> LogWarning
                                DiagnosticSeverity.INFO -> PhpIndigo
                            }
                            val isSelected = index == safeIndex
                            Surface(
                                color = if (isSelected) rowColor.copy(alpha = 0.14f) else theme.sidebarBg,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) rowColor.copy(alpha = 0.6f) else theme.border,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        activeIndex = index
                                        onJumpToLine(diag.line)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${diag.source}:${diag.line}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = rowColor,
                                    )
                                    Text(
                                        text = diag.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = theme.textPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    diag.quickFix?.let { fix ->
                                        Text(
                                            text = fix.label,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = theme.accent,
                                            modifier = Modifier
                                                .background(theme.accent.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                                .clickable { onApplyQuickFix(fix) }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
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
