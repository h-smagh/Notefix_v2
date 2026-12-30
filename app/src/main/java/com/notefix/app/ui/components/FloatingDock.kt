package com.notefix.app.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class DockDestination(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

enum class DockDirection { Top, Middle, Bottom }

private val DEFAULT_DOCK_HEIGHT = 56.dp
private val DEFAULT_DOCK_ICON_SIZE = 40.dp
private val DEFAULT_DOCK_MAGNIFICATION = 68.dp
private val DEFAULT_DOCK_DISTANCE = 148.dp

/**
 * AGSL shader providing real convex glass edge refraction + an optical magnifying
 * lens bubble directly over the blurred backdrop pixels captured by Haze on API 33+.
 * Uses pure neutral luminance sheen (no color/blue tint).
 */
private const val LIQUID_GLASS_LENS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float lensCenterX;
uniform float lensStrength;

half4 main(float2 coord) {
    if (size.x <= 1.0 || size.y <= 1.0) {
        return content.eval(coord);
    }
    float2 uv = coord / size;
    float2 centered = (uv - float2(0.5, 0.5)) * 2.0;

    // Subtle pill-edge glass refraction (curved glass bevel distortion)
    float ax = abs(centered.x);
    float edgeX = ax * ax * ax;
    float edgeY = centered.y * centered.y;
    float2 bevelShift = float2(
        centered.x * edgeX * 0.055,
        centered.y * (edgeY * 0.11 + edgeX * 0.03)
    );

    // Local convex magnifying lens centered on the active/sliding loupe
    float2 lensPos = float2(clamp(lensCenterX / size.x, 0.0, 1.0), 0.5);
    float2 aspect = float2(size.x / size.y, 1.0);
    float2 toLens = (uv - lensPos) * aspect;
    float dist = length(toLens);
    float radius = 0.72;
    float lensFactor = smoothstep(radius, 0.0, dist);
    float magAmount = mix(0.12, 0.30, clamp(lensStrength, 0.0, 1.0));
    float2 lensShift = (toLens / aspect) * (lensFactor * lensFactor * magAmount);

    float2 sampleCoord = clamp(
        coord - (bevelShift * size) - (lensShift * size),
        float2(0.0),
        size - float2(1.0)
    );
    half4 col = content.eval(sampleCoord);

    // Crisp monochrome specular rim + subtle lens brightness lift
    float rim = smoothstep(0.60, 1.0, abs(centered.y)) * 0.07;
    float spec = lensFactor * 0.055 * (0.45 + 0.55 * clamp(lensStrength, 0.0, 1.0));
    half3 rgb = half3(clamp(float3(col.rgb) + float3(rim + spec), 0.0, 1.0));
    return half4(rgb, col.a);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object LiquidGlassShaderFactory {
    fun createOrNull(): RuntimeShader? = try {
        RuntimeShader(LIQUID_GLASS_LENS_AGSL)
    } catch (_: Throwable) {
        null
    }

    fun buildRenderEffect(
        shader: RuntimeShader,
        width: Float,
        height: Float,
        lensCenterX: Float,
        lensStrength: Float,
    ): RenderEffect? {
        if (width <= 1f || height <= 1f) return null
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("lensCenterX", lensCenterX)
        shader.setFloatUniform("lensStrength", lensStrength)
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }
}

/**
 * Liquid-glass floating magnifying dock:
 * - Sculpted full-pill crystal capsule with real Haze backdrop blur + ultra-clear low tint
 *   so scrolling notes and cards shine visibly through instead of looking like a flat bar
 * - On Android 13+ (API 33+), runs an AGSL `RuntimeShader` convex glass refraction & optical
 *   magnifying lens directly over the blurred backdrop pixels (no distortion on sharp icons)
 * - Features a persistent convex **Glass Loupe** bubble wrapping the active icon that morphs
 *   larger, rises upward above the pill, and glides elastically under your finger on tap/drag
 * - Shows a crisp floating label chip directly above the magnified loupe while scrubbing
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    iconSize: Dp = DEFAULT_DOCK_ICON_SIZE,
    iconMagnification: Dp = DEFAULT_DOCK_MAGNIFICATION,
    iconDistance: Dp = DEFAULT_DOCK_DISTANCE,
    direction: DockDirection = DockDirection.Bottom,
    disableMagnification: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val dockPaddingH = 8.dp
    val dockPaddingV = 8.dp
    val dockGap = 6.dp
    val padHPx = with(density) { dockPaddingH.toPx() }
    val sizePx = with(density) { iconSize.toPx() }
    val gapPx = with(density) { dockGap.toPx() }
    val distancePx = with(density) { iconDistance.toPx() }

    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)

    // Pointer X relative to the inner Row (Float.POSITIVE_INFINITY when idle)
    var pointerX by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var rowWidthPx by remember { mutableIntStateOf(0) }
    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    var isInteracting by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(-1) }
    var tapPulseIndex by remember { mutableIntStateOf(-1) }
    var tapPulseNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(tapPulseNonce) {
        if (tapPulseNonce > 0 && tapPulseIndex in items.indices) {
            delay(210L)
            tapPulseIndex = -1
            pointerX = Float.POSITIVE_INFINITY
        }
    }

    val lensShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            LiquidGlassShaderFactory.createOrNull()
        } else {
            null
        }
    }

    fun indexAt(localX: Float): Int {
        if (items.isEmpty() || rowWidthPx <= 0) return -1
        val clamped = localX.coerceIn(0f, rowWidthPx.toFloat())
        val ratio = clamped / rowWidthPx.toFloat()
        return (ratio * items.size).toInt().coerceIn(0, items.lastIndex)
    }

    // Linearly map resting centers across live Row width to prevent sibling-resize oscillation.
    fun restingCenterFor(index: Int): Float {
        if (items.isEmpty()) return 0f
        if (rowWidthPx > 0) {
            return (index + 0.5f) * (rowWidthPx.toFloat() / items.size.toFloat())
        }
        return index * (sizePx + gapPx) + sizePx / 2f
    }

    val effectivePointerX = if (tapPulseIndex in items.indices && !pointerX.isFinite()) {
        restingCenterFor(tapPulseIndex)
    } else {
        pointerX
    }
    val lensActive = !disableMagnification && (isInteracting || tapPulseIndex in items.indices || effectivePointerX.isFinite())

    val rawLensTargetX = when {
        effectivePointerX.isFinite() -> effectivePointerX.coerceIn(0f, max(rowWidthPx.toFloat(), sizePx))
        else -> restingCenterFor(selectedIndex)
    }

    // Smoothly gliding loupe center & optical magnification strength
    val animatedLensCenterX by animateFloatAsState(
        targetValue = rawLensTargetX,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 520f),
        label = "dock_lens_x",
    )
    val animatedLensStrength by animateFloatAsState(
        targetValue = if (lensActive) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "dock_lens_strength",
    )

    val loupeWidth by animateDpAsState(
        targetValue = if (lensActive) 68.dp else 50.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 480f),
        label = "dock_loupe_w",
    )
    val loupeHeight by animateDpAsState(
        targetValue = if (lensActive) 68.dp else 42.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 480f),
        label = "dock_loupe_h",
    )
    val loupeLiftY by animateDpAsState(
        targetValue = if (lensActive && direction == DockDirection.Bottom) (-14).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 480f),
        label = "dock_loupe_y",
    )

    val pillShape = RoundedCornerShape(percent = 50)
    // Ultra-clear translucent neutral glass tints so content behind visibly shines through
    val glassTintColor = if (isDark) {
        Color(0xFF10100F).copy(alpha = 0.24f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }
    val fallbackBg = if (isDark) {
        Color(0xFF171715).copy(alpha = 0.72f)
    } else {
        Color.White.copy(alpha = 0.66f)
    }
    val outerGlassBorder = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.22f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.90f),
                Color.Black.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.55f),
            ),
        )
    }
    val topSheenBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.18f else 0.52f),
            Color.White.copy(alpha = if (isDark) 0.04f else 0.12f),
            Color.Transparent,
        ),
    )

    val loupeShape = RoundedCornerShape(percent = 50)
    val loupeFillBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.16f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f),
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.46f),
            ),
        )
    }
    val loupeBorderBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.30f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                Color.Black.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.75f),
            ),
        )
    }

    val verticalAlign = when (direction) {
        DockDirection.Top -> Alignment.Top
        DockDirection.Middle -> Alignment.CenterVertically
        DockDirection.Bottom -> Alignment.Bottom
    }

    val activeTooltipLabel = if (isInteracting && hoveredIndex in items.indices) {
        items[hoveredIndex].label
    } else {
        null
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Floating magnified glass label chip positioned in overlay so dock height never shifts
        Box(modifier = Modifier.matchParentSize()) {
            AnimatedVisibility(
                visible = activeTooltipLabel != null,
                enter = fadeIn(tween(110)) + scaleIn(
                    initialScale = 0.84f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
                ),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.88f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val chipCenter = (animatedLensCenterX + padHPx).roundToInt()
                        IntOffset(
                            x = chipCenter - 40.dp.roundToPx(),
                            y = (-52).dp.roundToPx(),
                        )
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(80.dp)
                        .shadow(
                            elevation = if (isDark) 8.dp else 4.dp,
                            shape = RoundedCornerShape(percent = 50),
                            ambientColor = Color.Black.copy(alpha = 0.16f),
                        )
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            if (isDark) Color(0xCC1A1A18) else Color(0xE6FFFFFF),
                        )
                        .border(
                            width = 0.75.dp,
                            color = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(percent = 50),
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = activeTooltipLabel.orEmpty(),
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .wrapContentWidth()
                .pointerInput(items.size, padHPx, disableMagnification) {
                    var dragged = false
                    var pressStartX = 0f
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            when (event.type) {
                                PointerEventType.Enter -> {
                                    if (change != null) {
                                        val localX = change.position.x - padHPx
                                        pointerX = localX
                                        hoveredIndex = indexAt(localX)
                                        isInteracting = true
                                    }
                                }
                                PointerEventType.Press -> {
                                    if (change != null) {
                                        dragged = false
                                        isInteracting = true
                                        tapPulseIndex = -1
                                        pressStartX = change.position.x
                                        val localX = change.position.x - padHPx
                                        pointerX = localX
                                        val idx = indexAt(localX)
                                        hoveredIndex = idx
                                        if (idx >= 0) {
                                            lastHapticIndex = idx
                                        }
                                    }
                                }
                                PointerEventType.Move -> {
                                    if (change != null) {
                                        if (abs(change.position.x - pressStartX) > viewConfiguration.touchSlop) {
                                            dragged = true
                                        }
                                        val localX = change.position.x - padHPx
                                        pointerX = localX
                                        val idx = indexAt(localX)
                                        hoveredIndex = idx
                                        if (dragged && idx != lastHapticIndex && idx >= 0) {
                                            lastHapticIndex = idx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                PointerEventType.Release -> {
                                    if (dragged && change != null) {
                                        val idx = indexAt(change.position.x - padHPx)
                                        if (idx in items.indices) {
                                            items[idx].onClick()
                                        }
                                        change.consume()
                                        pointerX = Float.POSITIVE_INFINITY
                                    } else if (change != null) {
                                        val idx = indexAt(change.position.x - padHPx)
                                        if (idx in items.indices) {
                                            tapPulseIndex = idx
                                            tapPulseNonce++
                                            pointerX = restingCenterFor(idx)
                                        } else {
                                            pointerX = Float.POSITIVE_INFINITY
                                        }
                                    } else {
                                        pointerX = Float.POSITIVE_INFINITY
                                    }
                                    isInteracting = false
                                    hoveredIndex = -1
                                    dragged = false
                                    lastHapticIndex = -1
                                }
                                PointerEventType.Exit -> {
                                    isInteracting = false
                                    hoveredIndex = -1
                                    dragged = false
                                    lastHapticIndex = -1
                                    if (tapPulseIndex == -1) {
                                        pointerX = Float.POSITIVE_INFINITY
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        ) {
            // Layer 1: Soft floating shadow behind the detached crystal capsule
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .shadow(
                        elevation = if (isDark) 18.dp else 12.dp,
                        shape = pillShape,
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.42f else 0.16f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.14f),
                    ),
            )

            // Layer 2: Real Haze blurred backdrop + Android 13+ AGSL convex magnifying lens refraction
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(pillShape)
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensShader != null) {
                            val effect = LiquidGlassShaderFactory.buildRenderEffect(
                                shader = lensShader,
                                width = size.width,
                                height = size.height,
                                lensCenterX = animatedLensCenterX + padHPx,
                                lensStrength = animatedLensStrength,
                            )
                            renderEffect = effect?.asComposeRenderEffect()
                        }
                    }
                    .let { base ->
                        if (hazeState != null) {
                            base.hazeEffect(
                                state = hazeState,
                                style = HazeStyle(
                                    backgroundColor = cs.background,
                                    blurRadius = 10.dp,
                                    tint = HazeTint(color = glassTintColor),
                                ),
                            ) {
                                noiseFactor = 0.02f
                            }
                        } else {
                            base.background(fallbackBg)
                        }
                    },
            )

            // Layer 3: Top glass sheen & crisp specular capsule bevel rim
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(pillShape)
                    .background(topSheenBrush)
                    .border(width = 1.dp, brush = outerGlassBorder, shape = pillShape),
            )

            // Layer 4: Sliding sculpted convex magnifying glass Loupe under the active/scrubbed icon
            if (rowWidthPx > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            val xPx = (padHPx + animatedLensCenterX - loupeWidth.toPx() / 2f).roundToInt()
                            val yPx = loupeLiftY.roundToPx()
                            IntOffset(x = xPx, y = yPx)
                        }
                        .requiredSize(width = loupeWidth, height = loupeHeight)
                        .shadow(
                            elevation = if (lensActive) 10.dp else 3.dp,
                            shape = loupeShape,
                            ambientColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.14f),
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.25f else 0.12f),
                        )
                        .clip(loupeShape)
                        .background(loupeFillBrush)
                        .border(width = if (lensActive) 1.25.dp else 0.85.dp, brush = loupeBorderBrush, shape = loupeShape),
                ) {
                    // Inner curved specular crescent reflection inside the magnifying droplet
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 3.dp)
                            .width((loupeWidth * 0.62f).coerceAtLeast(18.dp))
                            .height((loupeHeight * 0.28f).coerceAtLeast(8.dp))
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isDark) 0.30f else 0.72f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }
            }

            // Layer 5: Sharp icons sitting cleanly above the liquid glass loupe
            Row(
                modifier = Modifier
                    .height(DEFAULT_DOCK_HEIGHT)
                    .padding(
                        start = dockPaddingH,
                        end = dockPaddingH,
                        top = if (direction == DockDirection.Top) dockPaddingV else 0.dp,
                        bottom = if (direction == DockDirection.Bottom) dockPaddingV else 0.dp,
                    )
                    .onSizeChanged { rowWidthPx = it.width }
                    .selectableGroup(),
                verticalAlignment = verticalAlign,
                horizontalArrangement = Arrangement.spacedBy(dockGap),
            ) {
                items.forEachIndexed { index, item ->
                    DockIcon(
                        item = item,
                        mouseX = effectivePointerX,
                        iconCenterX = restingCenterFor(index),
                        size = iconSize,
                        magnification = iconMagnification,
                        distancePx = distancePx,
                        direction = direction,
                        disableMagnification = disableMagnification,
                        onClick = {
                            if (!item.selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DockIcon(
    item: DockDestination,
    mouseX: Float,
    iconCenterX: Float,
    size: Dp,
    magnification: Dp,
    distancePx: Float,
    direction: DockDirection,
    disableMagnification: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val itemPadding = max(6f, size.value * 0.2f).dp

    // Magic UI linear triangle falloff: [-distance, 0, distance] -> [size, targetSize, size]
    val targetSize = remember(mouseX, iconCenterX, size, magnification, distancePx, disableMagnification) {
        if (disableMagnification || !mouseX.isFinite() || distancePx <= 0f) {
            size
        } else {
            val dist = abs(mouseX - iconCenterX)
            val t = (1f - dist / distancePx).coerceIn(0f, 1f)
            size + (magnification - size) * t
        }
    }

    val scaleSize by animateDpAsState(
        targetValue = targetSize,
        animationSpec = spring(
            dampingRatio = 0.52f,
            stiffness = 480f,
        ),
        label = "dock_icon_size_${item.id}",
    )

    val iconTint by animateColorAsState(
        targetValue = if (item.selected) cs.onSurface else cs.onSurfaceVariant,
        animationSpec = tween(160),
        label = "dock_icon_tint_${item.id}",
    )

    val anchorAlign = when (direction) {
        DockDirection.Top -> Alignment.Top
        DockDirection.Middle -> Alignment.CenterVertically
        DockDirection.Bottom -> Alignment.Bottom
    }

    Box(
        modifier = Modifier
            .width(scaleSize.coerceAtLeast(size))
            .height(size)
            .wrapContentHeight(align = anchorAlign, unbounded = true),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .requiredSize(scaleSize.coerceAtLeast(size))
                .clip(CircleShape)
                .selectable(
                    selected = item.selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .padding(itemPadding)
                .testTag("nav_${item.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = iconTint,
                modifier = Modifier.size((scaleSize - itemPadding * 2).coerceAtLeast(21.dp)),
            )
        }
    }
}
