package com.jaafar.drop.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.shadow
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
    val transition = rememberInfiniteTransition(label = "apple_ambient")
    val animPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val phase = if (settings.animateBackdrop) animPhase else 0.5f

    val topCol by animateColorAsState(Color(preset.bgTop), tween(500), label = "top")
    val midCol by animateColorAsState(Color(preset.bgMid), tween(500), label = "mid")
    val botCol by animateColorAsState(Color(preset.bgBottom), tween(500), label = "bot")
    val blob1 by animateColorAsState(Color(preset.blob1), tween(500), label = "b1")
    val blob2 by animateColorAsState(Color(preset.blob2), tween(500), label = "b2")
    val blob3 by animateColorAsState(Color(preset.blob3), tween(500), label = "b3")

    val blurDp = (settings.blurIntensity * 1.55f).coerceIn(14f, 54f).dp
    val blobAlpha = if (preset.isDark) 0.22f else 0.42f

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

            val c1 = Offset(w * (0.20f + 0.08f * cos(phase)), h * (0.14f + 0.05f * sin(phase)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob1.copy(alpha = blobAlpha), Color.Transparent),
                    center = c1,
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = c1
            )

            val c2 = Offset(w * (0.84f - 0.08f * sin(phase)), h * (0.44f + 0.07f * cos(phase)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob2.copy(alpha = blobAlpha * 0.85f), Color.Transparent),
                    center = c2,
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = c2
            )

            val c3 = Offset(w * (0.38f + 0.10f * sin(phase * 0.7f)), h * (0.86f - 0.05f * cos(phase)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(blob3.copy(alpha = blobAlpha * 0.78f), Color.Transparent),
                    center = c3,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = c3
            )
        }
    }
}

/**
 * Apple HIG Content Layer Card (Clean frosted inset surface with concentric radius and subtle elevation).
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    highlightAccent: Color? = null,
    isFloatingGlass: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val radius = cornerRadius ?: settings.cornerRadiusDp.dp
    val shape = RoundedCornerShape(radius)
    val baseTint = Color(preset.glassTint)
    val rimLight = Color(preset.borderHighlight)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "card_scale"
    )

    val normalizedOpacity = settings.glassOpacity.coerceIn(0.35f, 0.95f)
    val fillAlpha = when {
        preset.isDark && isFloatingGlass -> (normalizedOpacity * 0.92f).coerceIn(0.62f, 0.92f)
        preset.isDark -> (normalizedOpacity * 0.95f).coerceIn(0.68f, 0.94f)
        isFloatingGlass -> (normalizedOpacity * 0.96f).coerceIn(0.70f, 0.94f)
        else -> (normalizedOpacity * 1.04f).coerceIn(0.78f, 0.96f)
    }

    val specular = settings.specularStrength.coerceIn(0.15f, 1.0f)
    val shadowAlpha = if (preset.isDark) 0.52f else 0.08f
    val borderBrush = if (highlightAccent != null) {
        Brush.linearGradient(
            colors = listOf(
                highlightAccent.copy(alpha = 0.78f),
                highlightAccent.copy(alpha = 0.16f),
                highlightAccent.copy(alpha = 0.54f)
            ),
            start = Offset.Zero,
            end = Offset(520f, 520f)
        )
    } else if (preset.isDark) {
        Brush.linearGradient(
            colors = listOf(
                rimLight.copy(alpha = specular * (if (isFloatingGlass) 0.54f else 0.34f)),
                rimLight.copy(alpha = specular * 0.05f),
                rimLight.copy(alpha = specular * (if (isFloatingGlass) 0.32f else 0.18f))
            ),
            start = Offset.Zero,
            end = Offset(560f, 560f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                rimLight.copy(alpha = 0.16f),
                rimLight.copy(alpha = 0.48f)
            ),
            start = Offset.Zero,
            end = Offset(560f, 560f)
        )
    }

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFloatingGlass) 18.dp else 9.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = shadowAlpha),
                spotColor = Color.Black.copy(alpha = shadowAlpha)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        baseTint.copy(alpha = fillAlpha),
                        baseTint.copy(alpha = (fillAlpha - 0.06f).coerceAtLeast(0.54f))
                    )
                )
            )
            .drawBehind {
                if (isFloatingGlass) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                rimLight.copy(alpha = if (preset.isDark) specular * 0.10f else 0.38f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.38f
                        ),
                        cornerRadius = CornerRadius(radius.toPx(), radius.toPx())
                    )
                }
            }
            .border(BorderStroke(if (isFloatingGlass) 1.dp else 0.85.dp, borderBrush), shape)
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
fun AppleInsetDivider(
    indentStart: Dp = 56.dp
) {
    val preset = LocalGlassSettings.current.preset
    val color = if (preset.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
    HorizontalDivider(
        modifier = Modifier.padding(start = indentStart),
        thickness = 0.6.dp,
        color = color
    )
}

/**
 * Prominent / Neutral Apple-style Circular Hero Sphere Button (matches Send / Receive / Share App).
 */
@Composable
fun AppleHeroCircleAction(
    label: String,
    icon: ImageVector,
    tintColor: Color,
    isProminent: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val textPrimary = Color(preset.textPrimary)

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "hero_circle_scale"
    )

    Column(
        modifier = modifier
            .scale(scale)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .shadow(
                    elevation = if (isProminent) 12.dp else 6.dp,
                    shape = CircleShape,
                    ambientColor = tintColor.copy(alpha = 0.35f),
                    spotColor = tintColor.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(
                    if (isProminent) {
                        Brush.linearGradient(
                            colors = listOf(
                                tintColor.copy(alpha = 0.92f),
                                tintColor.copy(alpha = 0.78f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(140f, 140f)
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(preset.glassTint).copy(alpha = if (preset.isDark) 0.85f else 0.95f),
                                Color(preset.glassTint).copy(alpha = if (preset.isDark) 0.65f else 0.80f)
                            )
                        )
                    }
                )
                .drawBehind {
                    // Top specular lens highlight
                    drawCircle(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isProminent) 0.38f else 0.55f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.52f
                        )
                    )
                }
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isProminent) 0.65f else 0.90f),
                            if (isProminent) tintColor else tintColor.copy(alpha = 0.25f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isProminent) Color.White else tintColor,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            color = textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean Apple-outlined pill button (PC / Scan / 5GHz / Apps) matching user's reference style.
 */
@Composable
fun AppleOutlinePillButton(
    text: String,
    accentColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = LocalGlassSettings.current
    val accent = accentColor ?: Color(settings.activeAccent)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pill_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.08f))
            .border(1.2.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(999.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "btn_scale"
    )

    val shape = RoundedCornerShape(999.dp)
    val darkerAccent = Color(
        red = (accent.red * 0.74f).coerceIn(0f, 1f),
        green = (accent.green * 0.72f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.66f).coerceIn(0f, 1f),
        alpha = accent.alpha
    )
    val bgBrush = if (isPrimary) {
        Brush.linearGradient(listOf(accent, darkerAccent))
    } else {
        Brush.verticalGradient(
            listOf(
                Color(preset.glassTint).copy(alpha = if (preset.isDark) 0.84f else 0.94f),
                Color(preset.glassTint).copy(alpha = if (preset.isDark) 0.68f else 0.84f)
            )
        )
    }
    val contentColor = if (isPrimary) onAccentColor(accent) else Color(preset.textPrimary)

    Row(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (isPrimary) Color.White.copy(alpha = 0.35f)
                else Color(preset.borderHighlight).copy(alpha = if (preset.isDark) 0.24f else 0.25f),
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
            Spacer(Modifier.width(7.dp))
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
            .background(color.copy(alpha = 0.14f))
            .border(
                width = 0.85.dp,
                brush = Brush.linearGradient(
                    listOf(color.copy(alpha = 0.56f), color.copy(alpha = 0.24f), color.copy(alpha = 0.44f))
                ),
                shape = shape
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
    }
}

data class NavTabItem(
    val key: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Royal Obsidian & Damascus Gold Floating Liquid Glass Pill Tab Bar.
 */
@Composable
fun LiquidGlassBottomBar(
    items: List<NavTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    companionIcon: ImageVector? = null,
    companionContentDescription: String = "",
    onCompanionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val inactiveColor = Color(preset.textPrimary).copy(alpha = if (preset.isDark) 0.56f else 0.58f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidGlassCard(
            modifier = Modifier.weight(1f),
            cornerRadius = 999.dp,
            isFloatingGlass = true,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val selected = idx == selectedIndex
                    val shape = RoundedCornerShape(999.dp)
                    val pillBg = when {
                        selected && preset.isDark -> Brush.verticalGradient(
                            listOf(
                                accent.copy(alpha = 0.24f),
                                Color(0xFF1A140A).copy(alpha = 0.90f)
                            )
                        )
                        selected -> Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.92f),
                                accent.copy(alpha = 0.16f)
                            )
                        )
                        else -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                    val activeRim = Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.78f),
                            accent.copy(alpha = 0.16f),
                            accent.copy(alpha = 0.48f)
                        ),
                        start = Offset.Zero,
                        end = Offset(180f, 120f)
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(pillBg)
                            .then(
                                if (selected) {
                                    Modifier
                                        .drawBehind {
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = if (preset.isDark) 0.14f else 0.55f),
                                                        Color.Transparent
                                                    ),
                                                    startY = 0f,
                                                    endY = size.height * 0.46f
                                                ),
                                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                                            )
                                        }
                                        .border(0.95.dp, activeRim, shape)
                                } else Modifier
                            )
                            .clickable { onSelect(idx) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) accent else inactiveColor,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            color = if (selected) accent else inactiveColor,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (companionIcon != null && onCompanionClick != null) {
            LiquidGlassCard(
                modifier = Modifier.size(58.dp),
                cornerRadius = 999.dp,
                isFloatingGlass = true,
                contentPadding = PaddingValues(0.dp),
                onClick = onCompanionClick
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = companionIcon,
                        contentDescription = companionContentDescription,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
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
                listOf(accentColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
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
                        color = accentColor.copy(alpha = (1f - prog) * 0.45f),
                        radius = radius * (0.28f + 0.72f * prog),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            } else {
                drawCircle(
                    color = accentColor.copy(alpha = 0.22f),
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
                        listOf(accentColor.copy(alpha = 0.9f), accentColor.copy(alpha = 0.7f))
                    )
                )
                .border(1.4.dp, Color.White.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = centerLabel,
                color = onAccentColor(accentColor),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}
