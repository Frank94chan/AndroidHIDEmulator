package io.github.frank94chan.androidhidemulator.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import io.github.frank94chan.androidhidemulator.model.LatencyDiagnostics
import io.github.frank94chan.androidhidemulator.model.LayoutOrientation
import io.github.frank94chan.androidhidemulator.ui.components.ConnectionStatusPill
import io.github.frank94chan.androidhidemulator.ui.components.ModeTabBar
import io.github.frank94chan.androidhidemulator.ui.components.TopBarUtilityActions
import io.github.frank94chan.androidhidemulator.ui.components.TopStatusBar
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBackground
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class SubScreen {
    MAIN_INPUT,
    DEVICE_MANAGER,
    DIAGNOSTICS,
    SETTINGS
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun MainContainerScreen(
    engine: InputEngine,
    modifier: Modifier = Modifier
) {
    var activeSubScreen by rememberSaveable { mutableStateOf(SubScreen.MAIN_INPUT) }

    BackHandler(enabled = activeSubScreen != SubScreen.MAIN_INPUT) {
        activeSubScreen = SubScreen.MAIN_INPUT
    }

    val activeMode by engine.activeMode.collectAsState()
    val isSwitching by engine.isSwitching.collectAsState()
    val connectionStatus by engine.transport.connectionStatus.collectAsState()
    val currentHost by engine.transport.connectedHost.collectAsState()
    val lastLatencyMs by remember(engine) {
        engine.transport.diagnostics.map { it.lastLatencyMs }.distinctUntilChanged()
    }.collectAsState(initial = 0L)
    val diagnostics = remember(lastLatencyMs) { LatencyDiagnostics(lastLatencyMs = lastLatencyMs) }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val desiredOrientation = activeMode.preferredOrientation

    LaunchedEffect(desiredOrientation) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        val screenOrientation = when (desiredOrientation) {
            LayoutOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            LayoutOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            LayoutOrientation.ANY -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (activity.requestedOrientation != screenOrientation) {
            activity.requestedOrientation = screenOrientation
        }
    }

    val isLandscapeLayout = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val insets = WindowInsets.systemBars.asPaddingValues()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(insets)
    ) {
        Crossfade(targetState = activeSubScreen, label = "SubscreenTransition") { screen ->
            when (screen) {
                SubScreen.DEVICE_MANAGER -> {
                    DeviceManagerScreen(
                        transport = engine.transport,
                        onBack = { activeSubScreen = SubScreen.MAIN_INPUT },
                        engine = engine
                    )
                }
                SubScreen.DIAGNOSTICS -> {
                    DiagnosticScreen(
                        engine = engine,
                        onBack = { activeSubScreen = SubScreen.MAIN_INPUT }
                    )
                }
                SubScreen.SETTINGS -> {
                    SettingsScreen(
                        engine = engine,
                        onBack = { activeSubScreen = SubScreen.MAIN_INPUT }
                    )
                }
                SubScreen.MAIN_INPUT -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isLandscapeLayout) {
                            LandscapeUnifiedTopBar(
                                status = connectionStatus,
                                host = currentHost,
                                diagnostics = diagnostics,
                                activeMode = activeMode,
                                isSwitching = isSwitching,
                                onSelectMode = { newMode -> engine.switchMode(newMode) },
                                onEmergencyClear = { engine.emergencyClearAll() },
                                onOpenDevices = { activeSubScreen = SubScreen.DEVICE_MANAGER },
                                onOpenDiagnostics = { activeSubScreen = SubScreen.DIAGNOSTICS },
                                onOpenSettings = { activeSubScreen = SubScreen.SETTINGS }
                            )
                        } else {
                            TopStatusBar(
                                status = connectionStatus,
                                host = currentHost,
                                diagnostics = diagnostics,
                                onEmergencyClear = { engine.emergencyClearAll() },
                                onOpenDevices = { activeSubScreen = SubScreen.DEVICE_MANAGER },
                                onOpenDiagnostics = { activeSubScreen = SubScreen.DIAGNOSTICS },
                                onOpenSettings = { activeSubScreen = SubScreen.SETTINGS }
                            )

                            ModeTabBar(
                                activeMode = activeMode,
                                isSwitching = isSwitching,
                                onSelectMode = { newMode ->
                                    engine.switchMode(newMode)
                                }
                            )

                            if (connectionStatus == HidConnectionStatus.DISCONNECTED ||
                                connectionStatus == HidConnectionStatus.SERVICE_READY
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(AccentYellow.copy(alpha = 0.12f))
                                        .border(1.dp, AccentYellow.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                                        .clickable { activeSubScreen = SubScreen.DEVICE_MANAGER }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (connectionStatus == HidConnectionStatus.DISCONNECTED) {
                                            "蓝牙未就绪 · 请确认已开启蓝牙"
                                        } else {
                                            "未连接受控端 · 当前输入不会发送"
                                        },
                                        fontSize = 11.sp,
                                        color = AccentYellow,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "去配对/连接 →",
                                        fontSize = 11.sp,
                                        color = AccentYellow,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Crossfade(targetState = activeMode, label = "ModeTransition") { mode ->
                                when (mode) {
                                    DeviceModeType.MOUSE,
                                    DeviceModeType.KEYBOARD -> MouseScreen(engine = engine)
                                    DeviceModeType.GAMEPAD -> GamepadScreen(engine = engine)
                                    DeviceModeType.PRESENTER -> MediaPresenterScreen(engine = engine)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeUnifiedTopBar(
    status: HidConnectionStatus,
    host: HostDeviceInfo?,
    diagnostics: LatencyDiagnostics,
    activeMode: DeviceModeType,
    isSwitching: Boolean,
    onSelectMode: (DeviceModeType) -> Unit,
    onEmergencyClear: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val modes = listOf(
        DeviceModeType.MOUSE to AppIcons.Mouse,
        DeviceModeType.GAMEPAD to AppIcons.Gamepad,
        DeviceModeType.PRESENTER to AppIcons.PlayCircle
    )
    val effectiveActive = if (activeMode == DeviceModeType.KEYBOARD) DeviceModeType.MOUSE else activeMode

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkSurface)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ConnectionStatusPill(
            status = status,
            host = host,
            diagnostics = diagnostics,
            onClick = onOpenDevices,
            showBorder = true
        )

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            modes.forEach { (mode, icon) ->
                val isSelected = mode == effectiveActive
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) PrimaryBlue else DarkSurfaceVariant.copy(alpha = 0.65f),
                    animationSpec = tween(durationMillis = 120),
                    label = "LandscapeModeBg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) TextPrimary else TextMuted,
                    animationSpec = tween(durationMillis = 120),
                    label = "LandscapeModeFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(bgColor)
                        .clickable(enabled = !isSwitching) {
                            if (!isSelected) onSelectMode(mode)
                        }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.displayName,
                            tint = contentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = mode.displayName,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = contentColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        TopBarUtilityActions(
            onEmergencyClear = onEmergencyClear,
            onOpenDevices = onOpenDevices,
            onOpenDiagnostics = onOpenDiagnostics,
            onOpenSettings = onOpenSettings,
            iconButtonSize = 28.dp,
            compactText = true
        )
    }
}
