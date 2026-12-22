package com.leantrack.ui.theme

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One pill, drawn and clicked in the same bounds, so the glass rim always hugs the visible shape. */
@Composable
private fun PillButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    source: MutableInteractionSource,
    textColor: Color,
    surface: Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val held by source.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (held) 0.95f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "press")
    CompositionLocalProvider(LocalContentColor provides textColor) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)) {
            Row(
                modifier
                    .graphicsLayer { scaleX = pressScale; scaleY = pressScale; shadowElevation = 10.dp.toPx(); shape = CircleShape; clip = false }
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(CircleShape)
                    .then(surface)
                    .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                    .padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/** Main action: solid Apex Orange-Red with a glossy sheen and Carbon Black text. */
@Composable
fun LeanPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill = when {
        !enabled -> LeanTrackColors.ApexOrangeRed.copy(alpha = 0.30f)
        pressed -> lerp(LeanTrackColors.ApexOrangeRed, Color.Black, 0.18f)
        else -> LeanTrackColors.ApexOrangeRed
    }
    val text = if (enabled) LeanTrackColors.CarbonBlack else LeanTrackColors.CrispWhite.copy(alpha = 0.45f)
    PillButton(onClick, modifier, enabled, source, text, Modifier.background(fill).glassSheen(CircleShape), content = content)
}

/** Secondary action: frosted glass pill. [strength] makes the glass more opaque over busy backgrounds like the map. */
@Composable
fun LeanSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    strength: Float = 1f,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val text = if (enabled) LeanTrackColors.CrispWhite else LeanTrackColors.MutedSteel.copy(alpha = 0.45f)
    val surface = Modifier
        .glass(CircleShape, if (enabled) strength else strength * 0.5f)
        .background(if (pressed) Color.White.copy(alpha = 0.10f) else Color.Transparent)
    PillButton(onClick, modifier, enabled, source, text, surface, contentPadding, content)
}
