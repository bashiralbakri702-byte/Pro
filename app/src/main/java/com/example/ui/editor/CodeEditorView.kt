package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EditorWarningLine
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidGlassFillDense
import com.example.ui.theme.LiquidRimCyan
import com.example.ui.theme.LogError
import com.example.ui.theme.LogWarning
import com.example.ui.theme.AppUiThemeMode
import com.example.ui.theme.liquidGlassSlab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class CodeEditorConfig(
    val fontSizeSp: Float = 13.5f,
    val showLineNumbers: Boolean = true,
    val wordWrap: Boolean = false,
    val autoIndent: Boolean = true,
    val tabSize: Int = 4,
    val highlightActiveLine: Boolean = true,
    val showStatusBar: Boolean = true,
    val themeId: EditorThemeId = EditorThemeId.LIQUID_GLASS,
    val showMinimap: Boolean = true,
    val autoClosePairs: Boolean = true,
    val enableIntelliSense: Boolean = true,
    val syntaxHighlighting: Boolean = true,
    val showLiveLinterBar: Boolean = true,
    val enabledExtensions: Set<EditorExtensionId> = EditorExtensionId.entries.toSet(),
    val shortcutOrbOnLeft: Boolean = false,
    val allowLanServer: Boolean = false,
    val appUiThemeMode: AppUiThemeMode = AppUiThemeMode.DARK_LIQUID_GLASS,
)

data class CursorPosition(
    val line: Int,
    val column: Int,
)

object CodeEditorUtils {

    fun calculateCursorPosition(text: String, offset: Int): CursorPosition {
        val safeOffset = offset.coerceIn(0, text.length)
        var line = 1
        var lastNewline = -1
        for (i in 0 until safeOffset) {
            if (text[i] == '\n') {
                line++
                lastNewline = i
            }
        }
        val column = safeOffset - lastNewline
        return CursorPosition(line = line, column = column)
    }

    fun lineStartOffset(text: String, oneBasedLine: Int): Int {
        if (oneBasedLine <= 1) return 0
        var currentLine = 1
        for (i in text.indices) {
            if (text[i] == '\n') {
                currentLine++
                if (currentLine == oneBasedLine) return (i + 1).coerceAtMost(text.length)
            }
        }
        return text.length
    }

    fun findAllMatches(text: String, query: String): List<IntRange> {
        if (query.isEmpty()) return emptyList()
        val matches = mutableListOf<IntRange>()
        var idx = 0
        while (idx < text.length) {
            val found = text.indexOf(query, idx, ignoreCase = true)
            if (found < 0) break
            val endExclusive = found + query.length
            matches += found until endExclusive
            idx = endExclusive
        }
        return matches
    }

    fun applySmartAutoIndent(
        previous: TextFieldValue,
        next: TextFieldValue,
        tabSize: Int,
    ): TextFieldValue {
        if (next.text.length != previous.text.length + 1) return next
        val cursor = next.selection.start
        if (!next.selection.collapsed || cursor <= 0 || cursor > next.text.length || next.text[cursor - 1] != '\n') return next

        val prevLineStart = if (cursor < 2) {
            0
        } else {
            next.text.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
        }
        val prevLine = next.text.substring(prevLineStart, (cursor - 1).coerceAtLeast(prevLineStart))
        val leadingSpaces = prevLine.takeWhile { it == ' ' || it == '\t' }
        val trimmedPrev = prevLine.trimEnd()
        val extraIndent = if (trimmedPrev.endsWith("{") || trimmedPrev.endsWith(":")) {
            " ".repeat(tabSize)
        } else {
            ""
        }
        val indent = leadingSpaces + extraIndent
        if (indent.isEmpty()) return next

        val charAfter = next.text.getOrNull(cursor)
        if (trimmedPrev.endsWith("{") && charAfter == '}') {
            val updatedText = next.text.substring(0, cursor) + indent + "\n" + leadingSpaces + next.text.substring(cursor)
            return TextFieldValue(
                text = updatedText,
                selection = TextRange(cursor + indent.length),
            )
        }

        val updatedText = next.text.substring(0, cursor) + indent + next.text.substring(cursor)
        return TextFieldValue(
            text = updatedText,
            selection = TextRange(cursor + indent.length),
        )
    }
}

/**
 * Professional Jetpack Compose CodeEditorView featuring:
 * - Dark Liquid Glass & multi-theme syntax highlighting
 * - Interactive Code Folding in the gutter (lossless merge on edit/save)
 * - 2-Finger Pinch-to-Zoom font scaling (10sp..24sp) with live glass badge
 * - Dynamic horizontal line width calculation when word wrap is off (no clipping)
 * - Interactive Canvas Minimap + clickable Status Bar
 */
@Composable
fun CodeEditorView(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    language: CodeLanguage,
    modifier: Modifier = Modifier,
    config: CodeEditorConfig = CodeEditorConfig(),
    errorLines: Set<Int> = emptySet(),
    warningLines: Set<Int> = emptySet(),
    diagnosticsCount: Pair<Int, Int> = 0 to 0,
    targetScrollLine: Int? = null,
    onScrolledToLine: () -> Unit = {},
    searchQuery: String = "",
    activeMatchRange: IntRange? = null,
    foldedStartLines: Set<Int> = emptySet(),
    onToggleFoldLine: ((Int) -> Unit)? = null,
    bookmarkedLines: Set<Int> = emptySet(),
    onToggleBookmark: ((Int) -> Unit)? = null,
    occurrenceRanges: List<IntRange> = emptyList(),
    compactStatusBarHidden: Boolean = false,
    onFontSizeChange: ((Float) -> Unit)? = null,
    onStatusBarGoToLineClick: (() -> Unit)? = null,
    onStatusBarToggleWrap: (() -> Unit)? = null,
    onStatusBarThemeClick: (() -> Unit)? = null,
    onStatusBarProblemsClick: (() -> Unit)? = null,
) {
    val theme = remember(config.themeId) { EditorThemeRegistry.paletteFor(config.themeId) }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    // Pinch-to-zoom transient badge state
    val latestFontSize by rememberUpdatedState(config.fontSizeSp)
    val latestOnFontSizeChange by rememberUpdatedState(onFontSizeChange)
    var showZoomBadge by remember { mutableStateOf(false) }
    var lastZoomFontSize by remember { mutableFloatStateOf(config.fontSizeSp) }

    LaunchedEffect(showZoomBadge, lastZoomFontSize) {
        if (showZoomBadge) {
            delay(1100)
            showZoomBadge = false
        }
    }

    // Safe Code Folding projection
    val foldableRegions = remember(value.text, language) {
        CodeFoldingEngine.detectFoldableRegions(value.text, language)
    }
    val foldableStartSet = remember(foldableRegions) {
        foldableRegions.map { it.startLine }.toSet()
    }
    val foldProjection = remember(value.text, foldedStartLines, language) {
        CodeFoldingEngine.project(value.text, foldedStartLines, language)
    }
    val isFoldedView = foldProjection.activeFoldRegions.isNotEmpty()

    // Display TextFieldValue (identical to `value` when nothing is folded)
    var foldedSelection by remember { mutableStateOf(value.selection) }
    val displayTfv = remember(value, foldProjection, foldedSelection, isFoldedView) {
        if (!isFoldedView) {
            value
        } else {
            val safeStart = foldedSelection.start.coerceIn(0, foldProjection.visibleText.length)
            val safeEnd = foldedSelection.end.coerceIn(0, foldProjection.visibleText.length)
            TextFieldValue(
                text = foldProjection.visibleText,
                selection = TextRange(safeStart, safeEnd),
            )
        }
    }

    val lineHeightSp = remember(config.fontSizeSp) { config.fontSizeSp * 1.48f }
    val density = LocalDensity.current
    val bracketColorizerEnabled = EditorExtensionId.BRACKET_COLORIZER in config.enabledExtensions

    val activeBracketPair = remember(displayTfv.text, displayTfv.selection.start, bracketColorizerEnabled) {
        if (bracketColorizerEnabled) {
            BracketPairAnalyzer.findMatchingBracket(displayTfv.text, displayTfv.selection.start)
        } else {
            null
        }
    }

    val visualTransformation = remember(
        language,
        searchQuery,
        activeMatchRange,
        theme,
        bracketColorizerEnabled,
        activeBracketPair,
        config.syntaxHighlighting,
        isFoldedView,
    ) {
        PhpSyntaxHighlighter.visualTransformation(
            language = language,
            searchQuery = if (isFoldedView) "" else searchQuery,
            activeMatchRange = if (isFoldedView) null else activeMatchRange,
            theme = theme,
            bracketColorizerEnabled = bracketColorizerEnabled,
            activeBracketPair = activeBracketPair,
            syntaxHighlightingEnabled = config.syntaxHighlighting,
        )
    }

    val visibleCursorPos by remember(displayTfv.text, displayTfv.selection) {
        derivedStateOf { CodeEditorUtils.calculateCursorPosition(displayTfv.text, displayTfv.selection.start) }
    }
    val realCursorLine = remember(visibleCursorPos, foldProjection) {
        foldProjection.visibleLineToRealLine
            .getOrElse(visibleCursorPos.line - 1) { visibleCursorPos.line }
    }

    val visibleLineCount by remember(displayTfv.text) {
        derivedStateOf { displayTfv.text.count { it == '\n' } + 1 }
    }
    val realTotalLineCount by remember(value.text) {
        derivedStateOf { value.text.count { it == '\n' } + 1 }
    }

    // Dynamic horizontal width when wordWrap == false (fixes fixed 1200.dp clipping on long lines)
    val dynamicUnwrappedWidthDp = remember(displayTfv.text, config.fontSizeSp, config.wordWrap) {
        if (config.wordWrap) {
            0.dp
        } else {
            var maxChars = 48
            var currentLen = 0
            for (ch in displayTfv.text) {
                if (ch == '\n') {
                    if (currentLen > maxChars) maxChars = currentLen
                    currentLen = 0
                } else {
                    currentLen++
                }
            }
            if (currentLen > maxChars) maxChars = currentLen
            ((maxChars * config.fontSizeSp * 0.68f) + 140f).coerceAtLeast(380f).dp
        }
    }

    LaunchedEffect(targetScrollLine, value.text.length, foldProjection) {
        val target = targetScrollLine ?: return@LaunchedEffect
        val targetVisibleLine = foldProjection.realLineToVisibleIndex(target) + 1
        val visibleOffset = CodeEditorUtils.lineStartOffset(displayTfv.text, targetVisibleLine)
        if (isFoldedView) {
            foldedSelection = TextRange(visibleOffset)
        } else {
            val offset = CodeEditorUtils.lineStartOffset(value.text, target)
            onValueChange(value.copy(selection = TextRange(offset)))
        }
        val layout = textLayoutResult
        val layoutTextLen = layout?.layoutInput?.text?.length ?: 0
        val scrollTargetPx = if (layout != null && layout.lineCount > 0 && visibleOffset <= layoutTextLen) {
            val safeOffset = visibleOffset.coerceIn(0, layoutTextLen)
            val visualLine = layout.getLineForOffset(safeOffset).coerceIn(0, layout.lineCount - 1)
            (layout.getLineTop(visualLine).toInt() - 80).coerceAtLeast(0)
        } else {
            val linePx = with(density) { lineHeightSp.sp.toPx() }
            (((targetVisibleLine - 1).coerceAtLeast(0) * linePx).toInt() - 80).coerceAtLeast(0)
        }
        verticalScroll.animateScrollTo(scrollTargetPx)
        onScrolledToLine()
    }

    LaunchedEffect(activeMatchRange) {
        val range = activeMatchRange ?: return@LaunchedEffect
        if (isFoldedView) return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect
        if (layout.lineCount <= 0) return@LaunchedEffect
        val layoutTextLen = layout.layoutInput.text.length
        val safeOffset = range.first.coerceIn(0, layoutTextLen)
        val visualLine = layout.getLineForOffset(safeOffset).coerceIn(0, layout.lineCount - 1)
        val y = (layout.getLineTop(visualLine).toInt() - 120).coerceAtLeast(0)
        verticalScroll.animateScrollTo(y)
    }

    val visibleLineOffsets by remember(displayTfv.text) {
        derivedStateOf {
            val offsets = ArrayList<Int>(visibleLineCount)
            offsets.add(0)
            for (i in displayTfv.text.indices) {
                if (displayTfv.text[i] == '\n') offsets.add(i + 1)
            }
            offsets
        }
    }

    // 2-Finger Pinch-to-Zoom Modifier (only activates when >= 2 fingers touch, never blocks single-finger scroll/tap)
    val pinchZoomModifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var pinchActive = false
            do {
                val event = awaitPointerEvent()
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount >= 2) {
                    val zoom = event.calculateZoom()
                    if (abs(zoom - 1f) > 0.015f) {
                        pinchActive = true
                        val nextSize = (latestFontSize * zoom).coerceIn(10f, 24f)
                        val rounded = (nextSize * 2f).roundToInt() / 2f
                        if (abs(rounded - latestFontSize) >= 0.5f) {
                            lastZoomFontSize = rounded
                            showZoomBadge = true
                            latestOnFontSizeChange?.invoke(rounded)
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
            if (pinchActive) {
                showZoomBadge = true
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.editorBg)
            .testTag("code_editor_view"),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (onFontSizeChange != null) pinchZoomModifier else Modifier),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Scrollable Gutter + Code Surface
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(verticalScroll),
                    ) {
                        if (config.showLineNumbers) {
                            val showFoldControls = onToggleFoldLine != null && foldableStartSet.isNotEmpty()
                            val gutterWidth = remember(realTotalLineCount, showFoldControls) {
                                val digits = realTotalLineCount.toString().length.coerceAtLeast(2)
                                val foldExtra = if (showFoldControls) 16 else 0
                                (24 + digits * 9 + foldExtra).dp
                            }

                            Box(
                                modifier = Modifier
                                    .width(gutterWidth)
                                    .background(theme.gutterBg)
                                    .padding(vertical = 12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End,
                                ) {
                                    val layout = textLayoutResult
                                    for (visIdx in 0 until visibleLineCount) {
                                        val realLineNumber = foldProjection.visibleLineToRealLine.getOrElse(visIdx) { visIdx + 1 }
                                        val isActive = config.highlightActiveLine && realLineNumber == realCursorLine
                                        val isError = realLineNumber in errorLines
                                        val isWarning = !isError && realLineNumber in warningLines
                                        val isFoldable = showFoldControls && realLineNumber in foldableStartSet
                                        val isFolded = realLineNumber in foldProjection.foldedStartToRegion
                                        val isBookmarked = realLineNumber in bookmarkedLines

                                        val layoutMatchesText = layout != null &&
                                            layout.lineCount > 0 &&
                                            layout.layoutInput.text.text == displayTfv.text
                                        val lineHeightDp = if (layoutMatchesText && layout != null && visIdx < visibleLineOffsets.size) {
                                            val maxLen = layout.layoutInput.text.length
                                            val startOff = visibleLineOffsets[visIdx].coerceIn(0, maxLen)
                                            val endOff = if (visIdx + 1 < visibleLineOffsets.size) {
                                                (visibleLineOffsets[visIdx + 1] - 1).coerceIn(startOff, maxLen)
                                            } else {
                                                maxLen
                                            }
                                            val startLine = layout.getLineForOffset(startOff).coerceIn(0, layout.lineCount - 1)
                                            val endLine = layout.getLineForOffset(endOff).coerceIn(0, layout.lineCount - 1)
                                            val topPx = layout.getLineTop(startLine)
                                            val bottomPx = layout.getLineBottom(endLine)
                                            with(density) { (bottomPx - topPx).coerceAtLeast(1f).toDp() }
                                        } else {
                                            with(density) { lineHeightSp.sp.toDp() }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(lineHeightDp)
                                                .background(
                                                    when {
                                                        isError -> theme.errorLineBg
                                                        isWarning -> EditorWarningLine
                                                        isBookmarked -> Color(0x28FBBF24)
                                                        isActive -> theme.activeLineBg
                                                        else -> Color.Transparent
                                                    },
                                                )
                                                .then(
                                                    when {
                                                        onToggleBookmark != null -> Modifier.clickable {
                                                            onToggleBookmark(realLineNumber)
                                                        }
                                                        isFoldable -> Modifier.clickable {
                                                            onToggleFoldLine?.invoke(realLineNumber)
                                                        }
                                                        else -> Modifier
                                                    },
                                                )
                                                .padding(end = 4.dp, start = 3.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            if (isBookmarked) {
                                                Text(
                                                    text = "★",
                                                    fontSize = (config.fontSizeSp - 3f).coerceAtLeast(8.5f).sp,
                                                    lineHeight = lineHeightSp.sp,
                                                    color = Color(0xFFFBBF24),
                                                    modifier = Modifier
                                                        .padding(end = 2.dp)
                                                        .testTag("gutter_bookmark_$realLineNumber"),
                                                )
                                            } else if (isError || isWarning) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(top = 5.dp, end = 3.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isError) LogError else LogWarning),
                                                )
                                            }
                                            Text(
                                                text = realLineNumber.toString(),
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = (config.fontSizeSp - 1f).coerceAtLeast(9.5f).sp,
                                                lineHeight = lineHeightSp.sp,
                                                fontWeight = if (isActive || isError || isWarning || isBookmarked) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isError -> LogError
                                                    isWarning -> LogWarning
                                                    isBookmarked -> Color(0xFFFBBF24)
                                                    isActive -> theme.gutterActiveText
                                                    else -> theme.gutterText
                                                },
                                            )
                                            if (showFoldControls) {
                                                Text(
                                                    text = when {
                                                        isFolded -> "▸"
                                                        isFoldable -> "▾"
                                                        else -> " "
                                                    },
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = (config.fontSizeSp - 1.5f).coerceAtLeast(9f).sp,
                                                    lineHeight = lineHeightSp.sp,
                                                    color = if (isFolded) LiquidRimCyan else theme.gutterText.copy(alpha = 0.72f),
                                                    modifier = Modifier
                                                        .width(14.dp)
                                                        .padding(start = 3.dp)
                                                        .then(
                                                            if (isFoldable) {
                                                                Modifier.clickable { onToggleFoldLine?.invoke(realLineNumber) }
                                                            } else {
                                                                Modifier
                                                            },
                                                        )
                                                        .testTag("gutter_fold_$realLineNumber"),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(theme.border),
                            )
                        }

                        val codeContainerModifier = if (config.wordWrap) {
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        } else {
                            Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScroll)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        }

                        Box(modifier = codeContainerModifier) {
                            BasicTextField(
                                value = displayTfv,
                                onValueChange = { next ->
                                    var processed = next
                                    if (config.autoIndent) {
                                        processed = CodeEditorUtils.applySmartAutoIndent(displayTfv, processed, config.tabSize)
                                    }
                                    if (config.autoClosePairs && processed.text == next.text) {
                                        processed = SmartEditingEngine.processSmartEdit(
                                            previous = displayTfv,
                                            next = processed,
                                            language = language,
                                            autoClosePairs = true,
                                        )
                                    }
                                    if (config.autoClosePairs && processed.text == next.text) {
                                        processed = CodeIntelligenceEngine.applyAutoClose(displayTfv, processed, language)
                                    }
                                    if (!isFoldedView) {
                                        onValueChange(processed)
                                    } else {
                                        foldedSelection = processed.selection
                                        val mergedFull = CodeFoldingEngine.mergeEditedVisibleText(
                                            originalFullText = value.text,
                                            previousProjection = foldProjection,
                                            editedVisibleText = processed.text,
                                        )
                                        val safeSel = TextRange(
                                            processed.selection.start.coerceIn(0, mergedFull.length),
                                            processed.selection.end.coerceIn(0, mergedFull.length),
                                        )
                                        onValueChange(TextFieldValue(mergedFull, selection = safeSel))
                                    }
                                },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = config.fontSizeSp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    color = theme.textPrimary,
                                ),
                                cursorBrush = SolidColor(theme.accent),
                                visualTransformation = visualTransformation,
                                onTextLayout = { textLayoutResult = it },
                                modifier = Modifier
                                    .then(if (config.wordWrap) Modifier.fillMaxWidth() else Modifier.width(dynamicUnwrappedWidthDp))
                                    .drawBehind {
                                        val layout = textLayoutResult ?: return@drawBehind
                                        if (layout.lineCount <= 0 || layout.layoutInput.text.text != displayTfv.text) {
                                            return@drawBehind
                                        }
                                        val maxLen = layout.layoutInput.text.length
                                        val maxLine = layout.lineCount - 1
                                        for (visIdx in visibleLineOffsets.indices) {
                                            val realLine = foldProjection.visibleLineToRealLine.getOrElse(visIdx) { visIdx + 1 }
                                            val isErr = realLine in errorLines
                                            val isWarn = !isErr && realLine in warningLines
                                            if (!isErr && !isWarn) continue
                                            val startOff = visibleLineOffsets[visIdx].coerceIn(0, maxLen)
                                            val endOff = if (visIdx + 1 < visibleLineOffsets.size) {
                                                (visibleLineOffsets[visIdx + 1] - 1).coerceIn(startOff, maxLen)
                                            } else {
                                                maxLen
                                            }
                                            val top = layout.getLineTop(layout.getLineForOffset(startOff).coerceIn(0, maxLine))
                                            val bottom = layout.getLineBottom(layout.getLineForOffset(endOff).coerceIn(0, maxLine))
                                            val rectHeight = (bottom - top).coerceAtLeast(0f)
                                            if (rectHeight > 0f) {
                                                drawRect(
                                                    color = if (isErr) theme.errorLineBg else EditorWarningLine,
                                                    topLeft = Offset(-12.dp.toPx(), top),
                                                    size = Size(size.width + 24.dp.toPx(), rectHeight),
                                                )
                                            }
                                        }
                                        if (config.highlightActiveLine) {
                                            val safeCursor = displayTfv.selection.start.coerceIn(0, maxLen)
                                            val vLine = layout.getLineForOffset(safeCursor).coerceIn(0, maxLine)
                                            val top = layout.getLineTop(vLine)
                                            val bottom = layout.getLineBottom(vLine)
                                            val rectHeight = (bottom - top).coerceAtLeast(0f)
                                            if (rectHeight > 0f) {
                                                drawRect(
                                                    color = theme.activeLineBg,
                                                    topLeft = Offset(-12.dp.toPx(), top),
                                                    size = Size(size.width + 24.dp.toPx(), rectHeight),
                                                )
                                            }
                                        }
                                        // Highlight all occurrences of active variable / symbol under cursor
                                        if (!isFoldedView && occurrenceRanges.size >= 2) {
                                            val occColor = LiquidRimCyan.copy(alpha = 0.22f)
                                            for (range in occurrenceRanges.take(64)) {
                                                val s = range.first.coerceIn(0, maxLen)
                                                val e = (range.last + 1).coerceIn(s, maxLen)
                                                if (e <= s) continue
                                                runCatching {
                                                    val startBox = layout.getBoundingBox(s)
                                                    val endBox = layout.getBoundingBox((e - 1).coerceAtLeast(s))
                                                    val left = minOf(startBox.left, endBox.left)
                                                    val right = maxOf(startBox.right, endBox.right)
                                                    val top = minOf(startBox.top, endBox.top)
                                                    val bottom = maxOf(startBox.bottom, endBox.bottom)
                                                    val w = (right - left).coerceAtLeast(2f)
                                                    val h = (bottom - top).coerceAtLeast(2f)
                                                    drawRoundRect(
                                                        color = occColor,
                                                        topLeft = Offset(left - 1.5f, top),
                                                        size = Size(w + 3f, h),
                                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    .testTag("code_editor_input"),
                            )
                        }
                    }

                    // Interactive Canvas Code Minimap
                    if (config.showMinimap) {
                        Spacer(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(theme.border),
                        )
                        CodeMinimapStrip(
                            text = displayTfv.text,
                            theme = theme,
                            errorLines = errorLines,
                            activeLine = visibleCursorPos.line,
                            scrollFraction = if (verticalScroll.maxValue > 0) {
                                verticalScroll.value.toFloat() / verticalScroll.maxValue.toFloat()
                            } else {
                                0f
                            },
                            onJumpFraction = { fraction ->
                                scope.launch {
                                    val target = (fraction.coerceIn(0f, 1f) * verticalScroll.maxValue).toInt()
                                    verticalScroll.scrollTo(target)
                                }
                            },
                        )
                    }
                }

                // Transient Dark Liquid Glass Pinch-to-Zoom Indicator
                androidx.compose.animation.AnimatedVisibility(
                    visible = showZoomBadge,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .liquidGlassSlab(
                                cornerRadius = 14.dp,
                                fillColor = LiquidGlassFillDense,
                                rimWidth = 1.dp,
                                rimAlpha = 0.85f,
                                elevation = 8.dp,
                                showTopLeftReflection = true,
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${config.fontSizeSp.roundToInt()}sp",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidRimCyan,
                        )
                    }
                }
            }

            if (config.showStatusBar && !compactStatusBarHidden) {
                HorizontalDivider(color = theme.border)
                Surface(color = theme.statusBarBg) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Ln $realCursorLine, Col ${visibleCursorPos.column}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText,
                                modifier = Modifier
                                    .then(
                                        if (onStatusBarGoToLineClick != null) {
                                            Modifier.clickable(onClick = onStatusBarGoToLineClick)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("editor_cursor_status"),
                            )
                            Text(
                                text = "$realTotalLineCount ln",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText.copy(alpha = 0.78f),
                            )
                            if (isFoldedView) {
                                Text(
                                    text = "▸${foldProjection.activeFoldRegions.size}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiquidRimCyan,
                                )
                            }
                            val errTotal = diagnosticsCount.first.coerceAtLeast(errorLines.size)
                            val warnTotal = diagnosticsCount.second.coerceAtLeast(warningLines.size)
                            Text(
                                text = "✕$errTotal ⚠$warnTotal",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = if (errTotal > 0 || warnTotal > 0) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    errTotal > 0 -> Color(0xFFFFD4D4)
                                    warnTotal > 0 -> Color(0xFFFDE68A)
                                    else -> theme.statusBarText.copy(alpha = 0.85f)
                                },
                                modifier = Modifier
                                    .then(
                                        if (onStatusBarProblemsClick != null) {
                                            Modifier.clickable(onClick = onStatusBarProblemsClick)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("editor_problems_status"),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${config.fontSizeSp.roundToInt()}sp",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText.copy(alpha = 0.78f),
                            )
                            Text(
                                text = if (config.wordWrap) "WRAP" else "NOWRAP",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (config.wordWrap) LiquidRimCyan else theme.statusBarText.copy(alpha = 0.85f),
                                modifier = if (onStatusBarToggleWrap != null) {
                                    Modifier.clickable(onClick = onStatusBarToggleWrap)
                                } else {
                                    Modifier
                                },
                            )
                            Text(
                                text = config.themeId.displayName.removePrefix("VS Code ").removeSuffix(" Dark"),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.statusBarText.copy(alpha = 0.85f),
                                modifier = if (onStatusBarThemeClick != null) {
                                    Modifier.clickable(onClick = onStatusBarThemeClick)
                                } else {
                                    Modifier
                                },
                            )
                            Text(
                                text = language.badge,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidRimCyan,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeMinimapStrip(
    text: String,
    theme: EditorThemePalette,
    errorLines: Set<Int>,
    activeLine: Int,
    scrollFraction: Float,
    onJumpFraction: (Float) -> Unit,
) {
    val previewLines = remember(text) {
        text.lines().take(240)
    }

    Canvas(
        modifier = Modifier
            .width(46.dp)
            .fillMaxHeight()
            .background(theme.sidebarBg.copy(alpha = 0.78f))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.height > 0) {
                        onJumpFraction(offset.y / size.height.toFloat())
                    }
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    if (size.height > 0) {
                        onJumpFraction(change.position.y / size.height.toFloat())
                    }
                }
            }
            .testTag("code_minimap"),
    ) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        val total = previewLines.size.coerceAtLeast(1)
        val rowPitch = (size.height / total.coerceAtLeast(45)).coerceIn(2.2f, 5.5f)
        val barHeight = (rowPitch * 0.62f).coerceAtLeast(1.4f)
        val horizontalPad = 5.dp.toPx()
        val usableWidth = (size.width - horizontalPad * 2).coerceAtLeast(4f)

        previewLines.forEachIndexed { idx, rawLine ->
            val y = idx * rowPitch + 4f
            if (y > size.height) return@forEachIndexed
            val lineNum = idx + 1
            if (lineNum in errorLines) {
                drawRect(
                    color = LogError.copy(alpha = 0.45f),
                    topLeft = Offset(0f, y - 0.5f),
                    size = Size(size.width, rowPitch),
                )
            } else if (lineNum == activeLine) {
                drawRect(
                    color = theme.accent.copy(alpha = 0.28f),
                    topLeft = Offset(0f, y - 0.5f),
                    size = Size(size.width, rowPitch),
                )
            }

            val trimmed = rawLine.trimStart()
            if (trimmed.isNotEmpty()) {
                val indentRatio = ((rawLine.length - trimmed.length).coerceAtMost(24) / 60f)
                val lengthRatio = (trimmed.length.coerceAtMost(64) / 64f).coerceAtLeast(0.12f)
                val startX = horizontalPad + indentRatio * usableWidth
                val maxBarW = (size.width - startX - 3f).coerceAtLeast(0f)
                val width = (lengthRatio * usableWidth).coerceAtMost(maxBarW)
                val tint = when {
                    trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("/*") || trimmed.startsWith("<!--") ->
                        theme.syntaxComment
                    trimmed.startsWith("<?") || trimmed.startsWith("?>") -> theme.syntaxPhpTag
                    trimmed.startsWith("<") -> theme.syntaxTag
                    trimmed.startsWith("if") || trimmed.startsWith("return") || trimmed.startsWith("foreach") || trimmed.startsWith("echo") ->
                        theme.syntaxControlKeyword
                    trimmed.startsWith("function") || trimmed.startsWith("class") || trimmed.startsWith("const") || trimmed.startsWith("public") ->
                        theme.syntaxKeyword
                    trimmed.startsWith("$") -> theme.syntaxVariable
                    else -> theme.textMuted
                }
                if (width > 0f) {
                    drawRect(
                        color = tint.copy(alpha = 0.72f),
                        topLeft = Offset(startX, y),
                        size = Size(width.coerceAtLeast(2f).coerceAtMost(maxBarW.coerceAtLeast(2f)), barHeight),
                    )
                }
            }
        }

        val minViewport = minOf(28f, size.height)
        val viewportHeight = (size.height * 0.24f).coerceIn(minViewport, size.height)
        val maxViewportTop = (size.height - viewportHeight).coerceAtLeast(0f)
        val safeFraction = if (scrollFraction.isFinite()) scrollFraction.coerceIn(0f, 1f) else 0f
        val viewportTop = (maxViewportTop * safeFraction).coerceIn(0f, maxViewportTop)
        drawRect(
            color = theme.accent.copy(alpha = 0.16f),
            topLeft = Offset(0f, viewportTop),
            size = Size(size.width, viewportHeight),
        )
        drawRect(
            color = theme.accent.copy(alpha = 0.65f),
            topLeft = Offset(0f, viewportTop),
            size = Size(2.dp.toPx().coerceAtMost(size.width), viewportHeight),
        )
    }
}
