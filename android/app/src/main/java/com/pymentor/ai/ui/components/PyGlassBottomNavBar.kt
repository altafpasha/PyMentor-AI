package com.pymentor.ai.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.ui.navigation.Screen
import com.pymentor.ai.ui.theme.PyAccentText
import com.pymentor.ai.ui.theme.PyBackground
import com.pymentor.ai.ui.theme.PySignalOrange

/**
 * Bottom clearance (in dp) reserved for the floating navigation bar.
 */
val LocalFloatingBottomNavHeight = compositionLocalOf<Dp> { 0.dp }

val FloatingBottomNavClearance = 84.dp

@Composable
fun PyGlassBottomNavBar(
    items: List<Screen>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isReducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) == 0f
        }.getOrDefault(false)
    }

    val isDark = PyBackground.luminance() < 0.5f

    val containerSurface = if (isDark) Color(0xFF1F2024) else Color(0xFFFFFFFF)
    val containerBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.14f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val isCompact = maxWidth < 360.dp
        val horizontalMargin = if (isCompact) 12.dp else 16.dp
        val barHeight = if (isCompact) 60.dp else 64.dp
        val capsuleShape = RoundedCornerShape(32.dp)

        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = horizontalMargin, vertical = 8.dp)
                .height(barHeight)
                .shadow(
                    elevation = 14.dp,
                    shape = capsuleShape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor
                )
                .clip(capsuleShape)
                .background(containerSurface)
                .border(width = 1.dp, color = containerBorder, shape = capsuleShape)
                .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { screen ->
                val isSelected = currentRoute == screen.route
                SolidNavItem(
                    screen = screen,
                    isSelected = isSelected,
                    isDark = isDark,
                    isCompact = isCompact,
                    isReducedMotion = isReducedMotion,
                    onClick = { onNavigate(screen.route) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SolidNavItem(
    screen: Screen,
    isSelected: Boolean,
    isDark: Boolean,
    isCompact: Boolean,
    isReducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animDuration = if (isReducedMotion) 0 else 180
    val itemShape = RoundedCornerShape(27.dp)

    val activeTint = if (isDark) PySignalOrange else PyAccentText
    val inactiveTint = if (isDark) Color(0xFFB0B3B8) else Color(0xFF5F6368)

    val iconAndLabelColor by animateColorAsState(
        targetValue = if (isSelected) activeTint else inactiveTint,
        animationSpec = tween(durationMillis = animDuration),
        label = "navTint"
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = animDuration),
        label = "pillAlpha"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = animDuration),
        label = "iconScale"
    )

    val activePillFill = if (isDark) {
        Color(0xFF2D3038).copy(alpha = pillAlpha)
    } else {
        PySignalOrange.copy(alpha = 0.12f * pillAlpha)
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(itemShape)
            .background(activePillFill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                selected = isSelected
                contentDescription = screen.title
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = screen.icon,
                contentDescription = null,
                tint = iconAndLabelColor,
                modifier = Modifier
                    .size(if (isCompact) 19.dp else 21.dp)
                    .scale(iconScale)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = screen.title,
                fontFamily = FontFamily.SansSerif,
                fontSize = if (isCompact) 9.5.sp else 10.5.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.2.sp,
                color = iconAndLabelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
    }
}
