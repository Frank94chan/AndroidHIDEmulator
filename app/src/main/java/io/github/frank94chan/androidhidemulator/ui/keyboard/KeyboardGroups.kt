package io.github.frank94chan.androidhidemulator.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.model.ModifierKeyMode
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary

@Composable
internal fun ColumnScope.AbcCenteredQwertyGroup(
    engine: InputEngine,
    isUpperCase: Boolean,
    isShiftActive: Boolean,
    activeModifiers: Int,
    modifierMode: ModifierKeyMode,
    onSwitchGroup: (PortraitKeyboardGroup) -> Unit
) {
    val view = LocalView.current

    Row(
        modifier = Modifier.fillMaxWidth().weight(0.92f),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val numbers = listOf(
            Triple("1", "!", HidConstants.KEY_1),
            Triple("2", "@", HidConstants.KEY_2),
            Triple("3", "#", HidConstants.KEY_3),
            Triple("4", "$", HidConstants.KEY_4),
            Triple("5", "%", HidConstants.KEY_5),
            Triple("6", "^", HidConstants.KEY_6),
            Triple("7", "&", HidConstants.KEY_7),
            Triple("8", "*", HidConstants.KEY_8),
            Triple("9", "(", HidConstants.KEY_9),
            Triple("0", ")", HidConstants.KEY_0)
        )
        numbers.forEach { (num, sym, code) ->
            KeyButton(
                text = num,
                shiftText = sym,
                isShiftActive = isShiftActive,
                usage = code,
                engine = engine,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1.05f),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val rowQ = listOf(
            "Q" to HidConstants.KEY_Q, "W" to HidConstants.KEY_W, "E" to HidConstants.KEY_E,
            "R" to HidConstants.KEY_R, "T" to HidConstants.KEY_T, "Y" to HidConstants.KEY_Y,
            "U" to HidConstants.KEY_U, "I" to HidConstants.KEY_I, "O" to HidConstants.KEY_O,
            "P" to HidConstants.KEY_P
        )
        rowQ.forEach { (letter, code) ->
            KeyButton(
                text = if (isUpperCase) letter else letter.lowercase(),
                usage = code,
                engine = engine,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1.05f),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Spacer(modifier = Modifier.weight(0.5f).fillMaxHeight())
        val rowA = listOf(
            "A" to HidConstants.KEY_A, "S" to HidConstants.KEY_S, "D" to HidConstants.KEY_D,
            "F" to HidConstants.KEY_F, "G" to HidConstants.KEY_G, "H" to HidConstants.KEY_H,
            "J" to HidConstants.KEY_J, "K" to HidConstants.KEY_K, "L" to HidConstants.KEY_L
        )
        rowA.forEach { (letter, code) ->
            KeyButton(
                text = if (isUpperCase) letter else letter.lowercase(),
                usage = code,
                engine = engine,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                hasHomingBump = (letter == "F" || letter == "J")
            )
        }
        Spacer(modifier = Modifier.weight(0.5f).fillMaxHeight())
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1.05f),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ModifierToggleButton(
            label = "⇧ Shift",
            modMask = HidConstants.MOD_LSHIFT,
            isActive = (activeModifiers and HidConstants.MOD_LSHIFT) != 0,
            modifierMode = modifierMode,
            engine = engine,
            modifier = Modifier.weight(1.5f).fillMaxHeight()
        )
        val rowZ = listOf(
            "Z" to HidConstants.KEY_Z, "X" to HidConstants.KEY_X, "C" to HidConstants.KEY_C,
            "V" to HidConstants.KEY_V, "B" to HidConstants.KEY_B, "N" to HidConstants.KEY_N,
            "M" to HidConstants.KEY_M
        )
        rowZ.forEach { (letter, code) ->
            KeyButton(
                text = if (isUpperCase) letter else letter.lowercase(),
                usage = code,
                engine = engine,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        KeyButton(
            text = "⌫",
            usage = HidConstants.KEY_BACKSPACE,
            engine = engine,
            modifier = Modifier.weight(1.5f).fillMaxHeight(),
            isSpecial = true
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1.08f),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1.35f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .background(DarkSurfaceVariant)
                .border(1.dp, AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                .clickable {
                    engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                    onSwitchGroup(PortraitKeyboardGroup.SYMBOLS_123)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "?123",
                color = AccentCyan,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        KeyButton(
            text = ",",
            shiftText = "<",
            isShiftActive = isShiftActive,
            usage = HidConstants.KEY_COMMA,
            engine = engine,
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        )

        KeyButton(
            text = "Space 空格",
            usage = HidConstants.KEY_SPACE,
            engine = engine,
            modifier = Modifier.weight(3.6f).fillMaxHeight()
        )

        KeyButton(
            text = ".",
            shiftText = ">",
            isShiftActive = isShiftActive,
            usage = HidConstants.KEY_PERIOD,
            engine = engine,
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        )

        KeyButton(
            text = "←",
            usage = HidConstants.KEY_LEFT_ARROW,
            engine = engine,
            modifier = Modifier.weight(0.85f).fillMaxHeight(),
            isSpecial = true
        )
        KeyButton(
            text = "→",
            usage = HidConstants.KEY_RIGHT_ARROW,
            engine = engine,
            modifier = Modifier.weight(0.85f).fillMaxHeight(),
            isSpecial = true
        )

        KeyButton(
            text = "↵ 回车",
            usage = HidConstants.KEY_ENTER,
            engine = engine,
            modifier = Modifier.weight(1.65f).fillMaxHeight(),
            isSpecial = true
        )
    }
}

@Composable
internal fun ColumnScope.Symbols123Group(
    engine: InputEngine,
    onSwitchGroup: (PortraitKeyboardGroup) -> Unit
) {
    val view = LocalView.current

    val row1 = listOf(
        DirectSymbolSpec("!", HidConstants.KEY_1, needsShift = true),
        DirectSymbolSpec("@", HidConstants.KEY_2, needsShift = true),
        DirectSymbolSpec("#", HidConstants.KEY_3, needsShift = true),
        DirectSymbolSpec("$", HidConstants.KEY_4, needsShift = true),
        DirectSymbolSpec("%", HidConstants.KEY_5, needsShift = true),
        DirectSymbolSpec("^", HidConstants.KEY_6, needsShift = true),
        DirectSymbolSpec("&", HidConstants.KEY_7, needsShift = true),
        DirectSymbolSpec("*", HidConstants.KEY_8, needsShift = true),
        DirectSymbolSpec("(", HidConstants.KEY_9, needsShift = true),
        DirectSymbolSpec(")", HidConstants.KEY_0, needsShift = true)
    )

    val row2 = listOf(
        DirectSymbolSpec("-", HidConstants.KEY_MINUS, needsShift = false),
        DirectSymbolSpec("_", HidConstants.KEY_MINUS, needsShift = true),
        DirectSymbolSpec("=", HidConstants.KEY_EQUALS, needsShift = false),
        DirectSymbolSpec("+", HidConstants.KEY_EQUALS, needsShift = true),
        DirectSymbolSpec("[", HidConstants.KEY_LEFT_BRACKET, needsShift = false),
        DirectSymbolSpec("]", HidConstants.KEY_RIGHT_BRACKET, needsShift = false),
        DirectSymbolSpec("{", HidConstants.KEY_LEFT_BRACKET, needsShift = true),
        DirectSymbolSpec("}", HidConstants.KEY_RIGHT_BRACKET, needsShift = true),
        DirectSymbolSpec("\\", HidConstants.KEY_BACKSLASH, needsShift = false),
        DirectSymbolSpec("|", HidConstants.KEY_BACKSLASH, needsShift = true)
    )

    val row3 = listOf(
        DirectSymbolSpec("`", HidConstants.KEY_GRAVE, needsShift = false),
        DirectSymbolSpec("~", HidConstants.KEY_GRAVE, needsShift = true),
        DirectSymbolSpec(";", HidConstants.KEY_SEMICOLON, needsShift = false),
        DirectSymbolSpec(":", HidConstants.KEY_SEMICOLON, needsShift = true),
        DirectSymbolSpec("'", HidConstants.KEY_APOSTROPHE, needsShift = false),
        DirectSymbolSpec("\"", HidConstants.KEY_APOSTROPHE, needsShift = true),
        DirectSymbolSpec("<", HidConstants.KEY_COMMA, needsShift = true),
        DirectSymbolSpec(">", HidConstants.KEY_PERIOD, needsShift = true),
        DirectSymbolSpec("/", HidConstants.KEY_SLASH, needsShift = false),
        DirectSymbolSpec("?", HidConstants.KEY_SLASH, needsShift = true)
    )

    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val row1Nums = listOf(
            "1" to HidConstants.KEY_1, "2" to HidConstants.KEY_2, "3" to HidConstants.KEY_3,
            "4" to HidConstants.KEY_4, "5" to HidConstants.KEY_5, "6" to HidConstants.KEY_6,
            "7" to HidConstants.KEY_7, "8" to HidConstants.KEY_8, "9" to HidConstants.KEY_9,
            "0" to HidConstants.KEY_0
        )
        row1Nums.forEach { (num, usage) ->
            KeyButton(
                text = num,
                usage = usage,
                engine = engine,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }

    listOf(row1, row2, row3).forEach { symRow ->
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            symRow.forEach { spec ->
                DirectSymbolButton(
                    spec = spec,
                    engine = engine,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1.08f),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1.45f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .background(PrimaryBlue)
                .clickable {
                    engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                    onSwitchGroup(PortraitKeyboardGroup.ABC_QWERTY)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "ABC 字母",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .background(DarkSurfaceVariant)
                .border(1.dp, DarkBorder, RoundedCornerShape(7.dp))
                .clickable {
                    engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                    onSwitchGroup(PortraitKeyboardGroup.NAV_ARROWS)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "方向/编辑",
                color = AccentCyan,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        DirectSymbolButton(
            spec = DirectSymbolSpec(",", HidConstants.KEY_COMMA, false),
            engine = engine,
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        )

        KeyButton(
            text = "Space 空格",
            usage = HidConstants.KEY_SPACE,
            engine = engine,
            modifier = Modifier.weight(2.85f).fillMaxHeight()
        )

        DirectSymbolButton(
            spec = DirectSymbolSpec(".", HidConstants.KEY_PERIOD, false),
            engine = engine,
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        )

        KeyButton(
            text = "⌫",
            usage = HidConstants.KEY_BACKSPACE,
            engine = engine,
            modifier = Modifier.weight(1.25f).fillMaxHeight(),
            isSpecial = true
        )

        KeyButton(
            text = "↵ 回车",
            usage = HidConstants.KEY_ENTER,
            engine = engine,
            modifier = Modifier.weight(1.5f).fillMaxHeight(),
            isSpecial = true
        )
    }
}

@Composable
internal fun ColumnScope.NavigationAndArrowGroup(
    engine: InputEngine,
    isApplePlatform: Boolean
) {
    val primaryMod = if (isApplePlatform) HidConstants.MOD_LGUI else HidConstants.MOD_LCTRL
    val modPrefix = if (isApplePlatform) "⌘+" else "Ctrl+"

    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KeyButton("Home", HidConstants.KEY_HOME, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
                KeyButton("PgUp", HidConstants.KEY_PAGE_UP, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
                KeyButton("Ins", HidConstants.KEY_INSERT, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KeyButton("End", HidConstants.KEY_END, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
                KeyButton("PgDn", HidConstants.KEY_PAGE_DOWN, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
                KeyButton("Del", HidConstants.KEY_DELETE, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ActionShortcutTile("${modPrefix}Z 撤销", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendKeyStroke(HidConstants.KEY_Z, primaryMod)
                }
                ActionShortcutTile("${modPrefix}C 复制", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendKeyStroke(HidConstants.KEY_C, primaryMod)
                }
                ActionShortcutTile("${modPrefix}V 粘贴", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendKeyStroke(HidConstants.KEY_V, primaryMod)
                }
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KeyButton("⌫ Back", HidConstants.KEY_BACKSPACE, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
                KeyButton("Space", HidConstants.KEY_SPACE, engine, Modifier.weight(1f).fillMaxHeight())
                KeyButton("↵ Enter", HidConstants.KEY_ENTER, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
            }
        }

        androidx.compose.foundation.layout.Column(
            modifier = Modifier.weight(1.05f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ActionShortcutTile("▲ 滚轮上", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendMouseWheel(-3f)
                }
                KeyButton("↑", HidConstants.KEY_UP_ARROW, engine, Modifier.weight(1.15f).fillMaxHeight(), isSpecial = true)
                ActionShortcutTile("▼ 滚轮下", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendMouseWheel(3f)
                }
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1.15f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KeyButton("←", HidConstants.KEY_LEFT_ARROW, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
                KeyButton("↓", HidConstants.KEY_DOWN_ARROW, engine, Modifier.weight(1.15f).fillMaxHeight(), isSpecial = true)
                KeyButton("→", HidConstants.KEY_RIGHT_ARROW, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
            }
            Row(modifier = Modifier.fillMaxWidth().weight(0.92f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ActionShortcutTile("${modPrefix}A 全选", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendKeyStroke(HidConstants.KEY_A, primaryMod)
                }
                ActionShortcutTile("${modPrefix}X 剪切", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendKeyStroke(HidConstants.KEY_X, primaryMod)
                }
                ActionShortcutTile("${modPrefix}F 查找", engine, Modifier.weight(1f).fillMaxHeight()) {
                    engine.sendKeyStroke(HidConstants.KEY_F, primaryMod)
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.FnAndShortcutsGroup(
    engine: InputEngine,
    isMobileOrTablet: Boolean,
    isApplePlatform: Boolean
) {
    val primaryMod = if (isApplePlatform) HidConstants.MOD_LGUI else HidConstants.MOD_LCTRL
    val modPrefix = if (isApplePlatform) "⌘+" else "Ctrl+"

    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            "F1" to HidConstants.KEY_F1, "F2" to HidConstants.KEY_F2, "F3" to HidConstants.KEY_F3,
            "F4" to HidConstants.KEY_F4, "F5" to HidConstants.KEY_F5, "F6" to HidConstants.KEY_F6
        ).forEach { (label, code) ->
            KeyButton(label, code, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            "F7" to HidConstants.KEY_F7, "F8" to HidConstants.KEY_F8, "F9" to HidConstants.KEY_F9,
            "F10" to HidConstants.KEY_F10, "F11" to HidConstants.KEY_F11, "F12" to HidConstants.KEY_F12
        ).forEach { (label, code) ->
            KeyButton(label, code, engine, Modifier.weight(1f).fillMaxHeight(), isSpecial = true)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ActionShortcutTile(
            label = if (isMobileOrTablet) "● 主屏幕" else if (isApplePlatform) "⌘+F3 桌面" else "Win+D 桌面",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) { engine.performNavigateHome() }

        ActionShortcutTile(
            label = if (isMobileOrTablet) "◀ 系统返回" else "Alt+← 返回",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) { engine.performNavigateBack() }

        ActionShortcutTile(
            label = if (isMobileOrTablet) "■ 多任务" else if (isApplePlatform) "⌘+Tab 切换" else "Alt+Tab 切换",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) { engine.performAppSwitch() }

        ActionShortcutTile(
            label = "⌨️ 软键盘/输入法",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) { engine.performToggleSoftKeyboard() }
    }

    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ActionShortcutTile(
            label = "🔍 全局搜索",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) { engine.performSystemSearch() }

        ActionShortcutTile(
            label = "📸 系统截屏",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) { engine.performScreenshot() }

        ActionShortcutTile(
            label = if (isMobileOrTablet) "${modPrefix}S 保存" else "Alt+F4 关闭",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            if (isMobileOrTablet) {
                engine.sendKeyStroke(HidConstants.KEY_S, primaryMod)
            } else {
                engine.sendKeyStroke(HidConstants.KEY_F4, HidConstants.MOD_LALT)
            }
        }

        ActionShortcutTile(
            label = if (isMobileOrTablet) "🔒 一键锁屏" else "任务管理器",
            engine = engine,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            if (isMobileOrTablet) {
                engine.performLockScreen()
            } else {
                engine.sendKeyStroke(HidConstants.KEY_ESCAPE, HidConstants.MOD_LCTRL or HidConstants.MOD_LSHIFT)
            }
        }
    }
}

