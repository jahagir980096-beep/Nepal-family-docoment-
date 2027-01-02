package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.DocumentStatus
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassWhiteSurface
import com.example.ui.theme.PearlBackground
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusBirthday
import com.example.ui.theme.StatusBirthdayBg
import com.example.ui.theme.StatusExpired
import com.example.ui.theme.StatusExpiredBg
import com.example.ui.theme.StatusExpiring
import com.example.ui.theme.StatusExpiringBg
import com.example.ui.theme.StatusValid
import com.example.ui.theme.StatusValidBg

/**
 * Pure GPU-layer tactile spring press scale for silky 60/120fps Liquid Glass interactions
 * with zero layout invalidation.
 */
@Composable
fun Modifier.liquidPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.968f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 750f
        ),
        label = "liquidPressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Lightweight GPU-cached Liquid Glass sheen overlay: translucent frosted gradient
 * plus a crisp luminous specular top-edge highlight band.
 */
fun Modifier.liquidGlassSheen(
    tint: Color = PureWhite,
    cornerRadiusDp: Dp = 24.dp
): Modifier = this.drawWithCache {
    if (!size.width.isFinite() || !size.height.isFinite() || size.width < 2f || size.height < 2f) {
        return@drawWithCache onDrawBehind {}
    }
    val radiusPx = cornerRadiusDp.toPx().coerceIn(0f, minOf(size.width, size.height) * 0.5f)
    val corner = CornerRadius(radiusPx, radiusPx)
    val surfaceGrad = Brush.verticalGradient(
        0.0f to tint.copy(alpha = 0.92f),
        0.38f to tint.copy(alpha = 0.80f),
        1.0f to Color(0xD6FFF6F6)
    )
    val specularHighlight = Brush.verticalGradient(
        0.0f to PureWhite.copy(alpha = 0.78f),
        0.22f to PureWhite.copy(alpha = 0.16f),
        0.48f to Color.Transparent
    )
    val topEdgeLine = Brush.horizontalGradient(
        0.0f to Color.Transparent,
        0.22f to PureWhite.copy(alpha = 0.95f),
        0.78f to PureWhite.copy(alpha = 0.95f),
        1.0f to Color.Transparent
    )
    val lineStartX = radiusPx * 0.45f
    val lineEndX = size.width - radiusPx * 0.45f
    onDrawBehind {
        drawRoundRect(brush = surfaceGrad, cornerRadius = corner)
        drawRoundRect(brush = specularHighlight, cornerRadius = corner)
        if (lineEndX > lineStartX + 1f) {
            drawLine(
                brush = topEdgeLine,
                start = Offset(lineStartX, 1f),
                end = Offset(lineEndX, 1f),
                strokeWidth = 2f
            )
        }
    }
}

/**
 * Full-screen luminous Liquid Glass backdrop featuring soft pearl white canvas
 * and translucent Nepal Crimson radial refraction orbs with cached ambient sheen.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PearlBackground)
            .drawWithCache {
                if (size.width <= 0f || size.height <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFFCF2F3),
                        Color(0xFFF8EEEE)
                    )
                )
                val topOrbCenter = Offset(size.width * 0.90f, size.height * 0.07f)
                val topOrbRadius = (size.width * 0.68f).coerceAtLeast(1f)
                val topOrbBrush = Brush.radialGradient(
                    colors = listOf(Color(0x32D32F2F), Color(0x10FFCDD2), Color.Transparent),
                    center = topOrbCenter,
                    radius = topOrbRadius
                )
                val botOrbCenter = Offset(size.width * 0.08f, size.height * 0.74f)
                val botOrbRadius = (size.width * 0.65f).coerceAtLeast(1f)
                val botOrbBrush = Brush.radialGradient(
                    colors = listOf(Color(0x22B71C1C), Color(0x0CFCE4EC), Color.Transparent),
                    center = botOrbCenter,
                    radius = botOrbRadius
                )
                val lightOrbCenter = Offset(size.width * 0.28f, size.height * 0.22f)
                val lightOrbRadius = (size.width * 0.56f).coerceAtLeast(1f)
                val lightOrbBrush = Brush.radialGradient(
                    colors = listOf(Color(0xE8FFFFFF), Color.Transparent),
                    center = lightOrbCenter,
                    radius = lightOrbRadius
                )
                val diagonalGlassSheen = Brush.linearGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = 0.42f),
                        Color.Transparent,
                        Color(0x14B71C1C)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawCircle(brush = topOrbBrush, radius = topOrbRadius, center = topOrbCenter)
                    drawCircle(brush = botOrbBrush, radius = botOrbRadius, center = botOrbCenter)
                    drawCircle(brush = lightOrbBrush, radius = lightOrbRadius, center = lightOrbCenter)
                    drawRect(brush = diagonalGlassSheen)
                }
            },
        content = content
    )
}

/**
 * Translucent frosted Liquid Glass card with luminous specular top highlight,
 * refractive edge border, and smooth GPU spring press feedback.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = GlassWhiteSurface,
    elevation: Dp = 2.dp,
    borderColor: Color = GlassBorderSubtle,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val resolvedElevation = if (elevation > 3.dp) 2.dp else elevation
    val glassBorderBrush = remember(borderColor) {
        Brush.linearGradient(
            colors = listOf(
                PureWhite.copy(alpha = 0.92f),
                borderColor.copy(alpha = 0.55f),
                PureWhite.copy(alpha = 0.65f)
            )
        )
    }
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier.liquidPressScale(interactionSource, pressedScale = 0.975f),
            shape = shape,
            color = Color.Transparent,
            shadowElevation = resolvedElevation,
            border = BorderStroke(1.1.dp, glassBorderBrush)
        ) {
            Column(
                modifier = Modifier
                    .liquidGlassSheen(tint = containerColor, cornerRadiusDp = 24.dp)
                    .padding(contentPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = Color.Transparent,
            shadowElevation = resolvedElevation,
            border = BorderStroke(1.1.dp, glassBorderBrush)
        ) {
            Column(
                modifier = Modifier
                    .liquidGlassSheen(tint = containerColor, cornerRadiusDp = 24.dp)
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    status: DocumentStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        DocumentStatus.VALID, DocumentStatus.NO_EXPIRY -> StatusValidBg to StatusValid
        DocumentStatus.EXPIRING_SOON -> StatusExpiringBg to StatusExpiring
        DocumentStatus.EXPIRED -> StatusExpiredBg to StatusExpired
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BirthdayPill(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = StatusBirthdayBg.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, StatusBirthday.copy(alpha = 0.25f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StatusBirthday,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun LanguageTogglePill(
    isNepali: Boolean,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = PureWhite.copy(alpha = 0.84f),
        border = BorderStroke(1.1.dp, PureWhite.copy(alpha = 0.90f)),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .liquidGlassSheen(tint = PureWhite, cornerRadiusDp = 50.dp)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LangSegment(
                text = "EN",
                selected = !isNepali,
                onClick = { onToggle("en") }
            )
            LangSegment(
                text = "नेपाली",
                selected = isNepali,
                onClick = { onToggle("ne") }
            )
        }
    }
}

@Composable
private fun LangSegment(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) CrimsonPrimary else Color.Transparent,
        animationSpec = spring(stiffness = 650f),
        label = "langBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) PureWhite else CrimsonPrimary,
        animationSpec = spring(stiffness = 650f),
        label = "langFg"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun QuickActionGlassButton(
    icon: ImageVector,
    label: String,
    accent: Color = CrimsonPrimary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        elevation = 4.dp,
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 8.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(accent.copy(alpha = 0.16f), CrimsonSoft.copy(alpha = 0.7f))
                        )
                    )
                    .border(1.dp, GlassBorderLight, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        if (trailingText != null && onTrailingClick != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelLarge,
                color = CrimsonBright,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onTrailingClick)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }
    }
}
