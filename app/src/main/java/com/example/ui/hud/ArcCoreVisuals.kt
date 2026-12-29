package com.example.ui.hud

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object HudColors {
    val DeepBgTop = Color(0xFF061526)
    val DeepBgMid = Color(0xFF0B243D)
    val DeepBgBottom = Color(0xFF051120)
    val CardBg = Color(0xE60B2238)
    val CardBgTop = Color(0xF0123352)
    val CardGoldBg = Color(0xE633260F)
    val CardGoldTop = Color(0xF04A3612)
    val Cyan = Color(0xFF20F0FF)
    val CyanSoft = Color(0xFF7CEEFF)
    val CyanBorder = Color(0xE620E8FF)
    val Gold = Color(0xFFFFCF56)
    val GoldBorder = Color(0xF2FFCA45)
    val Green = Color(0xFF34F5A8)
    val Danger = Color(0xFFFF5E6C)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFFB4D8EB)
}

val HudChamferShape = CutCornerShape(topStart = 11.dp, topEnd = 11.dp, bottomStart = 11.dp, bottomEnd = 11.dp)
val HudSmallChamfer = CutCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)

/**
 * Tactile 3D Glowing Beveled Button with thick neon rim, glossy vertical highlight, and recessed 3D shadow lip.
 */
@Composable
fun Hud3DSurface(
    modifier: Modifier = Modifier,
    shape: Shape = HudSmallChamfer,
    gold: Boolean = false,
    borderWidth: Dp = 2.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val rimColor = if (gold) HudColors.GoldBorder else HudColors.CyanBorder
    val baseShadow = if (gold) Color(0xFF1A1204) else Color(0xFF020B14)
    val faceBrush = if (gold) {
        Brush.verticalGradient(listOf(HudColors.CardGoldTop, HudColors.CardGoldBg, Color(0xE61F1707)))
    } else {
        Brush.verticalGradient(listOf(HudColors.CardBgTop, HudColors.CardBg, Color(0xE6061524)))
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = if (gold) HudColors.Gold else HudColors.Cyan,
                spotColor = if (gold) HudColors.Gold else HudColors.Cyan
            )
            .clip(shape)
            .background(baseShadow)
            .padding(bottom = 3.dp) // 3D tactile bottom depth lip
            .clip(shape)
            .background(faceBrush)
            .border(width = borderWidth, color = rimColor, shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * 60fps Animated Futuristic Arc-Core Ring surrounding the User's Uploaded MANTU LAUNCHER Logo
 * (Triangle removed and replaced with R.drawable.mantu_logo as requested).
 */
@Composable
fun ArcReactorCoreCanvas(
    activePulse: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "arc_core")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (activePulse) 4000 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rot"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (activePulse) 2800 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rot"
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (activePulse) 600 else 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.45f
            val r = minOf(size.width, size.height) * 0.42f

            // High-intensity luminous radial cyan-gold backlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HudColors.Cyan.copy(alpha = 0.55f * glowPulse),
                        HudColors.Gold.copy(alpha = 0.22f * glowPulse),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.45f
                ),
                radius = r * 1.45f,
                center = Offset(cx, cy)
            )

            // Outer glowing orbital halo
            drawOval(
                color = HudColors.Cyan.copy(alpha = 0.55f),
                topLeft = Offset(cx - r * 1.24f, cy - r * 0.34f),
                size = Size(r * 2.48f, r * 0.68f),
                style = Stroke(width = 2.4f)
            )

            // Outer segmented gold & cyan mechanical ring (thicker & brighter)
            rotate(degrees = outerAngle, pivot = Offset(cx, cy)) {
                val segments = 24
                val sweep = 360f / segments
                for (i in 0 until segments) {
                    val segColor = when {
                        i % 4 == 0 -> HudColors.Gold
                        i % 2 == 0 -> HudColors.Cyan
                        else -> Color(0xFF287FA0)
                    }
                    drawArc(
                        color = segColor,
                        startAngle = i * sweep + 2f,
                        sweepAngle = sweep - 4f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 9.5f, cap = StrokeCap.Butt)
                    )
                }
            }

            // Inner counter-rotating precision tick ring
            rotate(degrees = innerAngle, pivot = Offset(cx, cy)) {
                val innerR = r * 0.82f
                drawCircle(
                    color = HudColors.Cyan.copy(alpha = 0.8f),
                    radius = innerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.8f)
                )
                for (i in 0 until 8) {
                    val a = (i * 45.0) * PI / 180.0
                    val p1 = Offset(cx + (innerR * 0.88f * cos(a)).toFloat(), cy + (innerR * 0.88f * sin(a)).toFloat())
                    val p2 = Offset(cx + (innerR * 1.06f * cos(a)).toFloat(), cy + (innerR * 1.06f * sin(a)).toFloat())
                    drawLine(
                        color = if (i % 2 == 0) HudColors.Gold else HudColors.Cyan,
                        start = p1,
                        end = p2,
                        strokeWidth = 3.6f
                    )
                }
            }

            // Holographic concentric base projection rings
            val baseY = size.height * 0.91f
            val baseW = size.width * 0.78f
            val baseH = size.height * 0.11f
            drawOval(
                color = HudColors.Cyan.copy(alpha = 0.88f),
                topLeft = Offset(cx - baseW / 2f, baseY - baseH / 2f),
                size = Size(baseW, baseH),
                style = Stroke(width = 3.0f)
            )
            drawOval(
                color = HudColors.Gold.copy(alpha = 0.80f),
                topLeft = Offset(cx - baseW * 0.38f, baseY - baseH * 0.34f),
                size = Size(baseW * 0.76f, baseH * 0.68f),
                style = Stroke(width = 2.5f)
            )
        }

        // User's Uploaded Mantu Launcher Logo centered inside the glowing rotating rings!
        Box(
            modifier = Modifier
                .padding(bottom = 18.dp)
                .size(76.dp)
                .shadow(14.dp, CircleShape, ambientColor = HudColors.Cyan, spotColor = HudColors.Gold)
                .clip(CircleShape)
                .background(Color(0xFF1A2236))
                .border(
                    width = 2.6.dp,
                    brush = Brush.sweepGradient(listOf(HudColors.Cyan, HudColors.Gold, HudColors.Cyan)),
                    shape = CircleShape
                )
                .padding(3.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.mantu_logo),
                contentDescription = "Mantu Launcher Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * 3D Holographic Rotating Wireframe Globe with Gold City Beacons.
 */
@Composable
fun WireframeGlobeCanvas(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "globe")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "globe_phase"
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height * 0.44f
        val r = minOf(size.width, size.height) * 0.37f

        drawCircle(
            brush = Brush.radialGradient(
                listOf(HudColors.Cyan.copy(alpha = 0.38f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.3f
            ),
            radius = r * 1.3f,
            center = Offset(cx, cy)
        )

        drawCircle(
            color = HudColors.Cyan,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f)
        )

        for (lat in listOf(-0.6f, -0.3f, 0f, 0.3f, 0.6f)) {
            val y = cy + r * lat
            val halfW = r * kotlin.math.sqrt((1f - lat * lat).coerceAtLeast(0.05f))
            drawOval(
                color = HudColors.Cyan.copy(alpha = if (lat == 0f) 0.72f else 0.42f),
                topLeft = Offset(cx - halfW, y - halfW * 0.18f),
                size = Size(halfW * 2f, halfW * 0.36f),
                style = Stroke(width = 1.5f)
            )
        }

        for (m in 0 until 4) {
            val angle = (phase + m * 0.25f) * PI.toFloat()
            val rx = abs(cos(angle)) * r
            drawOval(
                color = HudColors.Cyan.copy(alpha = 0.48f),
                topLeft = Offset(cx - rx, cy - r),
                size = Size(rx * 2f, r * 2f),
                style = Stroke(width = 1.5f)
            )
        }

        val beacons = listOf(
            Pair(0.15f, -0.22f),
            Pair(0.45f, 0.08f),
            Pair(0.75f, -0.10f),
            Pair(0.32f, 0.30f),
            Pair(0.62f, -0.34f)
        )
        beacons.forEach { (lonOffset, latFrac) ->
            val a = (phase + lonOffset) * 2f * PI.toFloat()
            val x = cx + cos(a) * r * 0.75f
            val y = cy + latFrac * r
            if (sin(a) >= -0.2f) {
                drawCircle(color = HudColors.Gold, radius = 3.8f, center = Offset(x, y))
                drawCircle(color = HudColors.Gold.copy(alpha = 0.42f), radius = 7.5f, center = Offset(x, y))
            }
        }

        val baseY = size.height * 0.90f
        drawOval(
            color = HudColors.Cyan.copy(alpha = 0.82f),
            topLeft = Offset(cx - r * 0.80f, baseY - r * 0.14f),
            size = Size(r * 1.60f, r * 0.28f),
            style = Stroke(width = 2.4f)
        )
    }
}

/**
 * Animated Glowing Cyan Voice Equalizer Bars.
 */
@Composable
fun VoiceWaveformCanvas(
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(if (active) 700 else 2000, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "wave_t"
    )

    Canvas(modifier = modifier) {
        val barCount = 13
        val spacing = size.width / (barCount + 1)
        val midY = size.height / 2f
        for (i in 0 until barCount) {
            val norm = 1f - abs(i - barCount / 2f) / (barCount / 2f)
            val amp = if (active) {
                (0.35f + 0.65f * abs(sin(t + i * 0.7f))) * (0.45f + 0.55f * norm)
            } else {
                (0.28f + 0.38f * abs(sin(t + i * 0.55f))) * (0.4f + 0.6f * norm)
            }
            val barH = (size.height * amp).coerceAtLeast(7f)
            val x = spacing * (i + 1)
            drawLine(
                color = if (active && i % 3 == 0) HudColors.Gold else HudColors.Cyan,
                start = Offset(x, midY - barH / 2f),
                end = Offset(x, midY + barH / 2f),
                strokeWidth = 4.6f,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Glowing Synaptic Neural Core Brain Illustration.
 */
@Composable
fun NeuralBrainCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val brainPath = Path().apply {
            moveTo(w * 0.16f, h * 0.56f)
            cubicTo(w * 0.08f, h * 0.28f, w * 0.34f, h * 0.08f, w * 0.56f, h * 0.14f)
            cubicTo(w * 0.84f, h * 0.12f, w * 0.96f, h * 0.42f, w * 0.84f, h * 0.68f)
            cubicTo(w * 0.74f, h * 0.86f, w * 0.52f, h * 0.88f, w * 0.38f, h * 0.78f)
            cubicTo(w * 0.24f, h * 0.78f, w * 0.18f, h * 0.68f, w * 0.16f, h * 0.56f)
            close()
        }
        drawPath(
            path = brainPath,
            brush = Brush.radialGradient(
                listOf(HudColors.Cyan.copy(alpha = 0.55f), Color(0x330088B8)),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.58f
            )
        )
        drawPath(
            path = brainPath,
            color = HudColors.Cyan,
            style = Stroke(width = 3.0f)
        )
        val nodes = listOf(
            Offset(w * 0.30f, h * 0.42f),
            Offset(w * 0.50f, h * 0.30f),
            Offset(w * 0.70f, h * 0.40f),
            Offset(w * 0.44f, h * 0.60f),
            Offset(w * 0.66f, h * 0.64f)
        )
        val links = listOf(0 to 1, 1 to 2, 0 to 3, 1 to 3, 2 to 4, 3 to 4, 1 to 4)
        links.forEach { (a, b) ->
            drawLine(color = HudColors.Cyan.copy(alpha = 0.85f), start = nodes[a], end = nodes[b], strokeWidth = 1.9f)
        }
        nodes.forEachIndexed { idx, pt ->
            drawCircle(color = if (idx == 1) HudColors.Gold else Color.White, radius = 3.6f, center = pt)
        }
    }
}

/**
 * Fixed Single-Line Hologram Pedestal: MANTU never wraps the 'U' onto a second line!
 */
@Composable
fun MantuHologramPedestal(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            val cx = size.width / 2f
            val baseY = size.height * 0.68f
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, HudColors.Cyan.copy(alpha = 0.55f)),
                    startY = 0f,
                    endY = baseY
                ),
                topLeft = Offset(cx - size.width * 0.16f, 0f),
                size = Size(size.width * 0.32f, baseY)
            )
            listOf(0.88f, 0.64f, 0.40f).forEachIndexed { i, frac ->
                drawOval(
                    color = HudColors.Cyan.copy(alpha = 0.88f - i * 0.15f),
                    topLeft = Offset(cx - size.width * frac / 2f, baseY - 7.dp.toPx() * frac),
                    size = Size(size.width * frac, 14.dp.toPx() * frac),
                    style = Stroke(width = 2.2f)
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = "M A N T U",
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            color = HudColors.TextPrimary,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        Text(
            text = "ಮಾಂತು AI",
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = HudColors.Gold,
            maxLines = 1,
            softWrap = false
        )
    }
}
