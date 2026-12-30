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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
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

private val DOCK_HEIGHT = 60.dp
private val DOCK_PAD_H = 6.dp
private val DOCK_PAD_V = 5.dp
private val DOCK_GAP = 4.dp
private val DOCK_ITEM_WIDTH = 76.dp
private val DOCK_ITEM_HEIGHT = 50.dp

/**
 * Subtle AGSL glass shader adding gentle bevel refraction and soft lens sheen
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
        centered.x * edgeX * 0.030,
        centered.y * (edgeY * 0.065 + edgeX * 0.015)
    );

    float2 lensPos = float2(clamp(lensCenterX / size.x, 0.0, 1.0), 0.5);
    float2 aspect = float2(size.x / size.y, 1.0);
    float2 toLens = (uv - lensPos) * aspect;
    float dist = length(toLens);
    float lensFactor = smoothstep(0.65, 0.0, dist);
    float magAmount = mix(0.05, 0.14, clamp(lensStrength, 0.0, 1.0));
    float2 lensShift = (toLens / aspect) * (lensFactor * lensFactor * magAmount);

    float2 sampleCoord = clamp(
        coord - (bevelShift * size) - (lensShift * size),
        float2(0.0),
        size - float2(1.0)
    );
    half4 col = content.eval(sampleCoord);

    float rim = smoothstep(0.68, 1.0, abs(centered.y)) * 0.04;
    float spec = lensFactor * 0.03 * (0.4 + 0.6 * clamp(lensStrength, 0.0, 1.0));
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
 * Minimal liquid-glass floating dock with inline icon + text labels (`Home`, `Notes`, `Settings`):
 * - Clean translucent capsule with Haze backdrop blur and subtle AGSL refraction (API 33+)
 * - Smooth sliding active pill behind the selected/scrubbed item
 * - Restrained scale lift on hover/press/drag with zero floating tooltip labels
 */
@Composable
fun FloatingDock(
    items: List<DockDestination>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val padHPx = with(density) { DOCK_PAD_H.toPx() }
    val itemWidthPx = with(density) { DOCK_ITEM_WIDTH.toPx() }
    val gapPx = with(density) { DOCK_GAP.toPx() }

    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)

    var pointerX by remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var rowWidthPx by remember { mutableIntStateOf(0) }
    var lastHapticIndex by remember { mutableIntStateOf(-1) }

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

    fun centerFor(index: Int): Float =
        index * (itemWidthPx + gapPx) + itemWidthPx / 2f

    val isInteracting = pointerX.isFinite()
    val focusedIndex = if (isInteracting) indexAt(pointerX) else selectedIndex

    val targetLensX = if (isInteracting) {
        pointerX.coerceIn(itemWidthPx / 2f, max(rowWidthPx.toFloat() - itemWidthPx / 2f, itemWidthPx / 2f))
    } else {
        centerFor(selectedIndex)
    }

    val animatedLensX by animateFloatAsState(
        targetValue = targetLensX,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "dock_pill_x",
    )
    val animatedLensStrength by animateFloatAsState(
        targetValue = if (isInteracting) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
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
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.82f),
                Color.Black.copy(alpha = 0.10f),
            ),
        )
    }
    val activePillBg = if (isDark) {
        Color.White.copy(alpha = 0.13f)
    } else {
        Color.Black.copy(alpha = 0.07f)
    }
    val activePillBorder = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.06f)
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
                .pointerInput(items.size, padHPx) {
                    var dragged = false
                    var pressStartX = 0f
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull()
                            when (event.type) {
                                PointerEventType.Enter, PointerEventType.Press -> {
                                    if (change != null) {
                                        if (event.type == PointerEventType.Press) {
                                            dragged = false
                                            pressStartX = change.position.x
                                        }
                                        val localX = change.position.x - padHPx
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
                                        val localX = change.position.x - padHPx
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
                                        val idx = indexAt(change.position.x - padHPx)
                                        if (idx in items.indices) {
                                            items[idx].onClick()
                                        }
                                        change.consume()
                                    }
                                    dragged = false
                                    lastHapticIndex = -1
                                    pointerX = Float.POSITIVE_INFINITY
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
            // Soft outer elevation shadow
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

            // Blurred translucent glass backdrop with subtle AGSL refraction (API 33+)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(pillShape)
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensShader != null) {
                            val effect = GlassLensShaderFactory.buildRenderEffect(
                                shader = lensShader,
                                width = size.width,
                                height = size.height,
                                lensCenterX = animatedLensX + padHPx,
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

            // Sliding minimal pill indicator behind the selected or scrubbed tab
            if (rowWidthPx > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            val xPx = (padHPx + animatedLensX - itemWidthPx / 2f).roundToInt()
                            IntOffset(x = xPx, y = 0)
                        }
                        .size(width = DOCK_ITEM_WIDTH, height = DOCK_ITEM_HEIGHT)
                        .clip(pillShape)
                        .background(activePillBg)
                        .border(width = 0.75.dp, color = activePillBorder, shape = pillShape),
                )
            }

            // Tab items (icon + concise inline text label, no floating tooltip)
            Row(
                modifier = Modifier
                    .height(DOCK_HEIGHT)
                    .padding(horizontal = DOCK_PAD_H, vertical = DOCK_PAD_V)
                    .onSizeChanged { rowWidthPx = it.width }
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DOCK_GAP),
            ) {
                items.forEachIndexed { index, item ->
                    DockTabItem(
                        item = item,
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

    val scale by animateFloatAsState(
        targetValue = if (highlighted) 1.10f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "dock_tab_scale_${item.id}",
    )

    Column(
        modifier = Modifier
            .size(width = DOCK_ITEM_WIDTH, height = DOCK_ITEM_HEIGHT)
            .clip(RoundedCornerShape(percent = 50))
            .selectable(
                selected = item.selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("nav_${item.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = item.label,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}
