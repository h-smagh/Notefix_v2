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

data class DockDestination(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

// Concentric pill proportions:
// Resting: item 72x52 (r=26), uniform 6dp padding -> outer 236x64 (r=32 = 26+6).
// Peak zoom: item 98x60 (r=30), uniform 6dp padding -> outer ~286x72 (r=36 = 30+6).
private val DEFAULT_DISTANCE = 140.dp
private val DOCK_PAD = 6.dp
private val DOCK_GAP = 4.dp
private val BASE_ITEM_WIDTH = 72.dp
private val MAX_ITEM_WIDTH = 98.dp
private val BASE_ITEM_HEIGHT = 52.dp
private val MAX_ITEM_HEIGHT = 60.dp
private val BASE_ICON_SIZE = 21.dp
private val MAX_ICON_SIZE = 30.dp

/**
 * Subtle AGSL glass shader adding gentle bevel refraction and optical lens magnification
 * to the Haze-blurred backdrop pixels on Android 13+ (API 33+).
 */
private const val MINIMAL_GLASS_LENS_AGSL = """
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

    float ax = abs(centered.x);
    float edgeX = ax * ax * ax;
    float edgeY = centered.y * centered.y;
    float2 bevelShift = float2(
        centered.x * edgeX * 0.036,
        centered.y * (edgeY * 0.075 + edgeX * 0.018)
    );

    float2 lensPos = float2(clamp(lensCenterX / size.x, 0.0, 1.0), 0.5);
    float2 aspect = float2(size.x / size.y, 1.0);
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

    float rim = smoothstep(0.66, 1.0, abs(centered.y)) * 0.048;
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
 * Minimal concentric liquid-glass floating dock with inline labels (`Home`, `Notes`, `Settings`)
 * and unified elastic Magic UI magnification:
 * - Linear distance falloff `[-distance, 0, distance] -> [0, 1, 0]` (`distance = 140dp`)
 * - All layers (outer glass pill, Haze blur, AGSL refraction, rim border, active pill, and tabs)
 *   expand and rebound together smoothly with zero clipping or protruding bumps
 * - Uniform 6dp padding gives concentric inner/outer stadium curves at both rest and peak zoom
 * - Zero floating tooltips; brief tap pulse makes single taps visibly animate on touchscreens
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    distance: Dp = DEFAULT_DISTANCE,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val padPx = with(density) { DOCK_PAD.toPx() }
    val baseItemWidthPx = with(density) { BASE_ITEM_WIDTH.toPx() }
    val maxItemWidthPx = with(density) { MAX_ITEM_WIDTH.toPx() }
    val baseItemHeightPx = with(density) { BASE_ITEM_HEIGHT.toPx() }
    val maxItemHeightPx = with(density) { MAX_ITEM_HEIGHT.toPx() }
    val gapPx = with(density) { DOCK_GAP.toPx() }
    val distancePx = with(density) { distance.toPx() }

    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)

    var pointerX by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var rowWidthPx by remember { mutableIntStateOf(0) }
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

    fun indexAt(localX: Float): Int {
        if (items.isEmpty() || rowWidthPx <= 0) return -1
        val ratio = (localX.coerceIn(0f, rowWidthPx.toFloat()) / rowWidthPx.toFloat())
        return (ratio * items.size).toInt().coerceIn(0, items.lastIndex)
    }

    fun restingCenterFor(index: Int): Float {
        if (items.isEmpty()) return 0f
        if (rowWidthPx > 0) {
            return (index + 0.5f) * (rowWidthPx.toFloat() / items.size.toFloat())
        }
        return index * (baseItemWidthPx + gapPx) + baseItemWidthPx / 2f
    }

    val isDraggingOrHovering = pointerX.isFinite()
    val isTapPulsing = !isDraggingOrHovering && tapPulseIndex in items.indices
    val isInteracting = isDraggingOrHovering || isTapPulsing
    val focusedIndex = when {
        isDraggingOrHovering -> indexAt(pointerX).coerceIn(0, items.lastIndex.coerceAtLeast(0))
        isTapPulsing -> tapPulseIndex
        else -> selectedIndex
    }

    // Lively elastic spring matching the snappy feel of Magic UI { mass: 0.1, stiffness: 150, damping: 12 }
    // with perceptible rebound on touch drag and release.
    val elasticSpring = remember {
        spring<Float>(
            dampingRatio = 0.48f,
            stiffness = 920f,
        )
    }

    // Per-item normalized magnification progress t in [0..1] (with slight elastic overshoot allowed)
    val zoomProgress = items.mapIndexed { index, item ->
        val targetT = when {
            isDraggingOrHovering && distancePx > 0f -> {
                val dist = abs(pointerX - restingCenterFor(index))
                (1f - dist / distancePx).coerceIn(0f, 1f)
            }
            isTapPulsing && distancePx > 0f -> {
                if (index == tapPulseIndex) {
                    1f
                } else {
                    val dist = abs(index - tapPulseIndex) * (baseItemWidthPx + gapPx)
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

    // Shared animated layout dimensions computed in the same frame (zero 1-frame lag!)
    val itemWidthsPx = zoomProgress.map { t ->
        (baseItemWidthPx + (maxItemWidthPx - baseItemWidthPx) * t)
            .coerceAtLeast(baseItemWidthPx * 0.94f)
    }
    val liveRowWidthPx = if (items.isEmpty()) 0f else {
        itemWidthsPx.sum() + gapPx * (items.size - 1)
    }
    val peakProgress = zoomProgress.maxOrNull() ?: 0f
    val rowInnerHeightPx = (baseItemHeightPx + (maxItemHeightPx - baseItemHeightPx) * peakProgress)
        .coerceIn(baseItemHeightPx * 0.96f, maxItemHeightPx + with(density) { 4.dp.toPx() })
    val rowInnerHeightDp = with(density) { rowInnerHeightPx.toDp() }

    fun liveCenterFor(index: Int): Float {
        if (items.isEmpty()) return 0f
        var x = 0f
        for (i in 0 until index.coerceAtMost(itemWidthsPx.size)) {
            x += itemWidthsPx[i] + gapPx
        }
        return x + (itemWidthsPx.getOrNull(index) ?: baseItemWidthPx) / 2f
    }

    val activeCenterTargetX = liveCenterFor(focusedIndex)
    val animatedPillCenterX by animateFloatAsState(
        targetValue = activeCenterTargetX,
        animationSpec = elasticSpring,
        label = "dock_pill_x",
    )
    val pillWidthPx = (itemWidthsPx.getOrNull(focusedIndex) ?: baseItemWidthPx)
        .coerceAtMost(liveRowWidthPx.coerceAtLeast(baseItemWidthPx * 0.94f))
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

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .pointerInput(items.size, padPx) {
                    var dragged = false
                    var pressStartX = 0f
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            when (event.type) {
                                PointerEventType.Enter -> {
                                    if (change != null) {
                                        pointerX = change.position.x - padPx
                                    }
                                }
                                PointerEventType.Press -> {
                                    if (change != null) {
                                        dragged = false
                                        tapPulseIndex = -1
                                        pressStartX = change.position.x
                                        val localX = change.position.x - padPx
                                        pointerX = localX
                                        val idx = indexAt(localX)
                                        if (idx >= 0) lastHapticIndex = idx
                                    }
                                }
                                PointerEventType.Move -> {
                                    if (change != null) {
                                        if (abs(change.position.x - pressStartX) > viewConfiguration.touchSlop) {
                                            dragged = true
                                        }
                                        val localX = change.position.x - padPx
                                        pointerX = localX
                                        val idx = indexAt(localX)
                                        if (dragged && idx != lastHapticIndex && idx >= 0) {
                                            lastHapticIndex = idx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                PointerEventType.Release -> {
                                    if (dragged && change != null) {
                                        val idx = indexAt(change.position.x - padPx)
                                        if (idx in items.indices) {
                                            items[idx].onClick()
                                        }
                                        change.consume()
                                    } else if (change != null) {
                                        val idx = indexAt(change.position.x - padPx)
                                        if (idx in items.indices) {
                                            tapPulseIndex = idx
                                            tapPulseNonce++
                                        }
                                    }
                                    pointerX = Float.POSITIVE_INFINITY
                                    dragged = false
                                    lastHapticIndex = -1
                                }
                                PointerEventType.Exit -> {
                                    dragged = false
                                    lastHapticIndex = -1
                                    pointerX = Float.POSITIVE_INFINITY
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        ) {
            // Soft outer elevation shadow (matches live expanding capsule size)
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

            // Haze-blurred translucent glass backdrop with optical AGSL refraction (API 33+)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(pillShape)
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensShader != null) {
                            val clampedLensX = (animatedPillCenterX + padPx)
                                .coerceIn(padPx, (padPx + liveRowWidthPx).coerceAtLeast(padPx))
                            val effect = GlassLensShaderFactory.buildRenderEffect(
                                shader = lensShader,
                                width = size.width,
                                height = size.height,
                                lensCenterX = clampedLensX,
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

            // Crisp unwarped glass rim border
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(width = 1.dp, brush = outerBorder, shape = pillShape),
            )

            // Concentric sliding active pill physically clipped to inner dock bounds so it can
            // never escape the outer glass capsule during hover, S Pen, drag, or spring overshoot.
            if (items.isNotEmpty() && liveRowWidthPx > 0f) {
                val pillW = with(density) { pillWidthPx.toDp() }.coerceAtLeast(BASE_ITEM_WIDTH * 0.94f)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(pillShape)
                        .padding(DOCK_PAD)
                        .clip(pillShape),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset {
                                val maxX = (liveRowWidthPx - pillWidthPx).coerceAtLeast(0f)
                                val xPx = (animatedPillCenterX - pillWidthPx / 2f)
                                    .coerceIn(0f, maxX)
                                    .roundToInt()
                                IntOffset(x = xPx, y = 0)
                            }
                            .size(width = pillW, height = rowInnerHeightDp)
                            .clip(pillShape)
                            .background(activePillBg)
                            .border(width = 0.75.dp, color = activePillBorder, shape = pillShape),
                    )
                }
            }

            // Tab items: uniform 6dp padding around live-height row keeps every layer concentric
            Row(
                modifier = Modifier
                    .padding(DOCK_PAD)
                    .height(rowInnerHeightDp)
                    .onSizeChanged { rowWidthPx = it.width }
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DOCK_GAP),
            ) {
                items.forEachIndexed { index, item ->
                    val widthDp = with(density) { itemWidthsPx[index].toDp() }
                    DockTabItem(
                        item = item,
                        progress = zoomProgress[index],
                        itemWidth = widthDp,
                        itemHeight = rowInnerHeightDp,
                        highlighted = index == focusedIndex && isInteracting,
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
private fun DockTabItem(
    item: DockDestination,
    progress: Float,
    itemWidth: Dp,
    itemHeight: Dp,
    highlighted: Boolean,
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

    Column(
        modifier = Modifier
            .width(itemWidth.coerceAtLeast(BASE_ITEM_WIDTH * 0.94f))
            .height(itemHeight)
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
