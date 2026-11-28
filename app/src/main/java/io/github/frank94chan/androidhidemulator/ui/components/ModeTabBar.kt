package io.github.frank94chan.androidhidemulator.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary

@Composable
fun ModeTabBar(
    activeMode: DeviceModeType,
    isSwitching: Boolean,
    onSelectMode: (DeviceModeType) -> Unit,
    modifier: Modifier = Modifier
) {
    val modes = listOf(
        DeviceModeType.MOUSE to AppIcons.Mouse,
        DeviceModeType.GAMEPAD to AppIcons.Gamepad,
        DeviceModeType.PRESENTER to AppIcons.PlayCircle
    )
    val effectiveActive = if (activeMode == DeviceModeType.KEYBOARD) DeviceModeType.MOUSE else activeMode

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkSurface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        modes.forEach { (mode, icon) ->
            val isSelected = mode == effectiveActive
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) PrimaryBlue else DarkSurface,
                animationSpec = tween(durationMillis = 150),
                label = "ModeBgAnim"
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) TextPrimary else TextMuted,
                animationSpec = tween(durationMillis = 150),
                label = "ModeContentAnim"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgColor)
                    .clickable(enabled = !isSwitching) {
                        if (!isSelected) {
                            onSelectMode(mode)
                        }
                    }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.displayName,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = mode.displayName,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
