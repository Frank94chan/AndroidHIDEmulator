package io.github.frank94chan.androidhidemulator.ui.keyboard

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.model.ModifierKeyMode
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBackground
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary

@Composable
internal fun DirectSymbolButton(
    spec: DirectSymbolSpec,
    engine: InputEngine,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(DarkSurfaceVariant)
            .border(1.dp, DarkBorder, RoundedCornerShape(6.dp))
            .clickable {
                engine.haptics.performKeyboardHaptic(isSpecial = false, isDown = true, view = view)
                val extraMod = if (spec.needsShift) HidConstants.MOD_LSHIFT else 0
                engine.sendKeyStroke(spec.usage, extraMod)
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = spec.symbol,
            color = if (spec.needsShift) AccentYellow else TextPrimary,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
internal fun ActionShortcutTile(
    label: String,
    engine: InputEngine,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(DarkSurfaceVariant)
            .border(1.dp, DarkBorder, RoundedCornerShape(7.dp))
            .clickable {
                engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                onClick()
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            color = AccentCyan,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun KeyButton(
    text: String,
    usage: Int,
    engine: InputEngine,
    modifier: Modifier = Modifier,
    shiftText: String? = null,
    isShiftActive: Boolean = false,
    isSpecial: Boolean = false,
    hasHomingBump: Boolean = false
) {
    var isPressed by remember { mutableStateOf(false) }
    var pressedPointerId by remember { mutableStateOf<Int?>(null) }
    val view = LocalView.current

    DisposableEffect(usage) {
        onDispose {
            if (isPressed) {
                isPressed = false
                pressedPointerId = null
                engine.sendKeyboardKey(usage, false)
            }
        }
    }

    val bgColor = if (isPressed) PrimaryBlue else if (isSpecial) DarkSurfaceVariant else DarkBackground
    val borderColor = if (isPressed) AccentCyan else if (hasHomingBump) PrimaryBlue.copy(alpha = 0.7f) else DarkBorder

    Box(
        modifier = modifier
            .graphicsLayer {
                val scale = if (isPressed) 0.95f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pressedPointerId = event.getPointerId(0)
                        isPressed = true
                        val heavyKey = isSpecial || usage == HidConstants.KEY_SPACE
                        engine.haptics.performKeyboardHaptic(isSpecial = heavyKey, isDown = true, view = view)
                        engine.sendKeyboardKey(usage, true)
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (pressedPointerId == null) {
                            val idx = event.actionIndex
                            pressedPointerId = event.getPointerId(idx)
                            isPressed = true
                            val heavyKey = isSpecial || usage == HidConstants.KEY_SPACE
                            engine.haptics.performKeyboardHaptic(isSpecial = heavyKey, isDown = true, view = view)
                            engine.sendKeyboardKey(usage, true)
                        }
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        val removedIdx = event.actionIndex
                        val liftedPointerId = event.getPointerId(removedIdx)
                        if (liftedPointerId == pressedPointerId) {
                            pressedPointerId = null
                            if (isPressed) {
                                isPressed = false
                                engine.haptics.performKeyboardHaptic(isSpecial = isSpecial, isDown = false, view = view)
                                engine.sendKeyboardKey(usage, false)
                            }
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        pressedPointerId = null
                        if (isPressed) {
                            isPressed = false
                            engine.haptics.performKeyboardHaptic(isSpecial = isSpecial, isDown = false, view = view)
                            engine.sendKeyboardKey(usage, false)
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        pressedPointerId = null
                        if (isPressed) {
                            isPressed = false
                            engine.sendKeyboardKey(usage, false)
                        }
                    }
                }
                true
            }
            .padding(horizontal = 2.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (shiftText != null) {
            Text(
                text = shiftText,
                color = if (isShiftActive) AccentYellow else TextMuted,
                fontSize = 9.5.sp,
                fontWeight = if (isShiftActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 2.dp)
            )
            Text(
                text = if (isShiftActive) shiftText else text,
                color = if (isPressed) TextPrimary else if (isShiftActive) AccentYellow else TextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else {
            val dynamicFontSize = when {
                text.length == 1 -> 17.5.sp
                text.length <= 3 -> 13.sp
                else -> 12.sp
            }
            Text(
                text = text,
                color = if (isPressed) TextPrimary else if (isSpecial) AccentCyan else TextPrimary,
                fontSize = dynamicFontSize,
                fontWeight = if (isSpecial || isPressed || hasHomingBump || text.length == 1) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (hasHomingBump) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .size(width = 10.dp, height = 2.dp)
                    .background(AccentCyan.copy(alpha = 0.85f), RoundedCornerShape(1.dp))
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ModifierToggleButton(
    label: String,
    modMask: Int,
    isActive: Boolean,
    modifierMode: ModifierKeyMode,
    engine: InputEngine,
    modifier: Modifier = Modifier
) {
    var heldPointerId by remember { mutableStateOf<Int?>(null) }
    val view = LocalView.current
    val bgColor = if (isActive) AccentYellow else DarkSurfaceVariant

    DisposableEffect(modMask, modifierMode) {
        onDispose {
            if (heldPointerId != null) {
                heldPointerId = null
                if (modifierMode == ModifierKeyMode.HOLD) {
                    engine.setModifierHold(modMask, false)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, if (isActive) AccentYellow else DarkBorder, RoundedCornerShape(6.dp))
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        heldPointerId = event.getPointerId(0)
                        engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                        if (modifierMode == ModifierKeyMode.HOLD) {
                            engine.setModifierHold(modMask, true)
                        } else {
                            engine.toggleModifier(modMask)
                        }
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (heldPointerId == null) {
                            heldPointerId = event.getPointerId(event.actionIndex)
                            engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                            if (modifierMode == ModifierKeyMode.HOLD) {
                                engine.setModifierHold(modMask, true)
                            } else {
                                engine.toggleModifier(modMask)
                            }
                        }
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        val removedIdx = event.actionIndex
                        val liftedPointerId = event.getPointerId(removedIdx)
                        if (liftedPointerId == heldPointerId) {
                            heldPointerId = null
                            if (modifierMode == ModifierKeyMode.HOLD) {
                                engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = false, view = view)
                                engine.setModifierHold(modMask, false)
                            }
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        heldPointerId = null
                        if (modifierMode == ModifierKeyMode.HOLD) {
                            engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = false, view = view)
                            engine.setModifierHold(modMask, false)
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        heldPointerId = null
                        if (modifierMode == ModifierKeyMode.HOLD) {
                            engine.setModifierHold(modMask, false)
                        }
                    }
                }
                true
            }
            .padding(horizontal = 3.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isActive) DarkBackground else TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

