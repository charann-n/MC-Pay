package com.mcpay.ui.noir

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The signature "Plunk" block (UI_REDESIGN_SPEC.md §3):
 * - Flat block with 1dp border in its edge colour.
 * - Hard, blur-free shadow offset 5dp right and 5dp down in edge colour.
 * - On press: block moves 5dp down-right and the shadow collapses (80ms).
 * - Disabled look at 35% opacity.
 * - 6dp right & bottom margin allocated so the shadow is never clipped.
 */
@Composable
fun Plunk(
    modifier: Modifier = Modifier,
    faceColor: Color,
    edgeColor: Color,
    cornerRadius: Dp = NoirCorner,
    shadowOffset: Dp = 5.dp,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable BoxScope.() -> Unit
) {
    val isPressed by interactionSource.collectIsPressedAsState()
    val animatedOffset by animateDpAsState(
        targetValue = if (isPressed && enabled && onClick != null) shadowOffset else 0.dp,
        animationSpec = tween(durationMillis = 80),
        label = "PlunkPressAnimation"
    )

    val shape = RoundedCornerShape(cornerRadius)

    // Outer container reserves 6dp margin so the 5dp shadow is never clipped by parents
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.35f)
            .padding(end = 6.dp, bottom = 6.dp)
    ) {
        // 1. Hard blur-free shadow layer
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = shadowOffset, y = shadowOffset)
                .background(edgeColor, shape)
        )

        // 2. Face layer on top
        Box(
            modifier = Modifier
                .offset(x = animatedOffset, y = animatedOffset)
                .background(faceColor, shape)
                .border(1.dp, edgeColor, shape)
                .clickable(
                    enabled = enabled && onClick != null,
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    onClick?.invoke()
                },
            content = content
        )
    }
}

// ── Ready-made Plunk Variants ─────────────────────────────────────

/**
 * Lavender Primary Button (48dp+ touch target, bold label)
 */
@Composable
fun PlunkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 52.dp,
) {
    Plunk(
        modifier = modifier.fillMaxWidth(),
        faceColor = NoirLavender,
        edgeColor = NoirLavenderEdge,
        enabled = enabled,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = Sora,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 0.5.sp
                ),
                color = NoirBg
            )
        }
    }
}

/**
 * White / Secondary Button
 */
@Composable
fun PlunkSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 50.dp,
) {
    Plunk(
        modifier = modifier.fillMaxWidth(),
        faceColor = NoirWhiteSecondaryFace,
        edgeColor = NoirWhiteEdge,
        enabled = enabled,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = Sora,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = NoirBg
            )
        }
    }
}

/**
 * Tan Block (e.g. To Number block)
 */
@Composable
fun PlunkTanBlock(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Plunk(
        modifier = modifier,
        faceColor = NoirTanFace,
        edgeColor = NoirTanEdge,
        enabled = enabled,
        onClick = onClick,
        content = content
    )
}

/**
 * Wide Dark Block (e.g. To Contact, CardHigh)
 */
@Composable
fun PlunkDarkBlock(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Plunk(
        modifier = modifier,
        faceColor = NoirCardHigh,
        edgeColor = NoirBorder,
        enabled = enabled,
        onClick = onClick,
        content = content
    )
}

/**
 * Hero Block
 */
@Composable
fun PlunkHeroBlock(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Plunk(
        modifier = modifier,
        faceColor = NoirHeroFace,
        edgeColor = NoirHeroEdge,
        enabled = enabled,
        onClick = onClick,
        content = content
    )
}

/**
 * Lavender Block (e.g. My QR bento cell)
 */
@Composable
fun PlunkLavenderBlock(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Plunk(
        modifier = modifier,
        faceColor = NoirLavender,
        edgeColor = NoirLavenderEdge,
        enabled = enabled,
        onClick = onClick,
        content = content
    )
}

/**
 * White Block (e.g. Scan QR bento cell)
 */
@Composable
fun PlunkWhiteBlock(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Plunk(
        modifier = modifier,
        faceColor = NoirWhiteFace,
        edgeColor = NoirWhiteEdge,
        enabled = enabled,
        onClick = onClick,
        content = content
    )
}
