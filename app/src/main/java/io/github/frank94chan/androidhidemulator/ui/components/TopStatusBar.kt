package io.github.frank94chan.androidhidemulator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import io.github.frank94chan.androidhidemulator.model.LatencyDiagnostics
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.AccentGreen
import io.github.frank94chan.androidhidemulator.ui.theme.AccentRed
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary

internal fun resolveHidStatusDisplay(
    status: HidConnectionStatus,
    host: HostDeviceInfo?
): Pair<Color, String> = when (status) {
    HidConnectionStatus.CONNECTED -> AccentGreen to (host?.name?.ifBlank { host.address } ?: "已连接")
    HidConnectionStatus.CONNECTING -> AccentYellow to "连接中…"
    HidConnectionStatus.SERVICE_READY -> PrimaryBlue to "HID就绪"
    HidConnectionStatus.REGISTERING_SERVICE -> AccentCyan to "注册中…"
    HidConnectionStatus.DISCONNECTING -> AccentYellow to "断开中…"
    HidConnectionStatus.DISCONNECTED -> TextMuted to "未连接"
    HidConnectionStatus.ERROR -> AccentRed to "异常"
}

@Composable
internal fun ConnectionStatusPill(
    status: HidConnectionStatus,
    host: HostDeviceInfo?,
    diagnostics: LatencyDiagnostics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBorder: Boolean = false
) {
    val (statusColor, statusText) = resolveHidStatusDisplay(status, host)
    val baseModifier = modifier
        .clip(RoundedCornerShape(16.dp))
        .background(DarkSurfaceVariant)
        .let { if (showBorder) it.border(1.dp, DarkBorder, RoundedCornerShape(16.dp)) else it }
        .clickable(onClick = onClick)
        .padding(horizontal = 7.dp, vertical = 4.dp)

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (showBorder) 7.dp else 8.dp)
                .background(statusColor, CircleShape)
        )
        Icon(
            imageVector = AppIcons.Bluetooth,
            contentDescription = "Bluetooth",
            tint = statusColor,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (status == HidConnectionStatus.CONNECTED && diagnostics.lastLatencyMs > 0) {
            Text(
                text = "${diagnostics.lastLatencyMs}ms",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = AccentCyan
                )
            )
        }
    }
}

@Composable
internal fun TopBarUtilityActions(
    onEmergencyClear: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSettings: () -> Unit,
    iconButtonSize: Dp = 30.dp,
    compactText: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compactText) 2.dp else 1.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(if (compactText) 6.dp else 8.dp))
                .background(AccentRed.copy(alpha = 0.18f))
                .clickable(onClick = onEmergencyClear)
                .padding(horizontal = if (compactText) 7.dp else 6.dp, vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Bolt,
                    contentDescription = "全清",
                    tint = AccentRed,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "全清",
                    color = AccentRed,
                    fontSize = if (compactText) 10.sp else 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        IconButton(onClick = onOpenDevices, modifier = Modifier.size(iconButtonSize)) {
            Icon(
                imageVector = AppIcons.Devices,
                contentDescription = "主机管理",
                tint = TextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }

        IconButton(onClick = onOpenDiagnostics, modifier = Modifier.size(iconButtonSize)) {
            Icon(
                imageVector = AppIcons.Info,
                contentDescription = "诊断自检",
                tint = TextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }

        IconButton(onClick = onOpenSettings, modifier = Modifier.size(iconButtonSize)) {
            Icon(
                imageVector = AppIcons.Settings,
                contentDescription = "设置",
                tint = TextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun TopStatusBar(
    status: HidConnectionStatus,
    host: HostDeviceInfo?,
    diagnostics: LatencyDiagnostics,
    onEmergencyClear: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkSurface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ConnectionStatusPill(
            status = status,
            host = host,
            diagnostics = diagnostics,
            onClick = onOpenDevices,
            modifier = Modifier.weight(1f, fill = false)
        )

        TopBarUtilityActions(
            onEmergencyClear = onEmergencyClear,
            onOpenDevices = onOpenDevices,
            onOpenDiagnostics = onOpenDiagnostics,
            onOpenSettings = onOpenSettings
        )
    }
}
