package vn.landroplocal.transfer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.landroplocal.transfer.ui.theme.LanTheme

@Composable
fun LanBrandLogo(
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.28f
        drawRoundRect(
            brush = Brush.linearGradient(listOf(palette.heroStart, palette.heroEnd)),
            cornerRadius = CornerRadius(r, r)
        )
        // Stylized paper-plane transfer bolt matching LanDrop mark
        val w = this.size.width
        val h = this.size.height
        val mainPlane = Path().apply {
            moveTo(w * 0.20f, h * 0.48f)
            lineTo(w * 0.80f, h * 0.22f)
            lineTo(w * 0.56f, h * 0.80f)
            lineTo(w * 0.44f, h * 0.54f)
            close()
        }
        drawPath(mainPlane, color = Color.White)
        val wingAccent = Path().apply {
            moveTo(w * 0.44f, h * 0.54f)
            lineTo(w * 0.80f, h * 0.22f)
            lineTo(w * 0.37f, h * 0.50f)
            close()
        }
        drawPath(wingAccent, color = palette.skyAccent.copy(alpha = 0.85f))
    }
}

@Composable
fun ConnectHeroArtwork(modifier: Modifier = Modifier) {
    val palette = LanTheme.palette
    Canvas(modifier = modifier.size(width = 112.dp, height = 84.dp)) {
        val w = size.width
        val h = size.height

        // Ambient soft circular glow behind devices
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = h * 0.52f,
            center = Offset(w * 0.52f, h * 0.50f)
        )
        drawCircle(
            color = palette.skyAccent.copy(alpha = 0.28f),
            radius = h * 0.16f,
            center = Offset(w * 0.86f, h * 0.20f)
        )
        drawCircle(
            color = palette.amberAccent.copy(alpha = 0.85f),
            radius = h * 0.055f,
            center = Offset(w * 0.16f, h * 0.22f)
        )

        // Dashed transfer wave between Laptop (left) and Phone (right)
        val beam = Path().apply {
            moveTo(w * 0.36f, h * 0.38f)
            quadraticTo(w * 0.54f, h * 0.10f, w * 0.72f, h * 0.36f)
        }
        drawPath(
            path = beam,
            color = Color.White.copy(alpha = 0.85f),
            style = Stroke(
                width = 2.6.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        )
        // Floating transfer packet dot along the beam
        drawCircle(
            color = palette.amberAccent,
            radius = 5.dp.toPx(),
            center = Offset(w * 0.54f, h * 0.23f)
        )

        // Stylized Laptop silhouette (left-bottom)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.95f),
            topLeft = Offset(w * 0.08f, h * 0.42f),
            size = Size(w * 0.36f, h * 0.28f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
        drawRoundRect(
            color = palette.skyAccent.copy(alpha = 0.30f),
            topLeft = Offset(w * 0.12f, h * 0.46f),
            size = Size(w * 0.28f, h * 0.20f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.82f),
            topLeft = Offset(w * 0.04f, h * 0.71f),
            size = Size(w * 0.44f, h * 0.07f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Stylized Phone silhouette (right-bottom)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.64f, h * 0.32f),
            size = Size(w * 0.26f, h * 0.48f),
            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
        )
        drawRoundRect(
            color = palette.heroStart.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.68f, h * 0.38f),
            size = Size(w * 0.18f, h * 0.34f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        drawCircle(
            color = palette.skyAccent,
            radius = 3.2.dp.toPx(),
            center = Offset(w * 0.77f, h * 0.55f)
        )
    }
}

@Composable
fun RadarDiscoveryCanvas(
    active: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LanTheme.palette
    val primary = MaterialTheme.colorScheme.primary
    val pulse = if (active && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "lan_radar")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_ring"
        )
        anim
    } else {
        0.35f
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(64.dp)) {
        Canvas(modifier = Modifier.size(64.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            val baseColor = if (active) palette.skyAccent else primary

            // Outer static track rings
            drawCircle(
                color = baseColor.copy(alpha = 0.12f),
                radius = maxR * 0.92f,
                center = c,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = baseColor.copy(alpha = 0.20f),
                radius = maxR * 0.64f,
                center = c,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Animated pulse waves when discovering
            if (active && !reduceMotion) {
                val r1 = maxR * (0.28f + 0.68f * pulse)
                val a1 = (1f - pulse) * 0.55f
                drawCircle(
                    color = palette.skyAccent.copy(alpha = a1),
                    radius = r1,
                    center = c,
                    style = Stroke(width = 2.dp.toPx())
                )
                val p2 = (pulse + 0.5f) % 1f
                val r2 = maxR * (0.28f + 0.68f * p2)
                val a2 = (1f - p2) * 0.45f
                drawCircle(
                    color = primary.copy(alpha = a2),
                    radius = r2,
                    center = c,
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }

            // Center device beacon node
            drawCircle(
                color = if (active) palette.skySoft else primary.copy(alpha = 0.14f),
                radius = maxR * 0.34f,
                center = c
            )
            drawCircle(
                color = if (active) palette.skyAccent else primary,
                radius = maxR * 0.16f,
                center = c
            )
        }
    }
}

@Composable
fun ServerOfflineArtwork(modifier: Modifier = Modifier) {
    val palette = LanTheme.palette
    Canvas(modifier = modifier.size(width = 112.dp, height = 84.dp)) {
        val w = size.width
        val h = size.height
        val cx = w * 0.52f

        // Halo background
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = h * 0.48f,
            center = Offset(cx, h * 0.50f)
        )

        // Concentric Wi-Fi / Hotspot arcs emitting upward
        listOf(0.46f to 0.38f, 0.34f to 0.58f, 0.22f to 0.85f).forEach { (rFactor, alpha) ->
            drawArc(
                color = Color.White.copy(alpha = alpha),
                startAngle = 215f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - w * rFactor, h * 0.42f - h * rFactor),
                size = Size(w * rFactor * 2f, h * rFactor * 2f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Floating packet badges
        drawCircle(
            color = palette.skyAccent,
            radius = 6.dp.toPx(),
            center = Offset(w * 0.20f, h * 0.44f)
        )
        drawCircle(
            color = palette.amberAccent,
            radius = 5.dp.toPx(),
            center = Offset(w * 0.84f, h * 0.38f)
        )

        // Center Smartphone tower
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(cx - w * 0.13f, h * 0.38f),
            size = Size(w * 0.26f, h * 0.46f),
            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
        )
        drawRoundRect(
            color = palette.skySoft,
            topLeft = Offset(cx - w * 0.09f, h * 0.44f),
            size = Size(w * 0.18f, h * 0.32f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        drawCircle(
            color = palette.heroStart,
            radius = 3.5.dp.toPx(),
            center = Offset(cx, h * 0.60f)
        )
    }
}

@Composable
fun EmptyFilesArtwork(modifier: Modifier = Modifier) {
    val palette = LanTheme.palette
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.size(width = 116.dp, height = 84.dp)) {
        val w = size.width
        val h = size.height

        drawCircle(
            color = primary.copy(alpha = 0.09f),
            radius = h * 0.46f,
            center = Offset(w * 0.50f, h * 0.52f)
        )
        // Back floating card
        drawRoundRect(
            color = palette.skySoft,
            topLeft = Offset(w * 0.22f, h * 0.16f),
            size = Size(w * 0.48f, h * 0.56f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        // Front media card
        drawRoundRect(
            color = if (palette.isDark) Color(0xFF23213D) else Color.White,
            topLeft = Offset(w * 0.30f, h * 0.24f),
            size = Size(w * 0.48f, h * 0.56f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            color = palette.cardBorder,
            topLeft = Offset(w * 0.30f, h * 0.24f),
            size = Size(w * 0.48f, h * 0.56f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )
        // Inner bars
        drawRoundRect(
            color = primary.copy(alpha = 0.25f),
            topLeft = Offset(w * 0.36f, h * 0.36f),
            size = Size(w * 0.34f, 6.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        drawRoundRect(
            color = palette.skyAccent.copy(alpha = 0.40f),
            topLeft = Offset(w * 0.36f, h * 0.49f),
            size = Size(w * 0.24f, 5.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        // Cheerful accent badge dot
        drawCircle(
            color = palette.amberAccent,
            radius = 8.dp.toPx(),
            center = Offset(w * 0.77f, h * 0.27f)
        )
    }
}
