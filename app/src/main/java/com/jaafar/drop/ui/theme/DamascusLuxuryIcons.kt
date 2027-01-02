package com.jaafar.drop.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object DamascusPalette {
    val GoldHighlight = Color(0xFFF6E2A0)
    val GoldMid = Color(0xFFE3BE72)
    val GoldBronze = Color(0xFFA67C2E)
    val GoldShadow = Color(0xFF6E4E14)
    val ObsidianInk = Color(0xFF171104)
    val BronzeBadgeTop = Color(0xFF231C11)
    val BronzeBadgeBottom = Color(0xFF120E08)
    val SilkIvory = Color(0xFFFAF5EA)
    val MutedJade = Color(0xFF56C99E)
    val WarmAmber = Color(0xFFE8A838)

    fun highlightFor(accent: Color, isDark: Boolean): Color = if (isDark) {
        Color(
            red = (accent.red * 0.45f + 0.55f).coerceIn(0f, 1f),
            green = (accent.green * 0.48f + 0.47f).coerceIn(0f, 1f),
            blue = (accent.blue * 0.48f + 0.36f).coerceIn(0f, 1f)
        )
    } else {
        Color(
            red = (accent.red * 0.72f).coerceIn(0f, 1f),
            green = (accent.green * 0.68f).coerceIn(0f, 1f),
            blue = (accent.blue * 0.58f).coerceIn(0f, 1f)
        )
    }

    fun goldFacetLight(accent: Color): Brush = Brush.linearGradient(
        colors = listOf(
            Color(
                red = (accent.red * 0.65f + 0.35f).coerceIn(0f, 1f),
                green = (accent.green * 0.68f + 0.30f).coerceIn(0f, 1f),
                blue = (accent.blue * 0.70f + 0.20f).coerceIn(0f, 1f)
            ),
            accent
        ),
        start = Offset.Zero,
        end = Offset(60f, 60f)
    )

    fun goldFacetDark(accent: Color): Brush = Brush.linearGradient(
        colors = listOf(
            Color(
                red = (accent.red * 0.72f).coerceIn(0f, 1f),
                green = (accent.green * 0.68f).coerceIn(0f, 1f),
                blue = (accent.blue * 0.56f).coerceIn(0f, 1f)
            ),
            Color(
                red = (accent.red * 0.45f).coerceIn(0f, 1f),
                green = (accent.green * 0.41f).coerceIn(0f, 1f),
                blue = (accent.blue * 0.32f).coerceIn(0f, 1f)
            )
        ),
        start = Offset.Zero,
        end = Offset(60f, 60f)
    )
}

/**
 * Whisper-quiet Damascene 8-point geometric rosette & concentric horological lathe guilloche rings.
 * Confined to low opacity (4-9%) so foreground controls stay ultra-legible per Apple Dark Mode HIG.
 */
@Composable
fun DamascusGuillocheFiligree(
    accent: Color,
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    showStarRosette: Boolean = true
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.48f
        val a = intensity.coerceIn(0.2f, 1.5f)

        // Centered warm radial gold halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = (0.14f * a).coerceAtMost(0.22f)),
                    accent.copy(alpha = (0.04f * a).coerceAtMost(0.08f)),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = maxR
            ),
            radius = maxR,
            center = Offset(cx, cy)
        )

        // Fine concentric horological dial rings
        listOf(0.96f, 0.84f, 0.72f, 0.58f).forEachIndexed { idx, frac ->
            drawCircle(
                color = accent.copy(alpha = (if (idx % 2 == 0) 0.085f else 0.045f) * a),
                radius = maxR * frac,
                center = Offset(cx, cy),
                style = Stroke(width = if (idx == 0) 1.dp.toPx() else 0.6.dp.toPx())
            )
        }

        // Precision bezel minute tick marks (24 ticks around outer ring)
        val tickOuter = maxR * 0.94f
        val tickInnerMajor = maxR * 0.87f
        val tickInnerMinor = maxR * 0.90f
        for (i in 0 until 24) {
            val angle = (i * 15.0) * PI / 180.0
            val inner = if (i % 3 == 0) tickInnerMajor else tickInnerMinor
            val x1 = cx + (cos(angle) * inner).toFloat()
            val y1 = cy + (sin(angle) * inner).toFloat()
            val x2 = cx + (cos(angle) * tickOuter).toFloat()
            val y2 = cy + (sin(angle) * tickOuter).toFloat()
            drawLine(
                color = accent.copy(alpha = (if (i % 3 == 0) 0.14f else 0.06f) * a),
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = if (i % 3 == 0) 1.1.dp.toPx() else 0.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Classic Damascene 8-point interlaced star rosette (two rotated beveled squares)
        if (showStarRosette) {
            val starHalf = maxR * 0.48f
            val path = Path().apply {
                moveTo(cx - starHalf, cy - starHalf)
                lineTo(cx + starHalf, cy - starHalf)
                lineTo(cx + starHalf, cy + starHalf)
                lineTo(cx - starHalf, cy + starHalf)
                close()
            }
            drawPath(
                path = path,
                color = accent.copy(alpha = 0.065f * a),
                style = Stroke(width = 0.8.dp.toPx(), join = StrokeJoin.Round)
            )
            rotate(degrees = 45f, pivot = Offset(cx, cy)) {
                drawPath(
                    path = path,
                    color = accent.copy(alpha = 0.065f * a),
                    style = Stroke(width = 0.8.dp.toPx(), join = StrokeJoin.Round)
                )
            }
        }
    }
}

/**
 * Dark-bronze jeweler's rounded-square badge with 45-degree corner specular rim catch.
 */
@Composable
fun LuxuryBronzeIconBadge(
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    cornerRadius: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val preset = LocalGlassSettings.current.preset
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (preset.isDark) {
        Brush.verticalGradient(listOf(DamascusPalette.BronzeBadgeTop, DamascusPalette.BronzeBadgeBottom))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFDF8), Color(0xFFF3E7CE)))
    }
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accent.copy(alpha = 0.72f),
            accent.copy(alpha = 0.14f),
            accent.copy(alpha = 0.46f)
        ),
        start = Offset.Zero,
        end = Offset(140f, 140f)
    )
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = accent.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(shape)
            .background(bgBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Bespoke dual-tone sculpted paper dart icon (Send) with crisp center bevel crease & kinetic trail.
 */
@Composable
fun BespokeSendIcon(
    tintTop: Color,
    tintShadow: Color,
    modifier: Modifier = Modifier.size(34.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle kinetic speed arcs trailing bottom-left
        drawLine(
            color = tintTop.copy(alpha = 0.48f),
            start = Offset(w * 0.08f, h * 0.72f),
            end = Offset(w * 0.22f, h * 0.62f),
            strokeWidth = w * 0.055f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tintShadow.copy(alpha = 0.55f),
            start = Offset(w * 0.18f, h * 0.85f),
            end = Offset(w * 0.30f, h * 0.76f),
            strokeWidth = w * 0.05f,
            cap = StrokeCap.Round
        )

        // Upper specular facet
        val topWing = Path().apply {
            moveTo(w * 0.90f, h * 0.14f)
            lineTo(w * 0.14f, h * 0.42f)
            lineTo(w * 0.47f, h * 0.54f)
            close()
        }
        drawPath(topWing, color = tintTop)

        // Lower shaded facet
        val botWing = Path().apply {
            moveTo(w * 0.90f, h * 0.14f)
            lineTo(w * 0.47f, h * 0.54f)
            lineTo(w * 0.60f, h * 0.86f)
            close()
        }
        drawPath(botWing, color = tintShadow)

        // Razor-crisp central crease highlight
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(w * 0.90f, h * 0.14f),
            end = Offset(w * 0.47f, h * 0.54f),
            strokeWidth = w * 0.032f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Bespoke dual-tone sculpted droplet & descending arrow icon (Receive).
 */
@Composable
fun BespokeReceiveIcon(
    accent: Color,
    modifier: Modifier = Modifier.size(34.dp)
) {
    val highlight = DamascusPalette.highlightFor(accent, LocalGlassSettings.current.preset.isDark)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.068f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Cradle arc (luxurious basin receiving the drop)
        val basin = Path().apply {
            moveTo(w * 0.16f, h * 0.56f)
            cubicTo(w * 0.16f, h * 0.88f, w * 0.84f, h * 0.88f, w * 0.84f, h * 0.56f)
        }
        drawPath(
            path = basin,
            brush = Brush.horizontalGradient(listOf(accent.copy(alpha = 0.55f), accent, accent.copy(alpha = 0.55f))),
            style = stroke
        )

        // Descending dual-tone sculpted arrow
        val arrowStem = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.50f, h * 0.62f)
        }
        drawPath(arrowStem, color = accent, style = Stroke(width = w * 0.075f, cap = StrokeCap.Round))

        val chevronLeft = Path().apply {
            moveTo(w * 0.30f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.64f)
        }
        drawPath(chevronLeft, color = highlight, style = stroke)

        val chevronRight = Path().apply {
            moveTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.70f, h * 0.44f)
        }
        drawPath(chevronRight, color = accent.copy(alpha = 0.85f), style = stroke)

        // Tiny glowing pearl bead at apex
        drawCircle(color = highlight.copy(alpha = 0.92f), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.14f))
    }
}

/**
 * Bespoke dual-tone Retina display monitor icon (Connect to PC).
 */
@Composable
fun BespokePcIcon(accent: Color, modifier: Modifier = Modifier.size(26.dp)) {
    val highlight = DamascusPalette.highlightFor(accent, LocalGlassSettings.current.preset.isDark)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.07f
        drawRoundRect(
            brush = DamascusPalette.goldFacetLight(accent),
            topLeft = Offset(w * 0.10f, h * 0.16f),
            size = Size(w * 0.80f, h * 0.54f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = sw)
        )
        // Inner illuminated glass screen band
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent)),
            topLeft = Offset(w * 0.18f, h * 0.24f),
            size = Size(w * 0.64f, h * 0.38f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Stand stem & base
        drawLine(accent, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.84f), strokeWidth = sw)
        drawLine(
            highlight,
            Offset(w * 0.30f, h * 0.86f),
            Offset(w * 0.70f, h * 0.86f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        // Wireless dot center
        drawCircle(highlight, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.43f))
    }
}

/**
 * Bespoke Titanium iPhone silhouette with Dynamic Island (Connect to iOS).
 */
@Composable
fun BespokeIphoneIcon(accent: Color, modifier: Modifier = Modifier.size(26.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.07f
        drawRoundRect(
            brush = DamascusPalette.goldFacetLight(accent),
            topLeft = Offset(w * 0.24f, h * 0.08f),
            size = Size(w * 0.52f, h * 0.84f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = sw)
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.16f),
            topLeft = Offset(w * 0.30f, h * 0.14f),
            size = Size(w * 0.40f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
        )
        // Dynamic Island capsule
        drawRoundRect(
            color = accent,
            topLeft = Offset(w * 0.40f, h * 0.17f),
            size = Size(w * 0.20f, h * 0.065f),
            cornerRadius = CornerRadius(99f, 99f)
        )
        // Home bar
        drawLine(
            color = accent.copy(alpha = 0.85f),
            start = Offset(w * 0.40f, h * 0.81f),
            end = Offset(w * 0.60f, h * 0.81f),
            strokeWidth = w * 0.05f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Bespoke Invite emblem: luxury person silhouette + 4-point Damascus sparkle star.
 */
@Composable
fun BespokeInviteIcon(accent: Color, modifier: Modifier = Modifier.size(26.dp)) {
    val highlight = DamascusPalette.highlightFor(accent, LocalGlassSettings.current.preset.isDark)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.07f
        // Head
        drawCircle(
            brush = DamascusPalette.goldFacetLight(accent),
            radius = w * 0.16f,
            center = Offset(w * 0.42f, h * 0.31f),
            style = Stroke(width = sw)
        )
        // Shoulders arc
        val shoulders = Path().apply {
            moveTo(w * 0.14f, h * 0.84f)
            cubicTo(w * 0.14f, h * 0.56f, w * 0.70f, h * 0.56f, w * 0.70f, h * 0.84f)
        }
        drawPath(shoulders, color = accent, style = Stroke(width = sw, cap = StrokeCap.Round))

        // 4-point Damascus diamond sparkle star top-right
        val sx = w * 0.78f
        val sy = h * 0.28f
        val sr = w * 0.15f
        val star = Path().apply {
            moveTo(sx, sy - sr)
            quadraticTo(sx, sy, sx + sr, sy)
            quadraticTo(sx, sy, sx, sy + sr)
            quadraticTo(sx, sy, sx - sr, sy)
            quadraticTo(sx, sy, sx, sy - sr)
            close()
        }
        drawPath(star, color = highlight)
    }
}

/**
 * Bespoke QR laser viewfinder icon with precision corner brackets.
 */
@Composable
fun BespokeQrScanIcon(accent: Color, modifier: Modifier = Modifier.size(21.dp)) {
    val highlight = DamascusPalette.highlightFor(accent, LocalGlassSettings.current.preset.isDark)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = w * 0.26f
        val p = w * 0.12f
        val brackets = Path().apply {
            moveTo(p, p + c); lineTo(p, p); lineTo(p + c, p)
            moveTo(w - p - c, p); lineTo(w - p, p); lineTo(w - p, p + c)
            moveTo(w - p, h - p - c); lineTo(w - p, h - p); lineTo(w - p - c, h - p)
            moveTo(p + c, h - p); lineTo(p, h - p); lineTo(p, h - p - c)
        }
        drawPath(brackets, color = accent, style = sw)
        // Center laser scan bar
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, highlight, Color.Transparent)),
            start = Offset(w * 0.18f, h * 0.50f),
            end = Offset(w * 0.82f, h * 0.50f),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Bespoke Horological Timepiece icon (History).
 */
@Composable
fun BespokeHistoryDialIcon(accent: Color, modifier: Modifier = Modifier.size(21.dp)) {
    val highlight = DamascusPalette.highlightFor(accent, LocalGlassSettings.current.preset.isDark)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = w * 0.39f
        val c = Offset(w / 2f, h / 2f)
        drawCircle(color = accent, radius = r, center = c, style = Stroke(width = w * 0.075f))
        // 4 cardinal watch ticks
        listOf(0, 90, 180, 270).forEach { deg ->
            val rad = deg * PI / 180.0
            drawLine(
                color = accent.copy(alpha = 0.7f),
                start = Offset(c.x + (cos(rad) * r * 0.70f).toFloat(), c.y + (sin(rad) * r * 0.70f).toFloat()),
                end = Offset(c.x + (cos(rad) * r * 0.90f).toFloat(), c.y + (sin(rad) * r * 0.90f).toFloat()),
                strokeWidth = w * 0.055f,
                cap = StrokeCap.Round
            )
        }
        // Hands
        drawLine(accent, c, Offset(c.x, c.y - r * 0.52f), strokeWidth = w * 0.075f, cap = StrokeCap.Round)
        drawLine(highlight, c, Offset(c.x + r * 0.42f, c.y + r * 0.22f), strokeWidth = w * 0.065f, cap = StrokeCap.Round)
        drawCircle(accent, radius = w * 0.065f, center = c)
    }
}

/**
 * Bespoke Damascene faceted lightning jewel (5GHz live link indicator).
 */
@Composable
fun BespokeVaultBoltIcon(accent: Color, modifier: Modifier = Modifier.size(16.dp)) {
    val highlight = DamascusPalette.highlightFor(accent, LocalGlassSettings.current.preset.isDark)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.58f, h * 0.08f)
            lineTo(w * 0.20f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.92f)
            lineTo(w * 0.80f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        drawPath(bolt, brush = Brush.linearGradient(listOf(highlight, accent)))
    }
}
