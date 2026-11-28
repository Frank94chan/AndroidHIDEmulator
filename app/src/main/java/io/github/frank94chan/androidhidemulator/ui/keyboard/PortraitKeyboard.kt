package io.github.frank94chan.androidhidemulator.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.model.ModifierKeyMode
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.AccentGreen
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class PortraitKeyboardGroup(val tabLabel: String) {
    ABC_QWERTY("ABC 字母"),
    SYMBOLS_123("123 符号"),
    NAV_ARROWS("方向/编辑"),
    FN_SHORTCUTS("Fn/快捷键")
}

internal data class DirectSymbolSpec(
    val symbol: String,
    val usage: Int,
    val needsShift: Boolean = false
)

/**
 * Reusable Multi-Group Portrait Keyboard embedded inside the unified
 * Mouse+Keyboard Portrait Workspace ([io.github.frank94chan.androidhidemulator.ui.screens.MouseScreen]).
 */
@Composable
fun PortraitMultiGroupKeyboard(
    engine: InputEngine,
    modifier: Modifier = Modifier
) {
    val modifierAndCaps by remember(engine) {
        engine.stateMachine.snapshotFlow
            .map { it.capsLockOn to it.keyboardModifiers }
            .distinctUntilChanged()
    }.collectAsState(
        initial = engine.stateMachine.isCapsLockOn() to engine.stateMachine.getModifiers()
    )
    val settings by engine.settingsFlow.collectAsState()

    val isCapsLockOn = modifierAndCaps.first
    val activeModifiers = modifierAndCaps.second
    val isShiftActive = (activeModifiers and
        (HidConstants.MOD_LSHIFT or HidConstants.MOD_RSHIFT)) != 0
    val isUpperCase = isCapsLockOn xor isShiftActive

    var activeGroup by rememberSaveable { mutableStateOf(PortraitKeyboardGroup.ABC_QWERTY) }
    var showTextInputDialog by remember { mutableStateOf(false) }
    val barView = LocalView.current

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurface)
            .border(1.dp, DarkBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 5.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // BAR 1: 4-Group Keyboard Switcher Tabs + Text Injection Trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PortraitKeyboardGroup.entries.forEach { group ->
                val isSelected = activeGroup == group
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isSelected) PrimaryBlue else DarkSurfaceVariant)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) AccentCyan else DarkBorder,
                            shape = RoundedCornerShape(7.dp)
                        )
                        .clickable {
                            engine.haptics.performKeyboardHaptic(isSpecial = false, isDown = true, view = barView)
                            activeGroup = group
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = group.tabLabel,
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) TextPrimary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(AccentCyan.copy(alpha = 0.16f))
                    .border(1.dp, AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                    .clickable {
                        engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = barView)
                        showTextInputDialog = true
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.TextFields,
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "中文/文本",
                        fontSize = 11.5.sp,
                        color = AccentCyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // BAR 2: Persistent Modifier & Quick Control Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KeyButton(
                text = "Esc",
                usage = HidConstants.KEY_ESCAPE,
                engine = engine,
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
                isSpecial = true
            )
            KeyButton(
                text = "Tab",
                usage = HidConstants.KEY_TAB,
                engine = engine,
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
                isSpecial = true
            )
            ModifierToggleButton(
                label = "Ctrl",
                modMask = HidConstants.MOD_LCTRL,
                isActive = (activeModifiers and HidConstants.MOD_LCTRL) != 0,
                modifierMode = settings.modifierKeyMode,
                engine = engine,
                modifier = Modifier.weight(1.05f).fillMaxHeight()
            )
            ModifierToggleButton(
                label = settings.targetOsPlatform.guiKeyLabel,
                modMask = HidConstants.MOD_LGUI,
                isActive = (activeModifiers and HidConstants.MOD_LGUI) != 0,
                modifierMode = settings.modifierKeyMode,
                engine = engine,
                modifier = Modifier.weight(1.15f).fillMaxHeight()
            )
            ModifierToggleButton(
                label = "Alt",
                modMask = HidConstants.MOD_LALT,
                isActive = (activeModifiers and HidConstants.MOD_LALT) != 0,
                modifierMode = settings.modifierKeyMode,
                engine = engine,
                modifier = Modifier.weight(1.0f).fillMaxHeight()
            )

            Box(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isCapsLockOn) AccentGreen.copy(alpha = 0.24f) else DarkSurfaceVariant)
                    .border(1.dp, if (isCapsLockOn) AccentGreen else DarkBorder, RoundedCornerShape(6.dp))
                    .clickable {
                        engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = barView)
                        engine.sendKeyStroke(HidConstants.KEY_CAPS_LOCK)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isCapsLockOn) "CAPS ●" else "Caps",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isCapsLockOn) AccentGreen else TextMuted,
                    maxLines = 1
                )
            }

            val modeLabel = when (settings.modifierKeyMode) {
                ModifierKeyMode.LATCH -> "锁定"
                ModifierKeyMode.ONE_SHOT -> "单次"
                ModifierKeyMode.HOLD -> "按住"
            }
            Box(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(DarkSurfaceVariant)
                    .border(1.dp, DarkBorder, RoundedCornerShape(6.dp))
                    .clickable {
                        val nextMode = when (settings.modifierKeyMode) {
                            ModifierKeyMode.LATCH -> ModifierKeyMode.ONE_SHOT
                            ModifierKeyMode.ONE_SHOT -> ModifierKeyMode.HOLD
                            ModifierKeyMode.HOLD -> ModifierKeyMode.LATCH
                        }
                        engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = barView)
                        engine.settings = settings.copy(modifierKeyMode = nextMode)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = modeLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentYellow,
                    maxLines = 1
                )
            }
        }

        // MAIN KEYBOARD BODY
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (activeGroup) {
                PortraitKeyboardGroup.ABC_QWERTY -> {
                    AbcCenteredQwertyGroup(
                        engine = engine,
                        isUpperCase = isUpperCase,
                        isShiftActive = isShiftActive,
                        activeModifiers = activeModifiers,
                        modifierMode = settings.modifierKeyMode,
                        onSwitchGroup = { activeGroup = it }
                    )
                }
                PortraitKeyboardGroup.SYMBOLS_123 -> {
                    Symbols123Group(
                        engine = engine,
                        onSwitchGroup = { activeGroup = it }
                    )
                }
                PortraitKeyboardGroup.NAV_ARROWS -> {
                    NavigationAndArrowGroup(
                        engine = engine,
                        isApplePlatform = settings.targetOsPlatform.isApplePlatform
                    )
                }
                PortraitKeyboardGroup.FN_SHORTCUTS -> {
                    FnAndShortcutsGroup(
                        engine = engine,
                        isMobileOrTablet = settings.targetOsPlatform.isMobileOrTablet,
                        isApplePlatform = settings.targetOsPlatform.isApplePlatform
                    )
                }
            }
        }
    }

    if (showTextInputDialog) {
        TextInjectionDialog(
            onDismiss = { showTextInputDialog = false },
            onSendText = { text ->
                engine.sendString(text)
                showTextInputDialog = false
            }
        )
    }
}

