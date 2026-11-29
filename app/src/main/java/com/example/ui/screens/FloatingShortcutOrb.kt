package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.editor.CompletionItem
import com.example.ui.editor.CompletionKind
import com.example.ui.editor.EditorThemePalette
import com.example.ui.theme.IdeTextPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidGlassFillHeavy
import com.example.ui.theme.LiquidRimBlue
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LiquidRimViolet
import com.example.ui.theme.LogError
import com.example.ui.theme.ServerEmerald

private enum class ShortcutTrayTab { SYMBOLS, TOOLS }

internal enum class SymbolCategory(val label: String) {
    ALL("الكل"),
    BRACKETS("الأقواس"),
    OPERATORS("العمليات"),
    PHP_TAGS("PHP/وسوم"),
    PUNCTUATION("الترقيم"),
}

internal data class OrbSymbolEntry(
    val label: String,
    val category: SymbolCategory,
    val pairOpen: String? = null,
    val pairClose: String? = null,
    val insertText: String = label,
)

internal val ALL_PROGRAMMING_ORB_SYMBOLS: List<OrbSymbolEntry> = listOf(
    // Core Tab & Brackets / Quotes (Pairs + Single Characters)
    OrbSymbolEntry("Tab", SymbolCategory.BRACKETS),
    OrbSymbolEntry("()", SymbolCategory.BRACKETS, pairOpen = "(", pairClose = ")"),
    OrbSymbolEntry("{}", SymbolCategory.BRACKETS, pairOpen = "{", pairClose = "}"),
    OrbSymbolEntry("[]", SymbolCategory.BRACKETS, pairOpen = "[", pairClose = "]"),
    OrbSymbolEntry("<>", SymbolCategory.BRACKETS, pairOpen = "<", pairClose = ">"),
    OrbSymbolEntry("\"\"", SymbolCategory.BRACKETS, pairOpen = "\"", pairClose = "\""),
    OrbSymbolEntry("''", SymbolCategory.BRACKETS, pairOpen = "'", pairClose = "'"),
    OrbSymbolEntry("``", SymbolCategory.BRACKETS, pairOpen = "`", pairClose = "`"),
    OrbSymbolEntry("(", SymbolCategory.BRACKETS),
    OrbSymbolEntry(")", SymbolCategory.BRACKETS),
    OrbSymbolEntry("{", SymbolCategory.BRACKETS),
    OrbSymbolEntry("}", SymbolCategory.BRACKETS),
    OrbSymbolEntry("[", SymbolCategory.BRACKETS),
    OrbSymbolEntry("]", SymbolCategory.BRACKETS),
    OrbSymbolEntry("<", SymbolCategory.BRACKETS),
    OrbSymbolEntry(">", SymbolCategory.BRACKETS),
    OrbSymbolEntry("\"", SymbolCategory.BRACKETS),
    OrbSymbolEntry("'", SymbolCategory.BRACKETS),
    OrbSymbolEntry("`", SymbolCategory.BRACKETS),

    // PHP, HTML Tags, Comments & Superglobals
    OrbSymbolEntry("$", SymbolCategory.PHP_TAGS),
    OrbSymbolEntry("->", SymbolCategory.PHP_TAGS),
    OrbSymbolEntry("=>", SymbolCategory.PHP_TAGS, insertText = " => "),
    OrbSymbolEntry("::", SymbolCategory.PHP_TAGS),
    OrbSymbolEntry("<?php", SymbolCategory.PHP_TAGS, insertText = "<?php\n"),
    OrbSymbolEntry("<?=", SymbolCategory.PHP_TAGS, insertText = "<?= "),
    OrbSymbolEntry("?>", SymbolCategory.PHP_TAGS),
    OrbSymbolEntry("</>", SymbolCategory.PHP_TAGS, pairOpen = "<", pairClose = "></>"),
    OrbSymbolEntry("//", SymbolCategory.PHP_TAGS, insertText = "// "),
    OrbSymbolEntry("/* */", SymbolCategory.PHP_TAGS, pairOpen = "/* ", pairClose = " */"),
    OrbSymbolEntry("<!-- -->", SymbolCategory.PHP_TAGS, pairOpen = "<!-- ", pairClose = " -->"),
    OrbSymbolEntry("\$this->", SymbolCategory.PHP_TAGS),
    OrbSymbolEntry("\$_GET", SymbolCategory.PHP_TAGS, insertText = "\$_GET['']"),
    OrbSymbolEntry("\$_POST", SymbolCategory.PHP_TAGS, insertText = "\$_POST['']"),
    OrbSymbolEntry("\$_SESSION", SymbolCategory.PHP_TAGS, insertText = "\$_SESSION['']"),
    OrbSymbolEntry("\$_SERVER", SymbolCategory.PHP_TAGS, insertText = "\$_SERVER['']"),
    OrbSymbolEntry("\$_FILES", SymbolCategory.PHP_TAGS, insertText = "\$_FILES['']"),
    OrbSymbolEntry("\$_COOKIE", SymbolCategory.PHP_TAGS, insertText = "\$_COOKIE['']"),

    // All Arithmetic, Comparison, Logical, Nullish, Bitwise & Assignment Operators
    OrbSymbolEntry("=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("==", SymbolCategory.OPERATORS),
    OrbSymbolEntry("===", SymbolCategory.OPERATORS),
    OrbSymbolEntry("!", SymbolCategory.OPERATORS),
    OrbSymbolEntry("!=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("!==", SymbolCategory.OPERATORS),
    OrbSymbolEntry("<=", SymbolCategory.OPERATORS),
    OrbSymbolEntry(">=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("<=>", SymbolCategory.OPERATORS),
    OrbSymbolEntry("+", SymbolCategory.OPERATORS),
    OrbSymbolEntry("-", SymbolCategory.OPERATORS),
    OrbSymbolEntry("*", SymbolCategory.OPERATORS),
    OrbSymbolEntry("/", SymbolCategory.OPERATORS),
    OrbSymbolEntry("%", SymbolCategory.OPERATORS),
    OrbSymbolEntry("**", SymbolCategory.OPERATORS),
    OrbSymbolEntry("++", SymbolCategory.OPERATORS),
    OrbSymbolEntry("--", SymbolCategory.OPERATORS),
    OrbSymbolEntry("+=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("-=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("*=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("/=", SymbolCategory.OPERATORS),
    OrbSymbolEntry(".=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("&&", SymbolCategory.OPERATORS),
    OrbSymbolEntry("||", SymbolCategory.OPERATORS),
    OrbSymbolEntry("??", SymbolCategory.OPERATORS),
    OrbSymbolEntry("??=", SymbolCategory.OPERATORS),
    OrbSymbolEntry("?:", SymbolCategory.OPERATORS),
    OrbSymbolEntry("?->", SymbolCategory.OPERATORS),
    OrbSymbolEntry("&", SymbolCategory.OPERATORS),
    OrbSymbolEntry("|", SymbolCategory.OPERATORS),
    OrbSymbolEntry("^", SymbolCategory.OPERATORS),
    OrbSymbolEntry("~", SymbolCategory.OPERATORS),
    OrbSymbolEntry("<<", SymbolCategory.OPERATORS),
    OrbSymbolEntry(">>", SymbolCategory.OPERATORS),
    OrbSymbolEntry("...", SymbolCategory.OPERATORS),

    // All Punctuation, Separators, Escapes & Special Programming Characters
    OrbSymbolEntry(";", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry(":", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry(",", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry(".", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("_", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("?", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("@", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("#", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("\\", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("\\n", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("\\t", SymbolCategory.PUNCTUATION),
    OrbSymbolEntry("\${}", SymbolCategory.PUNCTUATION, pairOpen = "\${", pairClose = "}"),
)

/**
 * Ultra-slim single-row IntelliSense completion pills (~30dp height) so autocomplete
 * never crowds out the code canvas while the software keyboard is open.
 */
@Composable
fun SlimIntelliSenseStrip(
    items: List<CompletionItem>,
    theme: EditorThemePalette,
    onPick: (CompletionItem) -> Unit,
) {
    if (items.isEmpty()) return

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            color = theme.sidebarBg.copy(alpha = 0.96f),
            border = BorderStroke(0.5.dp, theme.border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("intellisense_strip"),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(items, key = { index, it -> "${index}_${it.kind}_${it.label}" }) { _, item ->
                    val badgeColor = when (item.kind) {
                        CompletionKind.EMMET -> LiquidRimViolet
                        CompletionKind.SNIPPET -> LiquidRimBlue
                        CompletionKind.VARIABLE -> LiquidRimCyan
                        CompletionKind.FUNCTION -> Color(0xFFF59E0B)
                        CompletionKind.KEYWORD -> Color(0xFFEC4899)
                        CompletionKind.TAG -> ServerEmerald
                        else -> theme.accent
                    }
                    Surface(
                        color = theme.editorBg,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(0.8.dp, badgeColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .height(26.dp)
                            .clickable { onPick(item) }
                            .testTag("completion_item_${item.label}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = item.kind.badge.take(2),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeColor,
                            )
                            Text(
                                text = item.label,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.textPrimary,
                                maxLines = 1,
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
 * Floating Assistant Orb (`الكرة العائمة المساعدة`) positioned cleanly right above the keyboard
 * on the left or right edge.
 *
 * - Collapsed by default while coding so 70%+ of the viewport stays unobstructed for code.
 * - Tapping the orb smoothly expands a compact floating shortcut tray (All Symbols + Tools).
 * - Tapping the orb again collapses the tray immediately without dismissing the keyboard.
 */
@Composable
fun FloatingShortcutOrbOverlay(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    orbOnLeft: Boolean,
    onToggleOrbSide: () -> Unit,
    theme: EditorThemePalette,
    isZenMode: Boolean,
    onToggleZenMode: () -> Unit,
    activeSymbol: String?,
    occurrenceCount: Int,
    isCurrentLineBookmarked: Boolean,
    bookmarkCount: Int,
    onMoveCursorLeft: () -> Unit,
    onMoveCursorRight: () -> Unit,
    onExpandEmmetOrTab: () -> Unit,
    onInsertSymbol: (String) -> Unit,
    onWrapOrInsertPair: (String, String) -> Unit,
    onToggleComment: () -> Unit,
    onDuplicateLine: () -> Unit,
    onMoveLineUp: () -> Unit,
    onMoveLineDown: () -> Unit,
    onDeleteLine: () -> Unit,
    onOpenSmartRename: () -> Unit,
    onToggleBookmarkCurrentLine: () -> Unit,
    onJumpNextBookmark: () -> Unit,
    onOpenBookmarksList: () -> Unit,
    onOpenLocalHistory: () -> Unit,
    onOpenQuickRepl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(ShortcutTrayTab.SYMBOLS) }
    var activeSymbolCategory by remember { mutableStateOf(SymbolCategory.ALL) }

    val visibleSymbols = remember(activeSymbolCategory) {
        if (activeSymbolCategory == SymbolCategory.ALL) {
            ALL_PROGRAMMING_ORB_SYMBOLS
        } else {
            ALL_PROGRAMMING_ORB_SYMBOLS.filter { it.category == activeSymbolCategory }
        }
    }

    // Use LTR layout inside the overlay container so orbOnLeft truly means physical Left
    // and !orbOnLeft means physical Right regardless of Arabic RTL direction.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = if (orbOnLeft) Alignment.BottomStart else Alignment.BottomEnd,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (orbOnLeft) {
                    FloatingOrbButton(
                        expanded = expanded,
                        hasBadge = (occurrenceCount >= 2) || bookmarkCount > 0,
                        onClick = onToggleExpanded,
                    )
                } else if (!expanded) {
                    Box(modifier = Modifier.weight(1f))
                }

                // Expandable floating shortcut tray right beside the orb
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandHorizontally(
                        expandFrom = if (orbOnLeft) Alignment.Start else Alignment.End,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    ) + fadeIn(),
                    exit = shrinkHorizontally(
                        shrinkTowards = if (orbOnLeft) Alignment.Start else Alignment.End,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    ) + fadeOut(),
                    modifier = Modifier.weight(1f, fill = true),
                ) {
                    Surface(
                        color = LiquidGlassFillHeavy.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(
                                    LiquidRimCyan.copy(alpha = 0.55f),
                                    LiquidRimViolet.copy(alpha = 0.55f),
                                ),
                            ),
                        ),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("floating_shortcut_tray"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            // Mini mode switch header inside tray (Symbols | Tools | Move Side)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OrbTabPill(
                                        label = "الرموز (${ALL_PROGRAMMING_ORB_SYMBOLS.size})",
                                        selected = activeTab == ShortcutTrayTab.SYMBOLS,
                                        onClick = { activeTab = ShortcutTrayTab.SYMBOLS },
                                        tag = "orb_tab_symbols",
                                    )
                                    OrbTabPill(
                                        label = "الأدوات",
                                        selected = activeTab == ShortcutTrayTab.TOOLS,
                                        onClick = { activeTab = ShortcutTrayTab.TOOLS },
                                        tag = "orb_tab_tools",
                                    )
                                    if (activeSymbol != null && occurrenceCount >= 2) {
                                        OrbTabPill(
                                            label = "تسمية ($occurrenceCount)",
                                            selected = false,
                                            accent = ServerEmerald,
                                            onClick = onOpenSmartRename,
                                            tag = "orb_quick_rename_pill",
                                        )
                                    }
                                }

                                // Swap orb side (Left <-> Right)
                                Surface(
                                    color = LiquidGlassFillDense,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.8.dp, LiquidRimCyan.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .clickable { onToggleOrbSide() }
                                        .testTag("floating_orb_swap_side_btn"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                            contentDescription = "نقل الكرة لليمين أو اليسار",
                                            tint = LiquidRimCyan,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = if (orbOnLeft) "يمين" else "يسار",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = IdeTextPrimary,
                                        )
                                    }
                                }
                            }

                            // Active row: Categorized Complete Symbols OR Pro Editor Tools
                            if (activeTab == ShortcutTrayTab.SYMBOLS) {
                                // Ultra-slim symbol category filter strip
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    items(SymbolCategory.entries, key = { it.name }) { cat ->
                                        val selected = activeSymbolCategory == cat
                                        Surface(
                                            color = if (selected) LiquidRimViolet.copy(alpha = 0.24f) else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(
                                                0.7.dp,
                                                if (selected) LiquidRimViolet.copy(alpha = 0.72f) else theme.border,
                                            ),
                                            modifier = Modifier
                                                .clickable { activeSymbolCategory = cat }
                                                .testTag("orb_sym_cat_${cat.name.lowercase()}"),
                                        ) {
                                            Text(
                                                text = cat.label,
                                                fontSize = 9.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) IdeTextPrimary else theme.textSecondary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    item {
                                        OrbIconChip(
                                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            desc = "تحريك المؤشر يساراً",
                                            onClick = onMoveCursorLeft,
                                            tint = theme.textPrimary,
                                            tag = "cursor_left_btn",
                                        )
                                    }
                                    item {
                                        OrbIconChip(
                                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            desc = "تحريك المؤشر يميناً",
                                            onClick = onMoveCursorRight,
                                            tint = theme.textPrimary,
                                            tag = "cursor_right_btn",
                                        )
                                    }
                                    items(visibleSymbols, key = { "${it.category.name}_${it.label}" }) { entry ->
                                        val isTab = entry.label == "Tab"
                                        Surface(
                                            color = if (isTab) theme.accent.copy(alpha = 0.22f) else theme.editorBg,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (isTab) theme.accent.copy(alpha = 0.65f) else theme.border,
                                            ),
                                            modifier = Modifier
                                                .height(30.dp)
                                                .clickable {
                                                    when {
                                                        isTab -> onExpandEmmetOrTab()
                                                        entry.pairOpen != null && entry.pairClose != null -> {
                                                            onWrapOrInsertPair(entry.pairOpen, entry.pairClose)
                                                        }
                                                        else -> onInsertSymbol(entry.insertText)
                                                    }
                                                }
                                                .testTag("shortcut_key_${entry.label}"),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 9.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = entry.label,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isTab) theme.accent else theme.textPrimary,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.Code,
                                            label = "//",
                                            tint = theme.accent,
                                            onClick = onToggleComment,
                                            tag = "line_comment_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.ContentCopy,
                                            label = "Dup",
                                            tint = LiquidRimCyan,
                                            onClick = onDuplicateLine,
                                            tag = "line_duplicate_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.ArrowUpward,
                                            label = "أعلى",
                                            tint = theme.textPrimary,
                                            onClick = onMoveLineUp,
                                            tag = "line_move_up_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.ArrowDownward,
                                            label = "أسفل",
                                            tint = theme.textPrimary,
                                            onClick = onMoveLineDown,
                                            tag = "line_move_down_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.DeleteOutline,
                                            label = "حذف",
                                            tint = LogError,
                                            onClick = onDeleteLine,
                                            tag = "line_delete_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.DriveFileRenameOutline,
                                            label = "إعادة تسمية",
                                            tint = ServerEmerald,
                                            onClick = onOpenSmartRename,
                                            tag = "smart_rename_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = if (isCurrentLineBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                            label = if (bookmarkCount > 0) "علامة ($bookmarkCount)" else "علامة",
                                            tint = Color(0xFFFBBF24),
                                            onClick = onToggleBookmarkCurrentLine,
                                            tag = "toggle_bookmark_btn",
                                        )
                                    }
                                    if (bookmarkCount > 0) {
                                        item {
                                            OrbToolActionChip(
                                                icon = Icons.Default.Bookmark,
                                                label = "التالي",
                                                tint = Color(0xFFFBBF24),
                                                onClick = onJumpNextBookmark,
                                                tag = "next_bookmark_btn",
                                            )
                                        }
                                        item {
                                            OrbToolActionChip(
                                                icon = Icons.Default.Bookmark,
                                                label = "القائمة",
                                                tint = LiquidRimCyan,
                                                onClick = onOpenBookmarksList,
                                                tag = "bookmarks_list_btn",
                                            )
                                        }
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.History,
                                            label = "السجل",
                                            tint = LiquidRimViolet,
                                            onClick = onOpenLocalHistory,
                                            tag = "local_history_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = Icons.Default.PlayCircleOutline,
                                            label = "REPL",
                                            tint = ServerEmerald,
                                            onClick = onOpenQuickRepl,
                                            tag = "quick_repl_btn",
                                        )
                                    }
                                    item {
                                        OrbToolActionChip(
                                            icon = if (isZenMode) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                            label = if (isZenMode) "خروج Zen" else "تركيز Zen",
                                            tint = LiquidRimCyan,
                                            onClick = onToggleZenMode,
                                            tag = "orb_zen_toggle_btn",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!orbOnLeft) {
                    FloatingOrbButton(
                        expanded = expanded,
                        hasBadge = (occurrenceCount >= 2) || bookmarkCount > 0,
                        onClick = onToggleExpanded,
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingOrbButton(
    expanded: Boolean,
    hasBadge: Boolean,
    onClick: () -> Unit,
) {
    Box(contentAlignment = Alignment.TopEnd) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (expanded) LiquidRimViolet.copy(alpha = 0.28f) else LiquidGlassFillHeavy.copy(alpha = 0.92f),
            border = BorderStroke(
                1.4.dp,
                Brush.linearGradient(
                    listOf(
                        LiquidRimCyan.copy(alpha = 0.9f),
                        LiquidRimViolet.copy(alpha = 0.85f),
                    ),
                ),
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(44.dp)
                .testTag("floating_shortcut_orb"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (expanded) Icons.Default.Close else Icons.Default.AutoAwesome,
                    contentDescription = if (expanded) "إخفاء شريط الاختصارات" else "إظهار الكرة المساعدة للاختصارات",
                    tint = if (expanded) IdeTextPrimary else LiquidRimCyan,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (!expanded && hasBadge) {
            Box(
                modifier = Modifier
                    .padding(2.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(ServerEmerald),
            )
        }
    }
}

@Composable
private fun OrbTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = LiquidRimCyan,
    tag: String,
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            0.8.dp,
            if (selected) accent.copy(alpha = 0.65f) else accent.copy(alpha = 0.28f),
        ),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) accent else IdeTextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun OrbIconChip(
    icon: ImageVector,
    desc: String,
    onClick: () -> Unit,
    tint: Color,
    tag: String,
) {
    Surface(
        color = LiquidGlassFillDense,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.8.dp, LiquidRimCyan.copy(alpha = 0.35f)),
        modifier = Modifier
            .size(30.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun OrbToolActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        color = LiquidGlassFillDense,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.8.dp, tint.copy(alpha = 0.4f)),
        modifier = Modifier
            .height(30.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = IdeTextPrimary,
            )
        }
    }
}
