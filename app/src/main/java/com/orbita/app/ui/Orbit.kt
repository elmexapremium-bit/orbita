package com.orbita.app.ui

import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.orbita.app.data.Network
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val OrbSize = 58.dp
private val BubbleSize = 56.dp
private val ItemWidth = 84.dp

/**
 * El orbe flotante y su rueda. Cerrado: un orbe que se puede arrastrar a cualquier borde.
 * Abierto: el orbe vuela al centro y las redes salen girando a su alrededor.
 */
@Composable
fun OrbitLayer(
    networks: List<Network>,
    currentId: String,
    icons: Map<String, ImageBitmap>,
    loading: Int,
    open: Boolean,
    orbRight: Boolean,
    orbY: Float,
    onOpenChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    onReload: () -> Unit,
    onHome: () -> Unit,
    onSettings: () -> Unit,
    onOrbMoved: (right: Boolean, y: Float) -> Unit,
) {
    val t by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = tween(460, easing = FastOutSlowInEasing),
        label = "rueda",
    )
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val current = networks.firstOrNull { it.id == currentId }

    // Fondo oscuro mientras la rueda está abierta (tocarlo la cierra).
    if (t > 0.001f) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = t }
                .background(Brush.radialGradient(listOf(Color(0xE6140F33), Color(0xF20C0B1D))))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    onOpenChange(false)
                },
        )
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        with(density) {
            val orb = OrbSize.toPx()
            val bubble = BubbleSize.toPx()
            val margin = 14.dp.toPx()
            val label = 22.dp.toPx()

            // Dónde descansa el orbe (esquina superior izquierda).
            var drag by remember { mutableStateOf<Offset?>(null) }
            val dockX = if (orbRight) w - orb - margin else margin
            val dockY = (orbY * (h - orb)).coerceIn(margin, h - orb - margin)
            val rest = drag ?: Offset(dockX, dockY)

            // Centro y radio de la rueda: lo más cerca posible del orbe sin salirse de la pantalla.
            val radius = min(124.dp.toPx(), min(w, h - label) / 2f - bubble / 2f - margin)
            val reach = radius + bubble / 2f + margin
            val center = Offset(
                (rest.x + orb / 2).coerceIn(reach, w - reach),
                (rest.y + orb / 2).coerceIn(reach, h - reach - label),
            )

            // Órbita punteada.
            if (t > 0.001f) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Space.Violet.copy(alpha = 0.35f * t),
                        radius = radius * t,
                        center = center,
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 10f))),
                    )
                    drawCircle(
                        color = Space.Coral.copy(alpha = 0.10f * t),
                        radius = (radius - bubble * 0.9f).coerceAtLeast(0f) * t,
                        center = center,
                        style = Stroke(1.dp.toPx()),
                    )
                }
            }

            // Redes + ajustes repartidas en el círculo, saliendo una tras otra.
            val count = networks.size + 1
            val stagger = 0.06f
            val span = (1f - stagger * (count - 1)).coerceAtLeast(0.3f)
            for (i in 0 until count) {
                val local = ((t - i * stagger) / span).coerceIn(0f, 1f)
                if (local <= 0f) continue
                val e = EaseOutBack.transform(local)
                val angle = (-PI / 2 + i * 2 * PI / count + (1 - local) * 0.9).toFloat()
                val p = Offset(center.x + cos(angle) * radius * e, center.y + sin(angle) * radius * e)
                val itemW = ItemWidth.toPx()
                Box(
                    Modifier
                        .offset { IntOffset((p.x - itemW / 2).roundToInt(), (p.y - bubble / 2).roundToInt()) }
                        .width(ItemWidth)
                        .graphicsLayer {
                            alpha = local
                            scaleX = 0.4f + 0.6f * e
                            scaleY = 0.4f + 0.6f * e
                        },
                ) {
                    if (i < networks.size) {
                        val n = networks[i]
                        RingItem(
                            title = n.name,
                            active = n.id == currentId,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(n.id)
                                onOpenChange(false)
                            },
                        ) { NetBadge(n, icons[n.id], BubbleSize) }
                    } else {
                        RingItem(title = "Ajustes", active = false, onClick = {
                            onOpenChange(false)
                            onSettings()
                        }) {
                            Box(
                                Modifier.size(BubbleSize).clip(CircleShape).background(Space.PanelHi),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Tune, null, tint = Space.Star) }
                        }
                    }
                }
            }

            // Pista bajo la rueda.
            if (t > 0.5f) {
                Text(
                    "Mantén el orbe: recargar · abierto: ir al inicio",
                    color = Space.Dim,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                        .alpha((t - 0.5f) * 2f),
                )
            }

            // El orbe.
            val orbPos = Offset(
                lerp(rest.x, center.x - orb / 2, t),
                lerp(rest.y, center.y - orb / 2, t),
            )
            val openNow by rememberUpdatedState(open)
            val restNow by rememberUpdatedState(rest)
            val toggle by rememberUpdatedState(onOpenChange)
            val reload by rememberUpdatedState(onReload)
            val home by rememberUpdatedState(onHome)
            val moved by rememberUpdatedState(onOrbMoved)
            Box(
                Modifier
                    .offset { IntOffset(orbPos.x.roundToInt(), orbPos.y.roundToInt()) }
                    .size(OrbSize)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { toggle(!openNow) },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (openNow) {
                                    home()
                                    toggle(false)
                                } else {
                                    reload()
                                }
                            },
                        )
                    }
                    .pointerInput(w, h) {
                        detectDragGestures(
                            onDragStart = { if (!openNow) drag = restNow },
                            onDrag = { change, amount ->
                                val d = drag ?: return@detectDragGestures
                                change.consume()
                                drag = Offset(
                                    (d.x + amount.x).coerceIn(0f, w - orb),
                                    (d.y + amount.y).coerceIn(0f, h - orb),
                                )
                            },
                            onDragEnd = {
                                drag?.let { moved(it.x + orb / 2 > w / 2, it.y / (h - orb)) }
                                drag = null
                            },
                            onDragCancel = { drag = null },
                        )
                    },
            ) {
                Orb(current, current?.let { icons[it.id] }, loading, t)
            }
        }
    }
}

@Composable
private fun RingItem(title: String, active: Boolean, onClick: () -> Unit, badge: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(ItemWidth)) {
        Box(
            Modifier
                .size(BubbleSize)
                .shadow(if (active) 14.dp else 6.dp, CircleShape, ambientColor = Space.Violet, spotColor = Space.Violet)
                .then(if (active) Modifier.border(2.5.dp, Space.Amber, CircleShape) else Modifier)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        ) { badge() }
        Spacer(Modifier.height(5.dp))
        Text(
            title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                color = if (active) Space.Amber else Space.Star,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                shadow = Shadow(Color.Black, Offset(0f, 2f), 6f),
            ),
        )
    }
}

/** Insignia de una red: su favicon real (si ya se abrió alguna vez) o sus iniciales en su color. */
@Composable
fun NetBadge(net: Network, icon: ImageBitmap?, size: androidx.compose.ui.unit.Dp) {
    val base = Color(net.color)
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(base.copy(alpha = 1f), lerpColor(base, Color.Black, 0.35f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .size(size * 0.54f)
                    .clip(RoundedCornerShape(size * 0.16f))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Image(icon, net.name, Modifier.size(size * 0.42f))
            }
        } else {
            Text(
                net.mono,
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.34f).sp,
            )
        }
    }
}

@Composable
private fun Orb(current: Network?, icon: ImageBitmap?, loading: Int, t: Float) {
    val spin = rememberInfiniteTransition(label = "satelite")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (loading in 1..99) 900 else 5200, easing = LinearEasing), RepeatMode.Restart),
        label = "giro",
    )
    Box(
        Modifier
            .size(OrbSize)
            .shadow(16.dp, CircleShape, ambientColor = Space.Coral, spotColor = Space.Violet)
            .clip(CircleShape)
            .background(Space.orb)
            .drawBehind {
                // Anillo de progreso + satélite girando.
                val r = size.minDimension / 2 - 4.dp.toPx()
                if (loading in 1..99) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.85f),
                        startAngle = -90f,
                        sweepAngle = 360f * loading / 100f,
                        useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = Stroke(2.5.dp.toPx()),
                    )
                }
                val a = Math.toRadians(angle.toDouble())
                drawCircle(
                    Space.Amber,
                    radius = 3.dp.toPx(),
                    center = Offset(center.x + cos(a).toFloat() * r, center.y + sin(a).toFloat() * r),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // Cerrado muestra la red actual; abierto, una X.
        Box(Modifier.graphicsLayer { alpha = 1f - t; rotationZ = -90f * t }) {
            if (current != null) NetBadge(current, icon, 34.dp)
        }
        Icon(
            Icons.Rounded.Close,
            "Cerrar",
            tint = Color.White,
            modifier = Modifier.graphicsLayer { alpha = t; rotationZ = 90f * (1 - t) },
        )
    }
}

private fun lerpColor(a: Color, b: Color, f: Float) = Color(
    red = a.red + (b.red - a.red) * f,
    green = a.green + (b.green - a.green) * f,
    blue = a.blue + (b.blue - a.blue) * f,
    alpha = 1f,
)
