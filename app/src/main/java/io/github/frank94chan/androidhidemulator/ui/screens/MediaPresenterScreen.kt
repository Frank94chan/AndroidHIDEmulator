package io.github.frank94chan.androidhidemulator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.ui.components.PadButton
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.AccentGreen
import io.github.frank94chan.androidhidemulator.ui.theme.AccentRed
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBackground
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary

@Composable
fun MediaPresenterScreen(
    engine: InputEngine,
    modifier: Modifier = Modifier
) {
    val settings by engine.settingsFlow.collectAsState()
    val haptics = settings.hapticFeedbackEnabled
    // Automatically follow targetOsPlatform (Mobile vs Desktop) while allowing manual toggle
    var isMobileRemoteMode by rememberSaveable {
        mutableStateOf(settings.targetOsPlatform.isMobileOrTablet)
    }
    LaunchedEffect(settings.targetOsPlatform) {
        isMobileRemoteMode = settings.targetOsPlatform.isMobileOrTablet
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Deck Mode Switcher: Mobile Remote (Android/iOS) vs PPT Presenter (PC/Mac)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (!isMobileRemoteMode) PrimaryBlue else DarkSurfaceVariant.copy(alpha = 0.5f))
                    .clickable { isMobileRemoteMode = false },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Slideshow,
                        contentDescription = null,
                        tint = if (!isMobileRemoteMode) TextPrimary else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "电脑 PPT 演示遥控",
                        fontSize = 12.sp,
                        fontWeight = if (!isMobileRemoteMode) FontWeight.Bold else FontWeight.Medium,
                        color = if (!isMobileRemoteMode) TextPrimary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isMobileRemoteMode) PrimaryBlue else DarkSurfaceVariant.copy(alpha = 0.5f))
                    .clickable { isMobileRemoteMode = true },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Smartphone,
                        contentDescription = null,
                        tint = if (isMobileRemoteMode) TextPrimary else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "手机 / 平板系统遥控",
                        fontSize = 12.sp,
                        fontWeight = if (isMobileRemoteMode) FontWeight.Bold else FontWeight.Medium,
                        color = if (isMobileRemoteMode) TextPrimary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // =====================================================================
        // CARD 1 (Upper Ergonomic Zone): Mobile System Remote OR PPT Presenter
        // =====================================================================
        if (isMobileRemoteMode) {
            MobileSystemRemoteCard(
                engine = engine,
                haptics = haptics,
                osLabel = settings.targetOsPlatform.shortLabel,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.08f)
            )
        } else {
            PptPresentationRemoteCard(
                engine = engine,
                haptics = haptics,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.08f)
            )
        }

        // =====================================================================
        // CARD 2 (Lower Ergonomic Zone): Multimedia Playback & Volume Control
        // =====================================================================
        MultimediaRemoteCard(
            engine = engine,
            haptics = haptics,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.92f)
        )
    }
}

/**
 * Upper Card: Android & iOS System Navigation, Camera Shutter, Shortcuts & Power Controls.
 * Balanced 3-row layout with uniform button heights and proportions.
 */
@Composable
private fun MobileSystemRemoteCard(
    engine: InputEngine,
    haptics: Boolean,
    osLabel: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurface)
            .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Card Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Smartphone,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Android / iOS 系统与快捷遥控",
                    color = AccentCyan,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = "目标系统: $osLabel",
                color = AccentGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        // Row 1: Mobile System Navigation Bar (Back, Home, Recents, Soft Keyboard Toggle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PadButton(
                label = "◀ 返回",
                subLabel = "Back",
                fontSize = 13.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performNavigateBack()
                }
            )
            PadButton(
                label = "● 主屏幕",
                subLabel = "Home",
                fontSize = 13.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performNavigateHome()
                }
            )
            PadButton(
                label = "■ 多任务",
                subLabel = "Recents",
                fontSize = 13.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performAppSwitch()
                }
            )
            PadButton(
                label = "⌨️ 软键盘",
                subLabel = "输入法",
                fontSize = 13.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentYellow,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performToggleSoftKeyboard()
                }
            )
        }

        // Row 2: Camera Shutter & Main Shortcuts (Prominent Hero Button for Camera Shutter)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.15f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PadButton(
                label = "📷 远程拍照",
                subLabel = "相机快门 (Vol+)",
                fontSize = 15.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(14.dp),
                activeColor = AccentGreen,
                modifier = Modifier.weight(1.2f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performCameraShutter()
                }
            )
            PadButton(
                label = "✂️ 系统截屏",
                subLabel = "Screenshot",
                fontSize = 14.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(14.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performScreenshot()
                }
            )
            PadButton(
                label = "🔍 全局搜索",
                subLabel = "Search / 聚焦",
                fontSize = 14.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(14.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performSystemSearch()
                }
            )
        }

        // Row 3: Display Brightness & System Lock Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PadButton(
                label = "🔆 亮度 −",
                subLabel = "调暗屏幕",
                fontSize = 13.5.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = DarkSurfaceVariant,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_BRIGHTNESS_DOWN)
                }
            )
            PadButton(
                label = "🔆 亮度 ＋",
                subLabel = "调亮屏幕",
                fontSize = 13.5.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentYellow,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_BRIGHTNESS_UP)
                }
            )
            PadButton(
                label = "🔒 一键锁屏",
                subLabel = "熄屏 / 电源",
                fontSize = 13.5.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentRed,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.performLockScreen()
                }
            )
        }
    }
}

/**
 * Upper Card: PC & Mac PPT / Keynote Presentation Remote.
 * Balanced 3-row layout with eyes-free large slide buttons.
 */
@Composable
private fun PptPresentationRemoteCard(
    engine: InputEngine,
    haptics: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurface)
            .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Slideshow,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "PPT / Keynote 演示遥控器",
                    color = AccentCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = "单手盲操翻页布局",
                color = TextMuted,
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        // Row 1: Slideshow Mode Controls (Start from Beginning, Start Current, Exit)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PadButton(
                label = "从头放映",
                subLabel = "F5",
                fontSize = 13.5.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentGreen,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_F5)
                }
            )
            PadButton(
                label = "当前页放映",
                subLabel = "Shift + F5",
                fontSize = 13.5.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_F5, HidConstants.MOD_LSHIFT)
                }
            )
            PadButton(
                label = "退出放映",
                subLabel = "Esc",
                fontSize = 13.5.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentRed,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_ESCAPE)
                }
            )
        }

        // Row 2 (Hero Zone): Large Eyes-Free Previous / Next Slide Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.35f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PadButton(
                label = "◀ 上一页",
                subLabel = "Page Up",
                fontSize = 18.sp,
                subFontSize = 11.sp,
                shape = RoundedCornerShape(14.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_PAGE_UP)
                }
            )
            PadButton(
                label = "下一页 ▶",
                subLabel = "Page Down (主翻页键)",
                fontSize = 19.sp,
                subFontSize = 11.sp,
                shape = RoundedCornerShape(14.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(1.25f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_PAGE_DOWN)
                }
            )
        }

        // Row 3: Quick Slide Navigation & Blank Screen Utility Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PadButton(
                label = "首张幻灯片",
                subLabel = "Home",
                fontSize = 12.5.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = DarkSurfaceVariant,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_HOME)
                }
            )
            PadButton(
                label = "黑屏 / 恢复",
                subLabel = "B 键",
                fontSize = 12.5.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentYellow,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_B)
                }
            )
            PadButton(
                label = "末张幻灯片",
                subLabel = "End",
                fontSize = 12.5.sp,
                subFontSize = 9.5.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = DarkSurfaceVariant,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.sendKeyStroke(HidConstants.KEY_END)
                }
            )
        }
    }
}

/**
 * Lower Card: Universal Multimedia & System Volume Control.
 * Balanced 2-row layout with symmetrical 3-button rows.
 */
@Composable
private fun MultimediaRemoteCard(
    engine: InputEngine,
    haptics: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurface)
            .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AppIcons.MusicNote,
                    contentDescription = null,
                    tint = AccentYellow,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "多媒体与系统音量控制",
                    color = AccentYellow,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = "PC / Android / iOS 通用",
                color = TextMuted,
                fontSize = 11.sp,
                maxLines = 1
            )
        }

        // Row 1: Media Playback Deck (Previous Track, Play/Pause, Next Track)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.05f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PadButton(
                label = "⏮ 上一曲",
                subLabel = "Prev Track",
                fontSize = 14.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_PREV)
                }
            )

            PadButton(
                label = "⏯ 播放 / 暂停",
                subLabel = "Play / Pause",
                fontSize = 15.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(14.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(1.25f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_PLAY_PAUSE)
                }
            )

            PadButton(
                label = "⏭ 下一曲",
                subLabel = "Next Track",
                fontSize = 14.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_NEXT)
                }
            )
        }

        // Row 2: Symmetrical Volume Control Bar ([音量 −] [静音] [音量 ＋])
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.95f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PadButton(
                label = "🔉 音量 −",
                subLabel = "Vol Down",
                fontSize = 14.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_VOL_DOWN)
                }
            )

            PadButton(
                label = "🔇 静音",
                subLabel = "Mute",
                fontSize = 14.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentRed,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_MUTE)
                }
            )

            PadButton(
                label = "🔊 音量 ＋",
                subLabel = "Vol Up",
                fontSize = 14.sp,
                subFontSize = 10.sp,
                shape = RoundedCornerShape(12.dp),
                activeColor = AccentGreen,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    if (isDown) engine.pulseConsumerKey(HidConstants.CONSUMER_VOL_UP)
                }
            )
        }
    }
}
