package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Ultra-transparent Dark Liquid Glass material tokens: rgba(120, 170, 255, 0.06..0.22)
private val LiquidGlassPureCardFill = Color(0x1678AAFF)      // ~0.086 alpha (most transparent)
private val LiquidGlassPureNavFill = Color(0x1E78AAFF)       // ~0.12 alpha frosted pill
private val LiquidGlassPureNavLens = Color(0x2478AAFF)       // ~0.14 alpha clear liquid lens
private val LiquidGlassPurePrimaryFill = Color(0x3878AAFF)   // ~0.22 alpha (densest glass)
private val LiquidGlassPureSecondaryFill = Color(0x1078AAFF) // ~0.06 alpha (almost clear)
private val LiquidGlassPureRecessedFill = Color(0xB8040817)  // Carved recessed input surface
private val LiquidGlassPureTopBarFill = Color(0xCC060C22)    // Crisp readable glass top bar

private val LiquidTextShadow = Shadow(
    color = Color(0x88020512),
    offset = Offset(0f, 1.5f),
    blurRadius = 3.5f,
)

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
 * Non-consuming pointer observer that tracks finger touch coordinates to draw a soft
 * liquid sheen on glass surfaces without interrupting clicks or scroll gestures.
 */
@Composable
private fun rememberLiquidTouchSheenState(): Pair<Offset?, Modifier> {
    val themeMode = LocalAppUiThemeMode.current
    val reduceMotion = LocalReduceMotion.current
    var touchPos by remember { mutableStateOf<Offset?>(null) }

    val tracker = if (themeMode == AppUiThemeMode.DARK_LIQUID_GLASS && !reduceMotion) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull()
                    touchPos = if (change != null && change.pressed) change.position else null
                }
            }
        }
    } else {
        Modifier
    }
    return touchPos to tracker
}

private data class DropletSpec(
    val angleRad: Double,
    val distancePx: Float,
    val radiusPx: Float,
)

private data class DropletSplashBurst(
    val id: Int,
    val origin: Offset,
    val droplets: List<DropletSpec>,
)

/**
 * Ambient deep navy background canvas (#050B1F -> #0B1636).
 * In [AppUiThemeMode.DARK_LIQUID_GLASS], paints soft blurred blue/violet/cyan ambient glows
 * behind content so ultra-transparent glass slabs visibly refract color behind them.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val themeMode = LocalAppUiThemeMode.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS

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
            )
            .then(
                if (isLiquidPure) {
                    Modifier.drawBehind {
                        if (size.width <= 1f || size.height <= 1f) return@drawBehind
                        // Soft refracted top-left cyan-blue ambient glow
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    LiquidRimBlue.copy(alpha = 0.24f),
                                    LiquidRimCyan.copy(alpha = 0.08f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.16f, size.height * 0.14f),
                                radius = size.minDimension * 0.85f,
                            ),
                            radius = size.minDimension * 0.85f,
                            center = Offset(size.width * 0.16f, size.height * 0.14f),
                        )
                        // Soft refracted mid-right violet ambient glow
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    LiquidRimViolet.copy(alpha = 0.22f),
                                    LiquidRimBlue.copy(alpha = 0.07f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.88f, size.height * 0.44f),
                                radius = size.minDimension * 0.78f,
                            ),
                            radius = size.minDimension * 0.78f,
                            center = Offset(size.width * 0.88f, size.height * 0.44f),
                        )
                        // Soft bottom-left deep cyan-violet refraction behind floating nav bar
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    LiquidRimCyan.copy(alpha = 0.17f),
                                    LiquidRimViolet.copy(alpha = 0.09f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.28f, size.height * 0.88f),
                                radius = size.minDimension * 0.72f,
                            ),
                            radius = size.minDimension * 0.72f,
                            center = Offset(size.width * 0.28f, size.height * 0.88f),
                        )
                    }
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

/**
 * Core Dark Liquid Glass Slab Modifier:
 * - Semi-transparent dark blue glass interior (ultra-transparent in Dark Liquid Glass mode)
 * - Soft diagonal reflection near top-left corner ONLY (fades out)
 * - Optional finger-following light sheen
 * - Thin bright inner top highlight hairline
 * - 1-1.5dp Cyan (#5CCBFF) -> Blue (#4D7CFF) -> Violet (#8B6CF5) gradient rim
 * - Deep soft shadow beneath elements so they float
 */
fun Modifier.liquidGlassSlab(
    cornerRadius: Dp = 28.dp,
    fillColor: Color = LiquidGlassFill,
    rimWidth: Dp = 1.25.dp,
    rimAlpha: Float = 0.78f,
    elevation: Dp = 14.dp,
    showTopLeftReflection: Boolean = true,
    showOuterRimGlow: Boolean = false,
    bodyTintBrush: Brush? = null,
    touchSheenOffset: Offset? = null,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .then(
            if (showOuterRimGlow) {
                Modifier.drawBehind {
                    if (size.width <= 1f || size.height <= 1f) return@drawBehind
                    val radiusPx = cornerRadius.toPx()
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                LiquidRimCyan.copy(alpha = 0.20f),
                                LiquidRimBlue.copy(alpha = 0.14f),
                                LiquidRimViolet.copy(alpha = 0.20f),
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
                        ),
                        topLeft = Offset(-2.5.dp.toPx(), -2.5.dp.toPx()),
                        size = Size(size.width + 5.dp.toPx(), size.height + 5.dp.toPx()),
                        cornerRadius = CornerRadius(radiusPx + 2.5.dp.toPx(), radiusPx + 2.5.dp.toPx()),
                        style = Stroke(width = 3.5.dp.toPx()),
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
            if (size.width <= 1f || size.height <= 1f) return@drawWithContent
            val radiusPx = cornerRadius.toPx()
            val strokePx = rimWidth.toPx()
            val gradEnd = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))

            // Top-left soft diagonal glassy reflection (fades out cleanly)
            if (showTopLeftReflection) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to LiquidSheenTopLeft,
                            0.26f to Color(0x0AEAF2FF),
                            0.52f to Color.Transparent,
                            1.0f to LiquidBottomRightTint.copy(alpha = 0.10f),
                        ),
                        start = Offset.Zero,
                        end = gradEnd,
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }

            // Finger-following soft light sheen across the glass surface
            if (touchSheenOffset != null) {
                val sheenRadius = (size.minDimension * 0.95f).coerceIn(72f, 220f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x2AEAF2FF),
                            LiquidRimCyan.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = touchSheenOffset,
                        radius = sheenRadius,
                    ),
                    radius = sheenRadius,
                    center = touchSheenOffset,
                )
            }

            // Thin bright inner top-edge highlight line (top-left light source)
            val lineStartX = radiusPx * 0.42f
            val lineEndX = size.width - radiusPx * 0.42f
            if (lineEndX > lineStartX) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.14f to Color(0x52EAF2FF),
                            0.55f to Color(0x1EEAF2FF),
                            1.0f to Color.Transparent,
                        ),
                    ),
                    start = Offset(lineStartX, strokePx + 0.5.dp.toPx()),
                    end = Offset(lineEndX, strokePx + 0.5.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // Crisp 1-1.5px Cyan -> Blue -> Violet gradient rim
            val rimW = (size.width - strokePx).coerceAtLeast(0f)
            val rimH = (size.height - strokePx).coerceAtLeast(0f)
            if (rimW > 0f && rimH > 0f) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            LiquidRimCyan.copy(alpha = rimAlpha),
                            LiquidRimBlue.copy(alpha = rimAlpha * 0.85f),
                            LiquidRimViolet.copy(alpha = rimAlpha),
                        ),
                        start = Offset.Zero,
                        end = gradEnd,
                    ),
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(rimW, rimH),
                    cornerRadius = CornerRadius(
                        (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                        (radiusPx - strokePx / 2f).coerceAtLeast(0f),
                    ),
                    style = Stroke(width = strokePx),
                )
            }
        }
}

/**
 * 1. CARDS / PANELS: Large glass slabs (28-32dp radius), the most transparent in Dark Liquid Glass,
 * no distortion on touch — only the soft finger-following sheen.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    fillColor: Color? = null,
    rimAlpha: Float = 0.68f,
    isHighlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val themeMode = LocalAppUiThemeMode.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    val effectiveFill = fillColor ?: if (isLiquidPure) LiquidGlassPureCardFill else LiquidGlassFill
    val effectiveRadius = if (isLiquidPure && cornerRadius >= 24.dp) 30.dp else cornerRadius

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val (touchSheen, sheenModifier) = rememberLiquidTouchSheenState()
    val scale by animateFloatAsState(
        targetValue = if (!isLiquidPure && pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "glass_card_scale",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .then(sheenModifier)
            .liquidGlassSlab(
                cornerRadius = effectiveRadius,
                fillColor = effectiveFill,
                rimWidth = if (isHighlighted || pressed) 1.4.dp else 1.15.dp,
                rimAlpha = if (isHighlighted || pressed) 0.94f else rimAlpha,
                elevation = if (isLiquidPure) 18.dp else 14.dp,
                showTopLeftReflection = true,
                showOuterRimGlow = isHighlighted && !isLiquidPure,
                touchSheenOffset = touchSheen,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = LiquidRimCyan.copy(alpha = 0.14f)),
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
 * 2. PRIMARY BUTTON: Raised, densest glass (~0.22 tint), stronger rim, bold white text.
 * On press in Dark Liquid Glass: scale 0.97 + 5-6 small glass droplets (6-10px) splash out
 * 25-55px from exact touch point, shrinking to zero over ~600ms and merging back.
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
    val themeMode = LocalAppUiThemeMode.current
    val reduceMotion = LocalReduceMotion.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    val density = LocalDensity.current

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scope = rememberCoroutineScope()

    var touchSheen by remember { mutableStateOf<Offset?>(null) }
    var splashBurst by remember { mutableStateOf<DropletSplashBurst?>(null) }
    var burstSeq by remember { mutableIntStateOf(0) }
    val splashProgress = remember { Animatable(1f) }

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "primary_btn_scale",
    )
    val rimAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.25f
            pressed -> 1.0f
            else -> 0.94f
        },
        animationSpec = tween(220),
        label = "primary_btn_rim",
    )

    val bodyTint = remember(accentStart, accentEnd, enabled, isLiquidPure) {
        if (isLiquidPure) {
            Brush.linearGradient(
                colors = listOf(
                    accentStart.copy(alpha = if (enabled) 0.20f else 0.06f),
                    LiquidRimBlue.copy(alpha = if (enabled) 0.22f else 0.08f),
                    accentEnd.copy(alpha = if (enabled) 0.18f else 0.06f),
                ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
            )
        } else {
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
    }

    val dropletObserver = if (isLiquidPure && !reduceMotion && enabled) {
        Modifier.pointerInput(enabled) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull()
                    if (change != null && change.pressed) {
                        val wasDown = touchSheen != null
                        touchSheen = change.position
                        if (!wasDown) {
                            val seq = ++burstSeq
                            val baseAngle = (seq * 0.73) % (2 * PI)
                            val droplets = List(6) { idx ->
                                val angle = baseAngle + idx * (2.0 * PI / 6.0) + (idx % 2) * 0.22
                                val distPx = with(density) { (26f + (idx * 6f) % 28f).dp.toPx() * 0.55f }
                                val radPx = with(density) { (3.2f + (idx % 3) * 0.9f).dp.toPx() }
                                DropletSpec(angle, distPx.coerceIn(25f, 55f), radPx)
                            }
                            splashBurst = DropletSplashBurst(seq, change.position, droplets)
                            scope.launch {
                                splashProgress.snapTo(0f)
                                splashProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
                                )
                            }
                        }
                    } else {
                        touchSheen = null
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .heightIn(min = 34.dp)
            .scale(if (reduceMotion) 1f else scale)
            .then(dropletObserver)
            .liquidGlassSlab(
                cornerRadius = cornerRadius,
                fillColor = when {
                    !enabled -> LiquidGlassFillClear
                    isLiquidPure -> LiquidGlassPurePrimaryFill
                    else -> LiquidGlassFillDense
                },
                rimWidth = 1.5.dp,
                rimAlpha = rimAlpha,
                elevation = if (enabled && !pressed) 14.dp else 4.dp,
                showTopLeftReflection = true,
                showOuterRimGlow = pressed && enabled && !isLiquidPure,
                bodyTintBrush = bodyTint,
                touchSheenOffset = touchSheen,
            )
            .drawWithContent {
                drawContent()
                val burst = splashBurst
                val p = splashProgress.value
                if (isLiquidPure && !reduceMotion && burst != null && p < 0.99f) {
                    val alpha = (1f - p).coerceIn(0f, 1f)
                    val travel = if (p < 0.65f) (p / 0.65f) else (1f - (p - 0.65f) / 0.35f * 0.35f)
                    val radiusFactor = (1f - p).coerceIn(0f, 1f)
                    burst.droplets.forEach { d ->
                        val dx = cos(d.angleRad).toFloat() * d.distancePx * travel
                        val dy = sin(d.angleRad).toFloat() * d.distancePx * travel
                        val center = Offset(burst.origin.x + dx, burst.origin.y + dy)
                        val r = (d.radiusPx * radiusFactor).coerceAtLeast(0.5f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.78f * alpha),
                                    LiquidRimCyan.copy(alpha = 0.48f * alpha),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = r * 1.4f,
                            ),
                            radius = r,
                            center = center,
                        )
                    }
                }
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.16f)),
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
 * 3. SECONDARY BUTTON: Almost clear glass, gradient rim only, accent-colored text,
 * press scale 0.97 + soft finger sheen & subtle droplet splash in Dark Liquid Glass mode.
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
    val themeMode = LocalAppUiThemeMode.current
    val reduceMotion = LocalReduceMotion.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val (touchSheen, sheenModifier) = rememberLiquidTouchSheenState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "secondary_btn_scale",
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .scale(if (reduceMotion) 1f else scale)
            .then(sheenModifier)
            .liquidGlassSlab(
                cornerRadius = cornerRadius,
                fillColor = if (isLiquidPure) LiquidGlassPureSecondaryFill else LiquidGlassFillClear,
                rimWidth = 1.2.dp,
                rimAlpha = if (!enabled) 0.25f else if (pressed) 0.98f else 0.78f,
                elevation = if (isLiquidPure) 6.dp else 0.dp,
                showTopLeftReflection = isLiquidPure,
                showOuterRimGlow = pressed && enabled && !isLiquidPure,
                touchSheenOffset = touchSheen,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = LiquidRimCyan.copy(alpha = 0.16f)),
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
 * 4. ICON BUTTON: Small glass squircle/circle, thin rim, single-color rounded stroke icon, no glow.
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
    val themeMode = LocalAppUiThemeMode.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val (touchSheen, sheenModifier) = rememberLiquidTouchSheenState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "icon_btn_scale",
    )

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .then(sheenModifier)
            .liquidGlassSlab(
                cornerRadius = cornerRadius,
                fillColor = when {
                    isActive && isLiquidPure -> LiquidGlassPurePrimaryFill
                    isActive -> LiquidGlassFillDense
                    isLiquidPure -> LiquidGlassPureSecondaryFill
                    else -> LiquidGlassFillClear
                },
                rimWidth = 1.1.dp,
                rimAlpha = if (!enabled) 0.2f else if (isActive || pressed) 0.92f else 0.56f,
                elevation = if (isActive) 8.dp else 2.dp,
                showTopLeftReflection = isActive || isLiquidPure,
                showOuterRimGlow = (isActive || pressed) && !isLiquidPure,
                touchSheenOffset = touchSheen,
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
 * 5. TEXT INPUT: Recessed (carved into the surface), darker than surroundings, inner shadow,
 * faint rim. Focus: rim becomes the full gradient with a soft glow. No distortion, only sheen.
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
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium.copy(
        color = IdeTextPrimary,
        shadow = LiquidTextShadow,
    ),
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val themeMode = LocalAppUiThemeMode.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val (touchSheen, sheenModifier) = rememberLiquidTouchSheenState()
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .then(sheenModifier)
            .then(
                if (isFocused) {
                    Modifier.drawBehind {
                        if (size.width <= 1f || size.height <= 1f) return@drawBehind
                        val r = cornerRadius.toPx()
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    LiquidRimCyan.copy(alpha = 0.24f),
                                    LiquidRimBlue.copy(alpha = 0.18f),
                                    LiquidRimViolet.copy(alpha = 0.24f),
                                ),
                                start = Offset.Zero,
                                end = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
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
            .background(if (isLiquidPure) LiquidGlassPureRecessedFill else LiquidGlassRecessed)
            .drawWithContent {
                drawContent()
                if (size.width <= 1f || size.height <= 1f) return@drawWithContent
                val r = cornerRadius.toPx()
                // Recessed carved-in top inner shadow
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            LiquidInnerShadowTop,
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = 8.dp.toPx().coerceAtMost(size.height),
                    ),
                )
                // Soft finger-following sheen (no distortion)
                if (touchSheen != null) {
                    val sheenR = (size.minDimension * 1.1f).coerceIn(50f, 150f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x1EEAF2FF), Color.Transparent),
                            center = touchSheen,
                            radius = sheenR,
                        ),
                        radius = sheenR,
                        center = touchSheen,
                    )
                }
                // Border: faint rim when idle, full gradient rim when focused
                val strokePx = if (isFocused) 1.4.dp.toPx() else 1.dp.toPx()
                val borderW = (size.width - strokePx).coerceAtLeast(0f)
                val borderH = (size.height - strokePx).coerceAtLeast(0f)
                if (borderW > 0f && borderH > 0f) {
                    if (isFocused) {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(LiquidRimCyan, LiquidRimBlue, LiquidRimViolet),
                                start = Offset.Zero,
                                end = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
                            ),
                            topLeft = Offset(strokePx / 2f, strokePx / 2f),
                            size = Size(borderW, borderH),
                            cornerRadius = CornerRadius((r - strokePx / 2f).coerceAtLeast(0f)),
                            style = Stroke(width = strokePx),
                        )
                    } else {
                        drawRoundRect(
                            color = Color(0x389FB2D9),
                            topLeft = Offset(strokePx / 2f, strokePx / 2f),
                            size = Size(borderW, borderH),
                            cornerRadius = CornerRadius((r - strokePx / 2f).coerceAtLeast(0f)),
                            style = Stroke(width = strokePx),
                        )
                    }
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
 * 6. CHIPS / TAGS: Flat clear glass pills with a thin rim.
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
    val themeMode = LocalAppUiThemeMode.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    val shape = RoundedCornerShape(100.dp)
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && isLiquidPure -> accentColor.copy(alpha = 0.14f)
            selected -> accentColor.copy(alpha = 0.16f)
            isLiquidPure -> LiquidGlassPureSecondaryFill
            else -> LiquidGlassFillClear
        },
        animationSpec = tween(220),
        label = "chip_bg",
    )
    val borderBrush = if (selected) {
        liquidRimBrush(alpha = 0.90f)
    } else {
        SolidColor(Color(0x369FB2D9))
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
                tint = if (selected) Color.White else IdeTextSecondary,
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
 * 7. TOGGLES / SWITCHES: Clear glass capsule track, glass bead thumb with tiny highlight,
 * gradient ONLY on filled checked part.
 * In Dark Liquid Glass mode (when !reduceMotion): thumb stretches wider (22dp -> 30dp / ~26px -> 36px)
 * while pressed or dragged, then snaps back with spring overshoot (damping ~0.68).
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeMode = LocalAppUiThemeMode.current
    val reduceMotion = LocalReduceMotion.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS

    val trackWidth = 54.dp
    val trackHeight = 30.dp
    val baseThumbSize = 22.dp

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var pointerDown by remember { mutableStateOf(false) }
    val isStretched = isLiquidPure && !reduceMotion && (pressed || pointerDown)

    val thumbWidth by animateDpAsState(
        targetValue = if (isStretched) 30.dp else baseThumbSize,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glass_switch_thumb_w",
    )

    val targetOffset = if (checked) (trackWidth - thumbWidth - 4.dp) else 4.dp
    val thumbOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "glass_switch_offset",
    )

    val stretchTracker = if (isLiquidPure && !reduceMotion) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pointerDown = true
                do {
                    val event = awaitPointerEvent()
                } while (event.changes.any { it.pressed })
                pointerDown = false
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(if (isLiquidPure) LiquidGlassPureSecondaryFill else LiquidGlassRecessed)
            .then(
                if (checked) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                LiquidRimCyan.copy(alpha = 0.45f),
                                LiquidRimBlue.copy(alpha = 0.52f),
                                LiquidRimViolet.copy(alpha = 0.48f),
                            ),
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .border(
                width = 1.dp,
                brush = if (checked) liquidRimBrush(0.92f) else SolidColor(Color(0x459FB2D9)),
                shape = CircleShape,
            )
            .then(stretchTracker)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Glass bead thumb with tiny top-left specular highlight
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(width = thumbWidth, height = baseThumbSize)
                .shadow(6.dp, CircleShape, ambientColor = LiquidShadowDeep, spotColor = LiquidShadowDeep)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF3F8FF),
                            Color(0xFFB5CCF5),
                        ),
                        start = Offset.Zero,
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                    ),
                )
                .drawBehind {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = size.minDimension * 0.17f,
                        center = Offset(size.minDimension * 0.34f, size.height * 0.30f),
                    )
                },
        )
    }
}

/**
 * 8. TOP BAR / HEADERS: Nearly transparent glass with a faint bottom gradient rim line.
 * Automatically applies [Modifier.statusBarsPadding] when [applyStatusBarPadding] is true
 * so the Android clock, notifications, Wi-Fi, and battery icons NEVER overlap top bar buttons.
 */
@Composable
fun LiquidGlassTopBarContainer(
    modifier: Modifier = Modifier,
    applyStatusBarPadding: Boolean = true,
    content: @Composable () -> Unit,
) {
    val themeMode = LocalAppUiThemeMode.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isLiquidPure) LiquidGlassPureTopBarFill else LiquidGlassTopBarTint)
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier),
    ) {
        content()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            LiquidRimCyan.copy(alpha = 0.35f),
                            LiquidRimBlue.copy(alpha = 0.25f),
                            LiquidRimViolet.copy(alpha = 0.35f),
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
 * 9. FLOATING NAVIGATION BAR: Detached floating glass pill with strongest frosted depth.
 * - Inactive icons: thin outline #9FB2D9.
 * - Active item: clear glass "liquid lens" behind icon with gradient rim; active icon turns white.
 * - In [AppUiThemeMode.DARK_LIQUID_GLASS] (when !reduceMotion): switching tabs stretches the lens
 *   like mercury — leading edge moves first (~220ms), trailing edge follows (~450ms delayed),
 *   vertical squash to ~80% mid-move, then settles with spring damping ~0.7!
 */
@Composable
fun LiquidGlassFloatingNavBar(
    items: List<LiquidNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeMode = LocalAppUiThemeMode.current
    val reduceMotion = LocalReduceMotion.current
    val isLiquidPure = themeMode == AppUiThemeMode.DARK_LIQUID_GLASS
    val layoutDir = LocalLayoutDirection.current

    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val itemCount = items.size.coerceAtLeast(1)

    // Visual index accounts for RTL vs LTR slot order inside the Row
    val visualSelectedIndex = if (layoutDir == LayoutDirection.Rtl) {
        (itemCount - 1) - selectedIndex
    } else {
        selectedIndex
    }

    // Mercury-stretching liquid lens edge animators (in visual slot units 0..itemCount)
    val leftEdgeAnim = remember { Animatable(visualSelectedIndex.toFloat()) }
    val rightEdgeAnim = remember { Animatable((visualSelectedIndex + 1).toFloat()) }
    val squashYAnim = remember { Animatable(1f) }

    LaunchedEffect(visualSelectedIndex, isLiquidPure, reduceMotion) {
        val targetLeft = visualSelectedIndex.toFloat()
        val targetRight = (visualSelectedIndex + 1).toFloat()

        if (!isLiquidPure || reduceMotion) {
            leftEdgeAnim.snapTo(targetLeft)
            rightEdgeAnim.snapTo(targetRight)
            squashYAnim.snapTo(1f)
            return@LaunchedEffect
        }

        val currentLeft = leftEdgeAnim.value
        if (abs(targetLeft - currentLeft) < 0.01f) {
            leftEdgeAnim.snapTo(targetLeft)
            rightEdgeAnim.snapTo(targetRight)
            squashYAnim.snapTo(1f)
            return@LaunchedEffect
        }

        val movingRight = targetLeft > currentLeft

        // Launch vertical mercury squash (~80% mid-move -> settles back to 100%)
        launch {
            squashYAnim.animateTo(
                targetValue = 0.80f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
            )
            squashYAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
            )
        }

        // Leading edge moves fast (~220ms), trailing edge follows (~450ms, slightly delayed)
        if (movingRight) {
            launch {
                rightEdgeAnim.animateTo(
                    targetValue = targetRight,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
            }
            launch {
                delay(55L)
                leftEdgeAnim.animateTo(
                    targetValue = targetLeft,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
                )
            }
        } else {
            launch {
                leftEdgeAnim.animateTo(
                    targetValue = targetLeft,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
            }
            launch {
                delay(55L)
                rightEdgeAnim.animateTo(
                    targetValue = targetRight,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSlab(
                    cornerRadius = 30.dp,
                    fillColor = if (isLiquidPure) Color(0xCC071029) else LiquidGlassFillHeavy,
                    rimWidth = 1.25.dp,
                    rimAlpha = if (isLiquidPure) 0.82f else 0.68f,
                    elevation = 22.dp,
                    showTopLeftReflection = true,
                    showOuterRimGlow = false,
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val innerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val slotWidthPx = innerWidthPx / itemCount.toFloat()

            // Continuous Mercury Liquid Lens Layer (Dark Liquid Glass mode)
            if (isLiquidPure) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    val leftPx = (leftEdgeAnim.value * slotWidthPx).coerceIn(0f, size.width)
                    val rightPx = (rightEdgeAnim.value * slotWidthPx).coerceIn(leftPx + 12f, size.width)
                    val lensW = (rightPx - leftPx).coerceAtLeast(12f)
                    val lensH = size.height * squashYAnim.value.coerceIn(0.75f, 1.05f)
                    val topY = (size.height - lensH) / 2f
                    val radius = (lensH * 0.44f).coerceAtMost(24.dp.toPx())

                    // Clear liquid glass lens body (rgba(120,170,255,0.14))
                    drawRoundRect(
                        color = LiquidGlassPureNavLens,
                        topLeft = Offset(leftPx, topY),
                        size = Size(lensW, lensH),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    // Subtle top-left glass reflection inside lens
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0x2AEAF2FF),
                                Color.Transparent,
                                LiquidRimViolet.copy(alpha = 0.08f),
                            ),
                            start = Offset(leftPx, topY),
                            end = Offset(rightPx, topY + lensH),
                        ),
                        topLeft = Offset(leftPx, topY),
                        size = Size(lensW, lensH),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    // Thin top bright inner edge
                    val hlPad = radius * 0.45f
                    if (lensW > hlPad * 2f) {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0x66FFFFFF),
                                    Color.Transparent,
                                ),
                                startX = leftPx + hlPad,
                                endX = rightPx - hlPad,
                            ),
                            start = Offset(leftPx + hlPad, topY + 1.5.dp.toPx()),
                            end = Offset(rightPx - hlPad, topY + 1.5.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    // Gradient rim around the stretching liquid lens
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(LiquidRimCyan, LiquidRimBlue, LiquidRimViolet),
                            start = Offset(leftPx, topY),
                            end = Offset(rightPx, topY + lensH),
                        ),
                        topLeft = Offset(leftPx + 0.7.dp.toPx(), topY + 0.7.dp.toPx()),
                        size = Size((lensW - 1.4.dp.toPx()).coerceAtLeast(1f), (lensH - 1.4.dp.toPx()).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = 1.35.dp.toPx()),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val selected = item.id == selectedId
                    val interactionSource = remember(item.id) { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val activeIconColor = if (isLiquidPure) Color.White else LiquidRimCyan
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) activeIconColor else IdeTextSecondary,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "nav_tint_${item.id}",
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) Color.White else IdeTextSecondary,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "nav_label_${item.id}",
                    )
                    val itemScale by animateFloatAsState(
                        targetValue = when {
                            reduceMotion -> 1f
                            pressed -> 0.93f
                            selected -> 1.03f
                            else -> 0.98f
                        },
                        animationSpec = spring(
                            dampingRatio = 0.7f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "nav_scale_${item.id}",
                    )
                    val iconLift by animateDpAsState(
                        targetValue = if (selected && !reduceMotion) (-1.5).dp else 0.dp,
                        animationSpec = spring(
                            dampingRatio = 0.7f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "nav_lift_${item.id}",
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .scale(itemScale)
                            .testTag("liquid_nav_item_${item.id}")
                            .then(
                                if (selected && !isLiquidPure) {
                                    Modifier.liquidGlassSlab(
                                        cornerRadius = 22.dp,
                                        fillColor = LiquidGlassFillDense,
                                        rimWidth = 1.3.dp,
                                        rimAlpha = 0.94f,
                                        elevation = 10.dp,
                                        showTopLeftReflection = true,
                                        showOuterRimGlow = true,
                                    )
                                } else {
                                    Modifier.clip(RoundedCornerShape(22.dp))
                                },
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = LiquidRimCyan.copy(alpha = 0.16f)),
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
                                    modifier = Modifier.offset(y = iconLift),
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
                                    modifier = Modifier
                                        .size(20.dp)
                                        .offset(y = iconLift),
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = if (selected) LiquidTextShadow else null,
                                ),
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = labelColor,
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
