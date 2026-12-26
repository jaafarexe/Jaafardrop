package com.jaafar.drop.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.model.GlassSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiquidGlassBackdrop(
    settings: GlassSettings,
    modifier: Modifier = Modifier
) {
    val preset = settings.preset
    val transition = rememberInfiniteTransition(label = "liquid_aurora")
    val animPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val phase = if (settings.animateBackdrop) animPhase else 0.7f

    val topCol by animateColorAsState(Color(preset.bgTop), tween(600), label = "top")
    val midCol by animateColorAsState(Color(preset.bgMid), tween(600), label = "mid")
    val botCol by animateColorAsState(Color(preset.bgBottom), tween(600), label = "bot")
    val blob1 by animateColorAsState(Color(preset.blob1), tween(600), label = "b1")
    val blob2 by animateColorAsState(Color(preset.blob2), tween(600), label = "b2")
    val blob3 by animateColorAsState(Color(preset.blob3), tween(600), label = "b3")
    val accent by animateColorAsState(Color(settings.activeAccent), tween(600), label = "acc")

    val blurDp = (settings.blurIntensity * 1.15f).coerceIn(8f, 48f).dp

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(topCol, midCol, botCol)))
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .blur(blurDp)
        ) {
            val w = size.width
            val h = size.height

            val c1 = Offset(
                x = w * (0.22f + 0.14f * cos(phase)),
                y = h * (0.18f + 0.08f * sin(phase * 1.2f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob1.copy(alpha = 0.58f), Color.Transparent),
                    center = c1,
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = c1
            )

            val c2 = Offset(
                x = w * (0.82f - 0.16f * sin(phase * 0.9f)),
                y = h * (0.48f + 0.12f * cos(phase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob2.copy(alpha = 0.50f), Color.Transparent),
                    center = c2,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = c2
            )

            val c3 = Offset(
                x = w * (0.35f + 0.18f * sin(phase * 0.7f)),
                y = h * (0.84f - 0.09f * cos(phase * 1.1f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob3.copy(alpha = 0.48f), Color.Transparent),
                    center = c3,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = c3
            )

            val c4 = Offset(
                x = w * (0.72f + 0.1f * cos(phase * 1.3f)),
                y = h * (0.14f + 0.06f * sin(phase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.32f), Color.Transparent),
                    center = c4,
                    radius = w * 0.42f
                ),
                radius = w * 0.42f,
                center = c4
            )
        }
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    highlightAccent: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val radius = cornerRadius ?: settings.cornerRadiusDp.dp
    val shape = RoundedCornerShape(radius)
    val tint = Color(preset.glassTint)
    val borderHighlight = Color(preset.borderHighlight)
    val accent = highlightAccent ?: Color(settings.activeAccent)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )

    val topAlpha = (settings.glassOpacity * (if (preset.isDark) 1.45f else 2.8f)).coerceIn(0.08f, 0.72f)
    val botAlpha = (settings.glassOpacity * (if (preset.isDark) 0.55f else 1.8f)).coerceIn(0.04f, 0.55f)
    val rimAlpha = settings.specularStrength.coerceIn(0.12f, 0.95f)

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        tint.copy(alpha = topAlpha),
                        tint.copy(alpha = (topAlpha + botAlpha) * 0.5f),
                        accent.copy(alpha = botAlpha * 0.65f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 900f)
                )
            )
            .drawBehind {
                // Specular top caustic sheen inside liquid glass
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            borderHighlight.copy(alpha = rimAlpha * 0.22f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.38f
                    ),
                    cornerRadius = CornerRadius(radius.toPx(), radius.toPx())
                )
            }
            .border(
                border = BorderStroke(
                    width = 1.15.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            borderHighlight.copy(alpha = rimAlpha * 0.85f),
                            accent.copy(alpha = rimAlpha * 0.45f),
                            borderHighlight.copy(alpha = rimAlpha * 0.16f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(750f, 750f)
                    )
                ),
                shape = shape
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidGlassButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
    accentColor: Color? = null,
    onClick: () -> Unit
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = accentColor ?: Color(settings.activeAccent)
    val secondary = Color(preset.secondaryAccent)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "btn_scale"
    )

    val shape = RoundedCornerShape(18.dp)
    val bgBrush = if (isPrimary) {
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = 0.92f),
                secondary.copy(alpha = 0.86f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(preset.glassTint).copy(alpha = (settings.glassOpacity * 1.4f).coerceIn(0.12f, 0.48f)),
                Color(preset.glassTint).copy(alpha = (settings.glassOpacity * 0.8f).coerceIn(0.06f, 0.35f))
            )
        )
    }
    val contentColor = if (isPrimary) {
        if (preset == com.jaafar.drop.model.GlassThemePreset.MINIMAL_MONO) Color(0xFF0A0A0C) else Color(0xFF04101B)
    } else {
        Color(preset.textPrimary)
    }

    Row(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isPrimary) 0.65f else settings.specularStrength * 0.7f),
                        accent.copy(alpha = 0.35f)
                    )
                ),
                shape = shape
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiquidGlassBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.18f))
            .border(0.9.dp, color.copy(alpha = 0.55f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

data class NavTabItem(
    val key: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun LiquidGlassBottomBar(
    items: List<NavTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        cornerRadius = 30.dp,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val selected = idx == selectedIndex
                val pillAlpha by animateFloatAsState(if (selected) 0.24f else 0f, label = "pill")
                val padH by animateDpAsState(if (selected) 12.dp else 8.dp, label = "pad")
                val shape = RoundedCornerShape(22.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (selected) accent.copy(alpha = pillAlpha) else Color.Transparent)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    0.9.dp,
                                    accent.copy(alpha = 0.55f),
                                    shape
                                )
                            } else Modifier
                        )
                        .clickable { onSelect(idx) }
                        .padding(horizontal = padH, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (selected) accent else textSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        color = if (selected) textPrimary else textSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun LiquidSpeedSparkline(
    samples: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val data = if (samples.size < 2) listOf(0f, 0f) else samples
        val maxVal = (data.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val stepX = size.width / (data.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        data.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - ((v / maxVal) * size.height * 0.85f) - size.height * 0.06f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(accentColor.copy(alpha = 0.35f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun LiquidRadarPulse(
    active: Boolean,
    accentColor: Color,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val p1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "p1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "p2"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            if (active) {
                listOf(p1 % 1f, p2 % 1f).forEach { prog ->
                    drawCircle(
                        color = accentColor.copy(alpha = (1f - prog) * 0.55f),
                        radius = radius * (0.28f + 0.72f * prog),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            } else {
                drawCircle(
                    color = accentColor.copy(alpha = 0.24f),
                    radius = radius * 0.68f,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.45f), accentColor.copy(alpha = 0.16f))
                    )
                )
                .border(1.4.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = centerLabel,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
        }
    }
}
