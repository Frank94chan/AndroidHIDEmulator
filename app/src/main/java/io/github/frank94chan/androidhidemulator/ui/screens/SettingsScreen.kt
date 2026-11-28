package io.github.frank94chan.androidhidemulator.ui.screens

import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.ModifierKeyMode
import io.github.frank94chan.androidhidemulator.model.TargetOsPlatform
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.AccentGreen
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBackground
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

@Composable
fun SettingsScreen(
    engine: InputEngine,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val settings by engine.settingsFlow.collectAsState()

    val appVersionLabel = remember(context) {
        try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val code = info.longVersionCode
            "V${info.versionName ?: "0.0.1"} (Build $code)"
        } catch (_: Exception) {
            "V0.0.x"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(imageVector = AppIcons.ArrowBack, contentDescription = "返回", tint = TextPrimary)
            }
            Text("模拟器参数设置", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }

        // Section: Multi-OS Target Platform & HID Descriptor Profile
        SettingsSection(title = "受控端系统平台与蓝牙 HID 描述符") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("受控端操作系统类型 (自动匹配系统导航键、Cmd/Ctrl 快捷键与三指手势)", fontSize = 12.sp, color = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TargetOsPlatform.entries.forEach { os ->
                        val isSelected = settings.targetOsPlatform == os
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) PrimaryBlue else DarkSurfaceVariant)
                                .border(1.dp, if (isSelected) AccentCyan else DarkBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    val nextProfile = when {
                                        os == TargetOsPlatform.IOS_IPADOS &&
                                            settings.hidDescriptorProfile == HidDescriptorProfile.COMBO_ALL ->
                                            HidDescriptorProfile.IOS_COMPAT
                                        os != TargetOsPlatform.IOS_IPADOS &&
                                            settings.hidDescriptorProfile == HidDescriptorProfile.IOS_COMPAT ->
                                            HidDescriptorProfile.COMBO_ALL
                                        else -> settings.hidDescriptorProfile
                                    }
                                    engine.settings = settings.copy(
                                        targetOsPlatform = os,
                                        hidDescriptorProfile = nextProfile
                                    )
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = os.shortLabel,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text("蓝牙 HID 描述符配置 (解决 iOS 拒连与连接手机后软键盘不弹出问题)", fontSize = 12.sp, color = TextPrimary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HidDescriptorProfile.entries.forEach { profile ->
                        val isSelected = settings.hidDescriptorProfile == profile
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) AccentGreen.copy(alpha = 0.18f) else DarkSurfaceVariant)
                                .border(1.dp, if (isSelected) AccentGreen else DarkBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    engine.settings = settings.copy(hidDescriptorProfile = profile)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = profile.displayName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) AccentGreen else TextPrimary
                                )
                                Text(
                                    text = profile.summary,
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: Pointer, Mouse & Split Keyboard Height
        SettingsSection(title = "键鼠一体与触控板参数") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("同屏键盘高度占比 (默认 48%)", fontSize = 13.sp, color = TextPrimary)
                        Text("调节「键鼠同屏」下底部多组键盘所占高度比例 (35% ~ 65%)", fontSize = 11.sp, color = TextMuted)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.0f%%", settings.keyboardHeightRatio * 100f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentCyan
                        )
                        if (abs(settings.keyboardHeightRatio - 0.48f) >= 0.005f) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(DarkSurfaceVariant)
                                    .border(1.dp, DarkBorder, RoundedCornerShape(5.dp))
                                    .clickable {
                                        engine.settings = settings.copy(keyboardHeightRatio = 0.48f)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("重置48%", fontSize = 10.sp, color = AccentYellow)
                            }
                        }
                    }
                }
                SettingSlider(
                    value = settings.keyboardHeightRatio,
                    valueRange = 0.35f..0.65f,
                    onValueChange = {
                        val ratio = (round(it * 100f) / 100f).coerceIn(0.35f, 0.65f)
                        engine.settings = settings.copy(keyboardHeightRatio = ratio)
                    }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("指针灵敏度", fontSize = 13.sp, color = TextPrimary)
                    Text(
                        String.format(Locale.US, "%.2fx", settings.mouseSensitivity),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentCyan
                    )
                }
                SettingSlider(
                    value = settings.mouseSensitivity,
                    valueRange = 0.5f..3.0f,
                    onValueChange = {
                        engine.settings = settings.copy(mouseSensitivity = it.coerceIn(0.5f, 3.0f))
                    }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("触控板滚轮速率", fontSize = 13.sp, color = TextPrimary)
                    Text(
                        String.format(Locale.US, "%.2fx", settings.scrollSpeed),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentCyan
                    )
                }
                SettingSlider(
                    value = settings.scrollSpeed,
                    valueRange = 0.2f..3.0f,
                    onValueChange = {
                        val speed = (round(it * 20f) / 20f).coerceIn(0.2f, 3.0f)
                        engine.settings = settings.copy(scrollSpeed = speed)
                    }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("指针平滑加速曲线", fontSize = 13.sp, color = TextPrimary)
                        Text("滑动越快位移倍率越高", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = settings.mouseAcceleration,
                        onCheckedChange = { engine.settings = settings.copy(mouseAcceleration = it) }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("自然滚轮方向", fontSize = 13.sp, color = TextPrimary)
                        Text("内容随手指同向滑动 (类似Mac/手机)", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = settings.naturalScrolling,
                        onCheckedChange = { engine.settings = settings.copy(naturalScrolling = it) }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("陀螺仪体感控制 (空中飞鼠/体感瞄准)", fontSize = 13.sp, color = TextPrimary)
                        Text("在鼠标与手柄模式下使用陀螺仪辅助控制", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = settings.gyroEnabled,
                        onCheckedChange = { engine.settings = settings.copy(gyroEnabled = it) }
                    )
                }

                if (settings.gyroEnabled) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("陀螺仪灵敏度", fontSize = 13.sp, color = TextPrimary)
                        Text(
                            String.format(Locale.US, "%.1f", settings.gyroSensitivity),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentCyan
                        )
                    }
                    SettingSlider(
                        value = settings.gyroSensitivity,
                        valueRange = 5.0f..35.0f,
                        onValueChange = {
                            engine.settings = settings.copy(gyroSensitivity = it.coerceIn(5.0f, 35.0f))
                        }
                    )
                }
            }
        }

        // Section: Gamepad
        SettingsSection(title = "游戏手柄参数") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("虚拟摇杆动态原点", fontSize = 13.sp, color = TextPrimary)
                        Text("手指初次落点即为摇杆中心，更跟手", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = settings.dynamicStickOrigin,
                        onCheckedChange = { engine.settings = settings.copy(dynamicStickOrigin = it) }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("摇杆死区阈值", fontSize = 13.sp, color = TextPrimary)
                    Text(
                        String.format(Locale.US, "%.0f%%", settings.stickDeadzone * 100f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentCyan
                    )
                }
                SettingSlider(
                    value = settings.stickDeadzone,
                    valueRange = 0.05f..0.30f,
                    onValueChange = {
                        engine.settings = settings.copy(stickDeadzone = it.coerceIn(0.05f, 0.30f))
                    }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Turbo 连发频率", fontSize = 13.sp, color = TextPrimary)
                    Text("${settings.turboFrequencyHz} Hz", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentYellow)
                }
                SettingSlider(
                    value = settings.turboFrequencyHz.toFloat(),
                    valueRange = 5f..20f,
                    steps = 14,
                    onValueChange = {
                        engine.settings = settings.copy(turboFrequencyHz = it.toInt().coerceIn(5, 20))
                    }
                )
            }
        }

        // Section: Rejection & Hardware
        SettingsSection(title = "防误触与体验") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("大面积掌心误触过滤", fontSize = 13.sp, color = TextPrimary)
                        Text("自动抑制手掌大面积贴合产生的跳动", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = settings.palmRejectionEnabled,
                        onCheckedChange = { engine.settings = settings.copy(palmRejectionEnabled = it) }
                    )
                }

                if (settings.palmRejectionEnabled) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("触控板边缘防误触保护带", fontSize = 13.sp, color = TextPrimary)
                        Text(
                            String.format(Locale.US, "%.0f dp", settings.edgeGuardBandDp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentCyan
                        )
                    }
                    SettingSlider(
                        value = settings.edgeGuardBandDp,
                        valueRange = 0f..32f,
                        steps = 15,
                        onValueChange = {
                            val band = (round(it / 2f) * 2f).coerceIn(0f, 32f)
                            engine.settings = settings.copy(edgeGuardBandDp = band)
                        }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("硬件马达震动反馈 (键盘 / 手柄 / 触控鼠标)", fontSize = 13.sp, color = TextPrimary)
                        Text("按键按下/释放、摇杆撞边、十字键与Turbo连发时提供物理震动", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = settings.hapticFeedbackEnabled,
                        onCheckedChange = { enabled ->
                            engine.settings = settings.copy(hapticFeedbackEnabled = enabled)
                            if (enabled) engine.haptics.performGamepadButtonHaptic(isHeavy = true, isDown = true)
                        }
                    )
                }

                if (settings.hapticFeedbackEnabled) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("震动强度倍率", fontSize = 13.sp, color = TextPrimary)
                        Text(
                            String.format(Locale.US, "%.0f%%", settings.hapticIntensity * 100f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentCyan
                        )
                    }
                    SettingSlider(
                        value = settings.hapticIntensity,
                        valueRange = 0.5f..2.5f,
                        onValueChange = {
                            engine.settings = settings.copy(hapticIntensity = it.coerceIn(0.5f, 2.5f))
                        },
                        onValueChangeFinished = {
                            engine.haptics.performGamepadButtonHaptic(isHeavy = true, isDown = true)
                        }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("保持屏幕常亮", fontSize = 13.sp, color = TextPrimary)
                        Text("仅在连接或连接中时防息屏，断开后自动节能", fontSize = 11.sp, color = TextMuted)
                    }
                    Switch(
                        checked = settings.keepScreenOn,
                        onCheckedChange = { engine.settings = settings.copy(keepScreenOn = it) }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("键盘修饰键行为模式 (Shift / Ctrl / Alt / Win)", fontSize = 13.sp, color = TextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ModifierKeyMode.LATCH to "锁定 (Latch)",
                            ModifierKeyMode.ONE_SHOT to "单次 (One-Shot)",
                            ModifierKeyMode.HOLD to "按住 (Hold)"
                        ).forEach { (mode, label) ->
                            val isSelected = settings.modifierKeyMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) PrimaryBlue else DarkSurfaceVariant)
                                    .border(1.dp, if (isSelected) PrimaryBlue else DarkBorder, RoundedCornerShape(8.dp))
                                    .clickable {
                                        engine.settings = settings.copy(modifierKeyMode = mode)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Version Info & Reset to Defaults
        SettingsSection(title = "版本信息与恢复默认") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("AndroidHIDEmulator", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text("当前版本: $appVersionLabel", fontSize = 11.sp, color = AccentCyan)
                }
                OutlinedButton(
                    onClick = {
                        engine.resetSettingsToDefaults()
                        Toast.makeText(context, "已恢复默认操控参数（保留系统与描述符配置）", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("恢复默认参数", fontSize = 12.sp, color = AccentYellow)
                }
            }
        }

        // Privacy & Security Statement
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(DarkSurfaceVariant)
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("🛡️ 隐私与安全性保障", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentGreen)
                Text("• 绝不收集、记录、缓存或上传用户的键盘输入内容与按键序列。", fontSize = 11.sp, color = TextMuted)
                Text("• 所有HID报文均在本地通过单播蓝牙直接发送至受控端。", fontSize = 11.sp, color = TextMuted)
                Text("• 具备全生命周期 P0 故障安全自愈机制，防止发生按键粘滞或意外连发。", fontSize = 11.sp, color = TextMuted)
            }
        }
    }
}

@Composable
private fun SettingSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val sliderState = rememberSliderState(value, steps, valueRange)
    LaunchedEffect(value) {
        if (!sliderState.isDragging && abs(sliderState.value - value) > 1e-4f) {
            sliderState.value = value
        }
    }
    Slider(
        state = sliderState,
        onValueChange = { next ->
            sliderState.value = next
            onValueChange(next)
        },
        onValueChangeFinished = onValueChangeFinished
    )
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurface)
            .border(1.dp, DarkBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AccentCyan)
            content()
        }
    }
}
