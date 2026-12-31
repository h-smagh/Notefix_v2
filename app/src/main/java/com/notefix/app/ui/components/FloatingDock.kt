package com.notefix.app.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import kotlin.math.roundToInt

enum class DockOrientation {
    Horizontal,
    Vertical,
}

data class DockDestination(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

// Concentric pill proportions:
// Horizontal resting: item 72x52 (r=26), pad 6dp -> outer 236x64 (r=32). Peak: 98x60 -> ~286x72.
// Vertical resting:   item 64x64 (r=32), pad 6dp -> outer 76x212 (r=38). Peak: 74x84 -> ~86x260.
private val DEFAULT_DISTANCE = 140.dp
private val DOCK_PAD = 6.dp
private val DOCK_GAP = 4.dp

private val H_BASE_MAIN = 72.dp
private val H_MAX_MAIN = 98.dp
private val H_BASE_CROSS = 52.dp
private val H_MAX_CROSS = 60.dp

private val V_BASE_MAIN = 64.dp
private val V_MAX_MAIN = 84.dp
private val V_BASE_CROSS = 64.dp
private val V_MAX_CROSS = 74.dp

private val BASE_ICON_SIZE = 21.dp
private val MAX_ICON_SIZE = 30.dp

/**
 * Subtle AGSL glass shader adding gentle bevel refraction and optical lens magnification
 * to the Haze-blurred backdrop pixels on Android 13+ (API 33+).
 */
private const val MINIMAL_GLASS_LENS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float lensCenterAxis;
uniform float lensStrength;
uniform float isVertical;

half4 main(float2 coord) {
    if (size.x <= 1.0 || size.y <= 1.0) {
        return content.eval(coord);
    }
    float2 uv = coord / size;
    float2 centered = (uv - float2(0.5, 0.5)) * 2.0;

    float ax = abs(centered.x);
    float ay = abs(centered.y);
    float edgeX = ax * ax * ax;
    float edgeY = ay * ay * ay;
    float2 bevelShift = isVertical > 0.5
        ? float2(centered.x * (ax * ax * 0.075 + edgeY * 0.018), centered.y * edgeY * 0.036)
        : float2(centered.x * edgeX * 0.036, centered.y * (ay * ay * 0.075 + edgeX * 0.018));

    float2 lensPos = isVertical > 0.5
        ? float2(0.5, clamp(lensCenterAxis / size.y, 0.0, 1.0))
        : float2(clamp(lensCenterAxis / size.x, 0.0, 1.0), 0.5);
    float2 aspect = isVertical > 0.5
        ? float2(1.0, size.y / size.x)
        : float2(size.x / size.y, 1.0);
    float2 toLens = (uv - lensPos) * aspect;
    float dist = length(toLens);
    float lensFactor = smoothstep(0.68, 0.0, dist);
    float magAmount = mix(0.06, 0.20, clamp(lensStrength, 0.0, 1.0));
    float2 lensShift = (toLens / aspect) * (lensFactor * lensFactor * magAmount);

    float2 sampleCoord = clamp(
        coord - (bevelShift * size) - (lensShift * size),
        float2(0.0),
        size - float2(1.0)
    );
    half4 col = content.eval(sampleCoord);

    float rimAxis = isVertical > 0.5 ? abs(centered.x) : abs(centered.y);
    float rim = smoothstep(0.66, 1.0, rimAxis) * 0.048;
    float spec = lensFactor * 0.038 * (0.4 + 0.6 * clamp(lensStrength, 0.0, 1.0));
    half3 rgb = half3(clamp(float3(col.rgb) + float3(rim + spec), 0.0, 1.0));
    return half4(rgb, col.a);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object GlassLensShaderFactory {
    fun createOrNull(): RuntimeShader? = try {
        RuntimeShader(MINIMAL_GLASS_LENS_AGSL)
    } catch (_: Throwable) {
        null
    }

    fun buildRenderEffect(
        shader: RuntimeShader,
        width: Float,
        height: Float,
        lensCenterAxis: Float,
        lensStrength: Float,
        isVertical: Boolean,
    ): RenderEffect? {
        if (width <= 1f || height <= 1f) return null
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("lensCenterAxis", lensCenterAxis)
        shader.setFloatUniform("lensStrength", lensStrength)
        shader.setFloatUniform("isVertical", if (isVertical) 1f else 0f)
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }
}

/**
 * Minimal concentric liquid-glass floating dock supporting both horizontal (bottom center)
 * and vertical (left side for tablets/landscape) orientations with elastic Magic UI zoom wave.
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    orientation: DockOrientation = DockOrientation.Horizontal,
    distance: Dp = DEFAULT_DISTANCE,
) {
    val isVertical = orientation == DockOrientation.Vertical
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val baseMainDp = if (isVertical) V_BASE_MAIN else H_BASE_MAIN
    val maxMainDp = if (isVertical) V_MAX_MAIN else H_MAX_MAIN
    val baseCrossDp = if (isVertical) V_BASE_CROSS else H_BASE_CROSS
    val maxCrossDp = if (isVertical) V_MAX_CROSS else H_MAX_CROSS

    val padPx = with(density) { DOCK_PAD.toPx() }
    val baseMainPx = with(density) { baseMainDp.toPx() }
    val maxMainPx = with(density) { maxMainDp.toPx() }
    val baseCrossPx = with(density) { baseCrossDp.toPx() }
    val maxCrossPx = with(density) { maxCrossDp.toPx() }
    val gapPx = with(density) { DOCK_GAP.toPx() }
    val distancePx = with(density) { distance.toPx() }

    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)

    var pointerAxis by remember(isVertical) { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var containerMainPx by remember(isVertical) { mutableIntStateOf(0) }
    var lastHapticIndex by remember { mutableIntStateOf(-1) }
    var tapPulseIndex by remember { mutableIntStateOf(-1) }
    var tapPulseNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(tapPulseNonce) {
        if (tapPulseNonce > 0 && tapPulseIndex in items.indices) {
            delay(250L)
            tapPulseIndex = -1
        }
    }

    val lensShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GlassLensShaderFactory.createOrNull()
        } else {
            null
        }
    }

    fun indexAt(localAxis: Float): Int {
        if (items.isEmpty() || containerMainPx <= 0) return -1
        val ratio = (localAxis.coerceIn(0f, containerMainPx.toFloat()) / containerMainPx.toFloat())
        return (ratio * items.size).toInt().coerceIn(0, items.lastIndex)
    }

    fun restingCenterFor(index: Int): Float {
        if (items.isEmpty()) return 0f
        if (containerMainPx > 0) {
            return (index + 0.5f) * (containerMainPx.toFloat() / items.size.toFloat())
        }
        return index * (baseMainPx + gapPx) + baseMainPx / 2f
    }

    val isDraggingOrHovering = pointerAxis.isFinite()
    val isTapPulsing = !isDraggingOrHovering && tapPulseIndex in items.indices
    val isInteracting = isDraggingOrHovering || isTapPulsing
    val focusedIndex = when {
        isDraggingOrHovering -> indexAt(pointerAxis).coerceIn(0, items.lastIndex.coerceAtLeast(0))
        isTapPulsing -> tapPulseIndex
        else -> selectedIndex
    }

    val elasticSpring = remember {
        spring<Float>(
            dampingRatio = 0.48f,
            stiffness = 920f,
        )
    }

    val zoomProgress = items.mapIndexed { index, item ->
        val targetT = when {
            isDraggingOrHovering && distancePx > 0f -> {
                val dist = abs(pointerAxis - restingCenterFor(index))
                (1f - dist / distancePx).coerceIn(0f, 1f)
            }
            isTapPulsing && distancePx > 0f -> {
                if (index == tapPulseIndex) {
                    1f
                } else {
                    val dist = abs(index - tapPulseIndex) * (baseMainPx + gapPx)
                    (1f - dist / distancePx).coerceIn(0f, 1f)
                }
            }
            else -> 0f
        }
        animateFloatAsState(
            targetValue = targetT,
            animationSpec = elasticSpring,
            label = "dock_zoom_${item.id}",
        ).value.coerceIn(-0.08f, 1.25f)
    }

    // Same-frame live dimensions so active indicator & glass pill never lag behind
    val itemMainSizesPx = zoomProgress.map { t ->
        (baseMainPx + (maxMainPx - baseMainPx) * t)
            .coerceAtLeast(baseMainPx * 0.94f)
    }
    val liveContainerMainPx = if (items.isEmpty()) 0f else {
        itemMainSizesPx.sum() + gapPx * (items.size - 1)
    }
    val peakProgress = zoomProgress.maxOrNull() ?: 0f
    val innerCrossPx = (baseCrossPx + (maxCrossPx - baseCrossPx) * peakProgress)
        .coerceIn(baseCrossPx * 0.96f, maxCrossPx + with(density) { 4.dp.toPx() })
    val innerCrossDp = with(density) { innerCrossPx.toDp() }

    fun liveCenterFor(index: Int): Float {
        if (items.isEmpty()) return 0f
        var pos = 0f
        for (i in 0 until index.coerceAtMost(itemMainSizesPx.size)) {
            pos += itemMainSizesPx[i] + gapPx
        }
        return pos + (itemMainSizesPx.getOrNull(index) ?: baseMainPx) / 2f
    }

    val activeCenterTarget = liveCenterFor(focusedIndex)
    val animatedPillCenter by animateFloatAsState(
        targetValue = activeCenterTarget,
        animationSpec = elasticSpring,
        label = "dock_pill_pos",
    )
    val pillMainPx = (itemMainSizesPx.getOrNull(focusedIndex) ?: baseMainPx)
        .coerceAtMost(liveContainerMainPx.coerceAtLeast(baseMainPx * 0.94f))
    val animatedLensStrength by animateFloatAsState(
        targetValue = if (isInteracting) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 620f),
        label = "dock_lens_strength",
    )

    val pillShape = RoundedCornerShape(percent = 50)
    val glassTintColor = if (isDark) {
        Color(0xFF121211).copy(alpha = 0.28f)
    } else {
        Color.White.copy(alpha = 0.22f)
    }
    val fallbackBg = if (isDark) {
        Color(0xFF181816).copy(alpha = 0.80f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }
    val outerBorder = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.84f),
                Color.Black.copy(alpha = 0.10f),
            ),
        )
    }
    val activePillBg = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.075f)
    }
    val activePillBorder = if (isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.Black.copy(alpha = 0.07f)
    }

    val outerPaddingModifier = if (isVertical) {
        Modifier
            .navigationBarsPadding()
            .padding(start = 16.dp)
    } else {
        Modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    }

    Box(
        modifier = modifier.then(outerPaddingModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .pointerInput(items.size, padPx, isVertical) {
                    var dragged = false
                    var pressStartAxis = 0f
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            val rawAxis = if (change != null) {
                                if (isVertical) change.position.y else change.position.x
                            } else 0f
                            when (event.type) {
                                PointerEventType.Enter -> {
                                    if (change != null) {
                                        pointerAxis = rawAxis - padPx
                                    }
                                }
                                PointerEventType.Press -> {
                                    if (change != null) {
                                        dragged = false
                                        tapPulseIndex = -1
                                        pressStartAxis = rawAxis
                                        val localAxis = rawAxis - padPx
                                        pointerAxis = localAxis
                                        val idx = indexAt(localAxis)
                                        if (idx >= 0) lastHapticIndex = idx
                                    }
                                }
                                PointerEventType.Move -> {
                                    if (change != null) {
                                        if (abs(rawAxis - pressStartAxis) > viewConfiguration.touchSlop) {
                                            dragged = true
                                        }
                                        val localAxis = rawAxis - padPx
                                        pointerAxis = localAxis
                                        val idx = indexAt(localAxis)
                                        if (dragged && idx != lastHapticIndex && idx >= 0) {
                                            lastHapticIndex = idx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                PointerEventType.Release -> {
                                    if (dragged && change != null) {
                                        val idx = indexAt(rawAxis - padPx)
                                        if (idx in items.indices) {
                                            items[idx].onClick()
                                        }
                                        change.consume()
                                    } else if (change != null) {
                                        val idx = indexAt(rawAxis - padPx)
                                        if (idx in items.indices) {
                                            tapPulseIndex = idx
                                            tapPulseNonce++
                                        }
                                    }
                                    pointerAxis = Float.POSITIVE_INFINITY
                                    dragged = false
                                    lastHapticIndex = -1
                                }
                                PointerEventType.Exit -> {
                                    dragged = false
                                    lastHapticIndex = -1
                                    pointerAxis = Float.POSITIVE_INFINITY
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        ) {
            // Soft outer shadow
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .shadow(
                        elevation = if (isDark) 14.dp else 8.dp,
                        shape = pillShape,
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.12f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.26f else 0.10f),
                    ),
            )

            // Haze-blurred translucent glass backdrop with AGSL refraction (API 33+)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(pillShape)
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensShader != null) {
                            val clampedLens = (animatedPillCenter + padPx)
                                .coerceIn(padPx, (padPx + liveContainerMainPx).coerceAtLeast(padPx))
                            val effect = GlassLensShaderFactory.buildRenderEffect(
                                shader = lensShader,
                                width = size.width,
                                height = size.height,
                                lensCenterAxis = clampedLens,
                                lensStrength = animatedLensStrength,
                                isVertical = isVertical,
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
                                    blurRadius = 12.dp,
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

            // Crisp unwarped rim border
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(width = 1.dp, brush = outerBorder, shape = pillShape),
            )

            // Clipped concentric sliding active pill (impossible to escape the capsule)
            if (items.isNotEmpty() && liveContainerMainPx > 0f) {
                val pillMainDp = with(density) { pillMainPx.toDp() }.coerceAtLeast(baseMainDp * 0.94f)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(pillShape)
                        .padding(DOCK_PAD)
                        .clip(pillShape),
                ) {
                    val pillModifier = if (isVertical) {
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset {
                                val maxY = (liveContainerMainPx - pillMainPx).coerceAtLeast(0f)
                                val yPx = (animatedPillCenter - pillMainPx / 2f).coerceIn(0f, maxY).roundToInt()
                                IntOffset(x = 0, y = yPx)
                            }
                            .size(width = innerCrossDp, height = pillMainDp)
                    } else {
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset {
                                val maxX = (liveContainerMainPx - pillMainPx).coerceAtLeast(0f)
                                val xPx = (animatedPillCenter - pillMainPx / 2f).coerceIn(0f, maxX).roundToInt()
                                IntOffset(x = xPx, y = 0)
                            }
                            .size(width = pillMainDp, height = innerCrossDp)
                    }
                    Box(
                        modifier = pillModifier
                            .clip(pillShape)
                            .background(activePillBg)
                            .border(width = 0.75.dp, color = activePillBorder, shape = pillShape),
                    )
                }
            }

            // Tab items
            if (isVertical) {
                Column(
                    modifier = Modifier
                        .padding(DOCK_PAD)
                        .width(innerCrossDp)
                        .onSizeChanged { containerMainPx = it.height }
                        .selectableGroup(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(DOCK_GAP),
                ) {
                    items.forEachIndexed { index, item ->
                        val heightDp = with(density) { itemMainSizesPx[index].toDp() }
                        DockTabItem(
                            item = item,
                            progress = zoomProgress[index],
                            itemWidth = innerCrossDp,
                            itemHeight = heightDp,
                            minMainDp = baseMainDp * 0.94f,
                            highlighted = index == focusedIndex && isInteracting,
                            isVertical = true,
                            onClick = {
                                if (!item.selected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                item.onClick()
                            },
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .padding(DOCK_PAD)
                        .height(innerCrossDp)
                        .onSizeChanged { containerMainPx = it.width }
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DOCK_GAP),
                ) {
                    items.forEachIndexed { index, item ->
                        val widthDp = with(density) { itemMainSizesPx[index].toDp() }
                        DockTabItem(
                            item = item,
                            progress = zoomProgress[index],
                            itemWidth = widthDp,
                            itemHeight = innerCrossDp,
                            minMainDp = baseMainDp * 0.94f,
                            highlighted = index == focusedIndex && isInteracting,
                            isVertical = false,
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
}

@Composable
private fun DockTabItem(
    item: DockDestination,
    progress: Float,
    itemWidth: Dp,
    itemHeight: Dp,
    minMainDp: Dp,
    highlighted: Boolean,
    isVertical: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }

    val contentColor by animateColorAsState(
        targetValue = if (item.selected || highlighted) cs.onSurface else cs.onSurfaceVariant,
        animationSpec = tween(150),
        label = "dock_tab_color_${item.id}",
    )

    val clampedT = progress.coerceIn(0f, 1.25f)
    val iconSize = (BASE_ICON_SIZE + (MAX_ICON_SIZE - BASE_ICON_SIZE) * clampedT).coerceIn(19.dp, 32.dp)
    val labelSp = (11f + 1.2f * clampedT).coerceIn(10.5f, 12.6f)
    val labelSize = labelSp.sp

    val sizingModifier = if (isVertical) {
        Modifier
            .width(itemWidth)
            .height(itemHeight.coerceAtLeast(minMainDp))
    } else {
        Modifier
            .width(itemWidth.coerceAtLeast(minMainDp))
            .height(itemHeight)
    }

    Column(
        modifier = sizingModifier
            .clip(RoundedCornerShape(percent = 50))
            .selectable(
                selected = item.selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .testTag("nav_${item.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(iconSize),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.label,
            fontSize = labelSize,
            lineHeight = (labelSp * 1.2f).sp,
            fontWeight = if (item.selected || highlighted) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}
