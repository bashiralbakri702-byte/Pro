package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared Dark Liquid Glass Gradient Rim Brush:
 * Cyan (#5CCBFF top-left) -> Blue (#4D7CFF mid) -> Violet (#8B6CF5 bottom-right).
 */
fun liquidRimBrush(alpha: Float = 0.85f): Brush = Brush.linearGradient(
    colors = listOf(
        LiquidRimCyan.copy(alpha = alpha),
        LiquidRimBlue.copy(alpha = alpha * 0.88f),
        LiquidRimViolet.copy(alpha = alpha),
    ),
    start = Offset.Zero,
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
)

/**
 * Ambient deep navy background canvas (#050B1F -> #0B1636) with calm depth and zero bright bursts.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        LiquidNavyDeep,
                        LiquidNavyMid,
                        LiquidNavyElevated,
                    ),
                ),
            ),
        content = content,
    )
}

/**
 * Core Dark Liquid Glass Slab Modifier:
 * - Semi-transparent dark blue glass interior (calm, no bright fills)
 * - Soft diagonal reflection near top-left corner ONLY (fades out)
 * - Faint violet edge-light on bottom-right
 * - Thin inner top highlight hairline
 * - 1-1.5dp Cyan -> Blue -> Violet gradient rim
 * - Deep soft shadow + faint outer rim glow ONLY when active/focused/pressed (never inner glow)
 */
fun Modifier.liquidGlassSlab(
    cornerRadius: Dp = 28.dp,
    fillColor: Color = LiquidGlassFill,
    rimWidth: Dp = 1.25.dp,
    rimAlpha: Float = 0.72f,
    elevation: Dp = 14.dp,
    showTopLeftReflection: Boolean = true,
    showOuterRimGlow: Boolean = false,
    bodyTintBrush: Brush? = null,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .then(
            if (showOuterRimGlow) {
                Modifier.drawBehind {
                    val radiusPx = cornerRadius.toPx()
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                LiquidRimCyan.copy(alpha = 0.22f),
                                LiquidRimBlue.copy(alpha = 0.16f),
                                LiquidRimViolet.copy(alpha = 0.22f),
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height),
                        ),
                        topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                        size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                        cornerRadius = CornerRadius(radiusPx + 3.dp.toPx(), radiusPx + 3.dp.toPx()),
                        style = Stroke(width = 4.dp.toPx()),
                    )
                }
            } else {
                Modifier
            },
        )
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = LiquidShadowDeep,
                    spotColor = LiquidShadowDeep,
                )
            } else {
                Modifier
            },
        )
        .clip(shape)
        .background(fillColor)
        .then(if (bodyTintBrush != null) Modifier.background(bodyTintBrush) else Modifier)
        .drawWithContent {
            drawContent()
            val radiusPx = cornerRadius.toPx()
            val strokePx = rimWidth.toPx()

            // Top-left soft diagonal glassy reflection (low opacity, fades out)
            if (showTopLeftReflection) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to LiquidSheenTopLeft,
                            0.28f to Color(0x09EAF2FF),
                            0.55f to Color.Transparent,
                            1.0f to LiquidBottomRightTint,
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }

            // Thin inner top-edge highlight line (top-left light source)
            drawLine(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.15f to LiquidTopHighlight,
                        0.55f to Color(0x1AEAF2FF),
                        1.0f to Color.Transparent,
                    ),
                ),
                start = Offset(radiusPx * 0.45f, strokePx + 0.5.dp.toPx()),
                end = Offset(size.width - radiusPx * 0.45f, strokePx + 0.5.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )

            // Crisp 1-1.5px Cyan -> Blue -> Violet gradient rim
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        LiquidRimCyan.copy(alpha = rimAlpha),
                        LiquidRimBlue.copy(alpha = rimAlpha * 0.82f),
                        LiquidRimViolet.copy(alpha = rimAlpha),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = CornerRadius(
                    (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                    (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                ),
                style = Stroke(width = strokePx),
            )
        }
}

/**
 * 1. CARDS / PANELS: Largest glass slabs, big continuous rounded corners (28dp),
 * subtle top-left reflection, deep floating shadow, calm dark interior.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    fillColor: Color = LiquidGlassFill,
    rimAlpha: Float = 0.62f,
    isHighlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "glass_card_scale",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .liquidGlassSlab(
                cornerRadius = cornerRadius,
                fillColor = fillColor,
                rimWidth = if (isHighlighted || pressed) 1.5.dp else 1.15.dp,
                rimAlpha = if (isHighlighted || pressed) 0.92f else rimAlpha,
                elevation = 16.dp,
                showTopLeftReflection = true,
                showOuterRimGlow = isHighlighted || pressed,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = LiquidRimCyan.copy(alpha = 0.16f)),
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

/**
 * 2. PRIMARY BUTTON: Most solid glass element — denser glass with subtle gradient tint
 * across the body, stronger rim, clearly raised, bold white text, sinks (scale 0.97) on press.
 */
@Composable
fun LiquidGlassPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 20.dp,
    accentStart: Color = LiquidRimCyan,
    accentEnd: Color = LiquidRimViolet,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "primary_btn_scale",
    )
    val rimAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.25f
            pressed -> 1.0f
            else -> 0.92f
        },
        animationSpec = tween(220),
        label = "primary_btn_rim",
    )

    val bodyTint = remember(accentStart, accentEnd, enabled) {
        Brush.linearGradient(
            colors = listOf(
                accentStart.copy(alpha = if (enabled) 0.24f else 0.08f),
                LiquidRimBlue.copy(alpha = if (enabled) 0.28f else 0.10f),
                accentEnd.copy(alpha = if (enabled) 0.22f else 0.08f),
            ),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        )
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .scale(scale)
            .liquidGlassSlab(
                cornerRadius = cornerRadius,
                fillColor = if (enabled) LiquidGlassFillDense else LiquidGlassFillClear,
                rimWidth = 1.5.dp,
                rimAlpha = rimAlpha,
                elevation = if (enabled && !pressed) 14.dp else 4.dp,
                showTopLeftReflection = true,
                showOuterRimGlow = pressed && enabled,
                bodyTintBrush = bodyTint,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.18f)),
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/**
 * 3. SECONDARY BUTTON: Clear, lighter glass, rim gradient ONLY, no dense tint fill.
 * Text in accent color (#5CCBFF).
 */
@Composable
fun LiquidGlassSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 18.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "secondary_btn_scale",
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .scale(scale)
            .liquidGlassSlab(
                cornerRadius = cornerRadius,
                fillColor = LiquidGlassFillClear,
                rimWidth = 1.15.dp,
                rimAlpha = if (!enabled) 0.25f else if (pressed) 0.95f else 0.72f,
                elevation = 0.dp,
                showTopLeftReflection = false,
                showOuterRimGlow = pressed && enabled,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = LiquidRimCyan.copy(alpha = 0.18f)),
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/**
 * 4. ICON BUTTON: Small glass squircle/circle, thin rim, single-color stroke icon, no glow.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 15.dp,
    enabled: Boolean = true,
    isActive: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "icon_btn_scale",
    )

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .liquidGlassSlab(
                cornerRadius = cornerRadius,
                fillColor = if (isActive) LiquidGlassFillDense else LiquidGlassFillClear,
                rimWidth = 1.dp,
                rimAlpha = if (!enabled) 0.2f else if (isActive || pressed) 0.9f else 0.5f,
                elevation = if (isActive) 8.dp else 0.dp,
                showTopLeftReflection = isActive,
                showOuterRimGlow = isActive || pressed,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = LiquidRimCyan.copy(alpha = 0.16f)),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * 5. TEXT INPUT: Recessed glass carved INTO the surface (darker interior, subtle top inner shadow,
 * opposite of raised buttons). On focus, rim turns into the cyan->blue->violet gradient with faint outer glow.
 */
@Composable
fun LiquidGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    cornerRadius: Dp = 18.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium.copy(color = IdeTextPrimary),
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .then(
                if (isFocused) {
                    Modifier.drawBehind {
                        val r = cornerRadius.toPx()
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    LiquidRimCyan.copy(alpha = 0.24f),
                                    LiquidRimBlue.copy(alpha = 0.18f),
                                    LiquidRimViolet.copy(alpha = 0.24f),
                                ),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                            topLeft = Offset(-2.5.dp.toPx(), -2.5.dp.toPx()),
                            size = Size(size.width + 5.dp.toPx(), size.height + 5.dp.toPx()),
                            cornerRadius = CornerRadius(r + 2.5.dp.toPx(), r + 2.5.dp.toPx()),
                            style = Stroke(width = 3.5.dp.toPx()),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(LiquidGlassRecessed)
            .drawWithContent {
                drawContent()
                val r = cornerRadius.toPx()
                // Recessed carved-in top inner shadow (opposite of raised glass buttons)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            LiquidInnerShadowTop,
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = 7.dp.toPx(),
                    ),
                )
                // Border: calm subtle rim when idle, gradient rim when focused
                val strokePx = if (isFocused) 1.4.dp.toPx() else 1.dp.toPx()
                if (isFocused) {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(LiquidRimCyan, LiquidRimBlue, LiquidRimViolet),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height),
                        ),
                        topLeft = Offset(strokePx / 2f, strokePx / 2f),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius((r - strokePx / 2f).coerceAtLeast(0f)),
                        style = Stroke(width = strokePx),
                    )
                } else {
                    drawRoundRect(
                        color = Color(0x389FB2D9),
                        topLeft = Offset(strokePx / 2f, strokePx / 2f),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius((r - strokePx / 2f).coerceAtLeast(0f)),
                        style = Stroke(width = strokePx),
                    )
                }
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leadingIcon?.invoke()
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle.copy(color = IdeTextMuted),
                        maxLines = if (singleLine) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(LiquidRimCyan),
                    interactionSource = interactionSource,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            trailingIcon?.invoke()
        }
    }
}

/**
 * 6. CHIPS / TAGS: Small flat glass pills, thin rim, no depth/shadow.
 */
@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentColor: Color = LiquidRimCyan,
) {
    val shape = RoundedCornerShape(100.dp)
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.16f) else LiquidGlassFillClear,
        animationSpec = tween(220),
        label = "chip_bg",
    )
    val borderBrush = if (selected) {
        liquidRimBrush(alpha = 0.85f)
    } else {
        SolidColor(Color(0x339FB2D9))
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(1.dp, borderBrush), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (selected) accentColor else IdeTextSecondary,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) IdeTextPrimary else IdeTextSecondary,
            maxLines = 1,
        )
    }
}

/**
 * 7. TOGGLES / SWITCHES: Glass capsule track with a glass bead thumb carrying its own
 * tiny top-left highlight; gradient appears ONLY on the filled/checked part.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbSize = 22.dp
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 4.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "glass_switch_offset",
    )

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(LiquidGlassRecessed)
            .then(
                if (checked) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                LiquidRimCyan.copy(alpha = 0.45f),
                                LiquidRimBlue.copy(alpha = 0.55f),
                                LiquidRimViolet.copy(alpha = 0.50f),
                            ),
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .border(
                width = 1.dp,
                brush = if (checked) liquidRimBrush(0.9f) else SolidColor(Color(0x409FB2D9)),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Glass bead thumb with tiny top-left specular highlight
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .shadow(6.dp, CircleShape, ambientColor = LiquidShadowDeep, spotColor = LiquidShadowDeep)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFEAF2FF),
                            Color(0xFFB5CCF5),
                        ),
                        start = Offset.Zero,
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                    ),
                )
                .drawBehind {
                    // Tiny top-left bead highlight
                    drawCircle(
                        color = Color.White.copy(alpha = 0.8f),
                        radius = size.minDimension * 0.18f,
                        center = Offset(size.width * 0.32f, size.height * 0.30f),
                    )
                },
        )
    }
}

/**
 * 8. TOP BAR / HEADERS: Nearly transparent glass, ONLY a faint bottom gradient rim line.
 */
@Composable
fun LiquidGlassTopBarContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LiquidGlassTopBarTint),
    ) {
        content()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            LiquidRimCyan.copy(alpha = 0.32f),
                            LiquidRimBlue.copy(alpha = 0.24f),
                            LiquidRimViolet.copy(alpha = 0.32f),
                        ),
                    ),
                ),
        )
    }
}

data class LiquidNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * 9. FLOATING NAVIGATION BAR: Long detached floating glass slab/pill, strongest depth, thin rim.
 * Inactive icons: #9FB2D9. Active item: small raised glass "lens" behind icon with gradient rim,
 * icon turns white/cyan. NO glowing core.
 */
@Composable
fun LiquidGlassFloatingNavBar(
    items: List<LiquidNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSlab(
                    cornerRadius = 28.dp,
                    fillColor = LiquidGlassFillHeavy,
                    rimWidth = 1.2.dp,
                    rimAlpha = 0.68f,
                    elevation = 20.dp,
                    showTopLeftReflection = true,
                    showOuterRimGlow = false,
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = item.id == selectedId
                val iconTint by animateColorAsState(
                    targetValue = if (selected) LiquidRimCyan else IdeTextSecondary,
                    animationSpec = tween(220),
                    label = "nav_tint_${item.id}",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .then(
                            if (selected) {
                                Modifier.liquidGlassSlab(
                                    cornerRadius = 22.dp,
                                    fillColor = LiquidGlassFillDense,
                                    rimWidth = 1.25.dp,
                                    rimAlpha = 0.90f,
                                    elevation = 8.dp,
                                    showTopLeftReflection = true,
                                    showOuterRimGlow = true,
                                )
                            } else {
                                Modifier.clip(RoundedCornerShape(22.dp))
                            },
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = LiquidRimCyan.copy(alpha = 0.14f)),
                            onClick = { onSelect(item.id) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (item.badgeCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(containerColor = LogError, contentColor = Color.White) {
                                        Text(item.badgeCount.coerceAtMost(99).toString(), fontSize = 9.sp)
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) IdeTextPrimary else IdeTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 10. MODAL / BOTTOM SHEET TOP RIM: Thick glass top gradient hairline for modal sheets & dialogs.
 */
@Composable
fun LiquidGlassSheetTopRim(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.5.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        LiquidRimCyan.copy(alpha = 0.85f),
                        LiquidRimBlue.copy(alpha = 0.85f),
                        LiquidRimViolet.copy(alpha = 0.85f),
                        Color.Transparent,
                    ),
                ),
            ),
    )
}
