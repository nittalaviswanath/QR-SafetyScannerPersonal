package com.example.qrsafetyscanner

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun isDarkGlassTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun glassCardColor(): Color =
    if (isDarkGlassTheme()) Color(0xFF1E293B).copy(alpha = 0.78f)
    else Color.White.copy(alpha = 0.80f)

@Composable
fun glassBarColor(): Color =
    if (isDarkGlassTheme()) Color(0xFF0F172A).copy(alpha = 0.88f)
    else Color.White.copy(alpha = 0.88f)

@Composable
fun glassBorderColor(): Color =
    if (isDarkGlassTheme()) Color.White.copy(alpha = 0.14f)
    else Color.White.copy(alpha = 0.94f)

@Composable
fun glassSubtleBorderColor(): Color =
    if (isDarkGlassTheme()) Color(0xFF334155).copy(alpha = 0.75f)
    else Color(0xFFCBD5E1).copy(alpha = 0.70f)

/**
 * Clean light (or dark) backdrop with subtle blurred ambient circles where supported,
 * falling back to soft translucent fills on older OS versions.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isDarkGlassTheme()
    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF0B1120), Color(0xFF111827))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFF5F7FC), Color(0xFFEBF0F8))
        )
    }
    val orbBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(76.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {

        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    shadowElevation: Dp = 10.dp,
    containerColor: Color = glassCardColor(),
    borderColor: Color = glassBorderColor(),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val shadowColor = if (isDarkGlassTheme()) {
        Color.Black.copy(alpha = 0.35f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.08f)
    }

    Card(
        modifier = modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor
        ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

@Composable
fun GlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Color(0xFF1D4ED8),
    contentColor: Color = Color.White,
    height: Dp = 52.dp,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "pillButtonScale"
    )
    val shadowColor = containerColor.copy(alpha = 0.28f)

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(height)
            .scale(scale)
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = CircleShape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            ),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 20.dp),
        content = content
    )
}

@Composable
fun GlassOutlinedPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = glassCardColor(),
    contentColor: Color = if (isDarkGlassTheme()) Color(0xFFF8FAFC) else Color(0xFF0F172A),
    borderColor: Color = glassSubtleBorderColor(),
    height: Dp = 48.dp,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "outlinedPillScale"
    )

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(height)
            .scale(scale),
        shape = CircleShape,
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        content = content
    )
}
