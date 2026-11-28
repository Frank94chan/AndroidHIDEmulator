package io.github.frank94chan.androidhidemulator.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.model.EventPriority
import io.github.frank94chan.androidhidemulator.model.InputPayload
import io.github.frank94chan.androidhidemulator.model.UnifiedEvent
import io.github.frank94chan.androidhidemulator.transport.BluetoothAddressUtils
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
import java.util.Locale

@Composable
fun DiagnosticScreen(
    engine: InputEngine,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val diagnostics by engine.transport.diagnostics.collectAsState()
    val events by engine.recentEvents.collectAsState()
    val stateSnapshot by engine.stateMachine.snapshotFlow.collectAsState()
    val descriptorProfile by engine.transport.activeDescriptorProfile.collectAsState()
    val ledState by engine.transport.keyboardLedState.collectAsState()

    val currentButtons = stateSnapshot.mouseButtons
    val currentKeys = stateSnapshot.keyboardActiveKeys
    val stickLx = stateSnapshot.gamepadLeftStickX
    val stickLy = stateSnapshot.gamepadLeftStickY
    val stickRx = stateSnapshot.gamepadRightStickX
    val stickRy = stateSnapshot.gamepadRightStickY

    fun copyDiagnosticReport() {
        val host = engine.transport.connectedHost.value
        val report = buildString {
            appendLine("=== AndroidHIDEmulator 诊断与自检报告 ===")
            appendLine("设备型号: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("蓝牙连接状态: ${engine.transport.connectionStatus.value}")
            appendLine("受控端主机: ${host?.name ?: "无"} (${BluetoothAddressUtils.maskMacAddress(host?.address, "无")})")
            appendLine("目标系统模式: ${engine.settings.targetOsPlatform.displayName}")
            appendLine("HID描述符模式: ${descriptorProfile.displayName}")
            appendLine("键盘LED回显: Num=${(ledState and 0x01) != 0} Caps=${(ledState and 0x02) != 0} Scroll=${(ledState and 0x04) != 0}")
            appendLine("延迟指标: 最近 ${diagnostics.lastLatencyMs}ms | P50 ${diagnostics.p50LatencyMs}ms | P95 ${diagnostics.p95LatencyMs}ms")
            appendLine("报文统计: 已发送 ${diagnostics.packetsSent} 包 | 失败丢包 ${diagnostics.packetsDropped} 包")
            appendLine("当前活动按键: 鼠标=0x${Integer.toHexString(currentButtons)}, 键盘=${currentKeys.size}键")
            appendLine(String.format(Locale.US, "摇杆状态: L=(%.2f, %.2f), R=(%.2f, %.2f)", stickLx, stickLy, stickRx, stickRy))
            appendLine("最近事件数: ${events.size} 条")
            appendLine("=========================================")
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("HID_Diagnostic", report))
        Toast.makeText(context, "诊断报告已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Top Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.ArrowBack,
                        contentDescription = "返回",
                        tint = TextPrimary
                    )
                }
                Column {
                    Text(
                        text = "输入自检与诊断",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "描述符: ${descriptorProfile.shortLabel} · LED: ${formatLedMask(ledState)}",
                        fontSize = 9.5.sp,
                        color = AccentCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactActionButton(
                    text = "复制报告",
                    icon = AppIcons.ContentCopy,
                    onClick = { copyDiagnosticReport() },
                    isAccent = false
                )
                CompactActionButton(
                    text = "测试全清",
                    icon = AppIcons.Bolt,
                    onClick = {
                        engine.emergencyClearAll()
                        Toast.makeText(context, "已发送全清复位报文", Toast.LENGTH_SHORT).show()
                    },
                    isAccent = true
                )
            }
        }

        // 2. Telemetry Metrics Section
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricCard("最近延迟", "${diagnostics.lastLatencyMs}", "ms", AccentCyan, Modifier.weight(1f))
                MetricCard("P50 延迟", "${diagnostics.p50LatencyMs}", "ms", AccentGreen, Modifier.weight(1f))
                MetricCard("P95 延迟", "${diagnostics.p95LatencyMs}", "ms", AccentYellow, Modifier.weight(1f))
                MetricCard("已发送报文", "${diagnostics.packetsSent}", "pkts", PrimaryBlue, Modifier.weight(1f))
                MetricCard("丢包/失败", "${diagnostics.packetsDropped}", "pkts", if (diagnostics.packetsDropped > 0) AccentRed else TextMuted, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetricCard("最近延迟", "${diagnostics.lastLatencyMs}", "ms", AccentCyan, Modifier.weight(1f))
                    MetricCard("P50 延迟", "${diagnostics.p50LatencyMs}", "ms", AccentGreen, Modifier.weight(1f))
                    MetricCard("P95 延迟", "${diagnostics.p95LatencyMs}", "ms", AccentYellow, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetricCard("已发送数据包", "${diagnostics.packetsSent}", "pkts", PrimaryBlue, Modifier.weight(1f))
                    val dropped = diagnostics.packetsDropped
                    val total = diagnostics.packetsSent + dropped
                    val dropPct = if (total > 0) (dropped.toDouble() / total * 100.0) else 0.0
                    MetricCard(
                        "丢包 / 发送失败",
                        "$dropped",
                        String.format(Locale.US, "(%.1f%%)", dropPct),
                        if (dropped > 0) AccentRed else AccentGreen,
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. State Machine Live Status Tracker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val hasActiveInput = currentButtons != 0 || currentKeys.isNotEmpty() ||
                            stickLx != 0f || stickLy != 0f || stickRx != 0f || stickRy != 0f
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (hasActiveInput) AccentYellow else AccentGreen)
                        )
                        Text(
                            text = "实时状态机追踪 (Fail-Safe Verification)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentYellow
                        )
                    }
                    val isClean = currentButtons == 0 && currentKeys.isEmpty() &&
                        stickLx == 0f && stickLy == 0f && stickRx == 0f && stickRy == 0f
                    Text(
                        text = if (isClean) "● 全释放 (Idle)" else "▲ 正在按压 (Active)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isClean) AccentGreen else AccentCyan
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StateTrackerCell(
                        label = "鼠标按键",
                        value = if (currentButtons == 0) "0x00 (释放)" else String.format(Locale.US, "0x%02X (%s)", currentButtons, describeMouseButtons(currentButtons)),
                        isActive = currentButtons != 0,
                        modifier = Modifier.weight(1f)
                    )
                    StateTrackerCell(
                        label = "键盘当前按压 (6KRO)",
                        value = if (currentKeys.isEmpty()) "0 键 (释放)" else "${currentKeys.size} 键: ${formatKeyCodes(currentKeys)}",
                        isActive = currentKeys.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StateTrackerCell(
                        label = "手柄左摇杆 (LX, LY)",
                        value = String.format(Locale.US, "(%+.2f, %+.2f)", stickLx, stickLy),
                        isActive = stickLx != 0f || stickLy != 0f,
                        modifier = Modifier.weight(1f)
                    )
                    StateTrackerCell(
                        label = "手柄右摇杆 (RX, RY)",
                        value = String.format(Locale.US, "(%+.2f, %+.2f)", stickRx, stickRy),
                        isActive = stickRx != 0f || stickRy != 0f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Interactive Self-Test Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "快速交互自检:",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AccentCyan
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SelfTestButton("🖱️ 点按左键") {
                        engine.pulseMouseButton(HidConstants.MOUSE_BTN_LEFT)
                    }
                    SelfTestButton("🖱️ 点按右键") {
                        engine.pulseMouseButton(HidConstants.MOUSE_BTN_RIGHT)
                    }
                    SelfTestButton("📜 模拟滚轮") {
                        engine.sendMouseWheel(2f, 0f)
                    }
                    SelfTestButton("⌨️ 模拟[A]键") {
                        engine.sendKeyStroke(HidConstants.KEY_A)
                    }
                }
            }
        }

        // 5. Unified Event Stream Header + Clear Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "统一事件流 (Unified Event Stream)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentCyan
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AccentCyan.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "最近 ${events.size} 条",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentCyan
                    )
                }
            }

            if (events.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DarkSurfaceVariant)
                        .border(0.5.dp, DarkBorder, RoundedCornerShape(6.dp))
                        .clickable { engine.clearRecentEvents() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.DeleteSweep,
                        contentDescription = "清空事件流",
                        tint = TextMuted,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(text = "清空", fontSize = 9.5.sp, color = TextMuted)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(DarkSurface)
                .border(1.dp, DarkBorder, RoundedCornerShape(8.dp))
        ) {
            EventTableHeader()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                if (events.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "暂无事件产生，点击上方自检按钮或滑动控件即可捕获事件流。",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }
                } else {
                    items(events, key = { it.sequence }) { event ->
                        EventItemRow(event = event)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isAccent: Boolean = false
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isAccent) AccentRed.copy(alpha = 0.2f) else DarkSurface)
            .border(
                1.dp,
                if (isAccent) AccentRed else DarkBorder,
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isAccent) AccentRed else TextPrimary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isAccent) AccentRed else TextPrimary
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    unit: String = "",
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(DarkSurface)
            .border(1.dp, DarkBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 9.5.sp,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    maxLines = 1
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        fontSize = 10.sp,
                        color = color.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StateTrackerCell(
    label: String,
    value: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isActive) PrimaryBlue.copy(alpha = 0.12f) else DarkSurfaceVariant)
            .border(
                1.dp,
                if (isActive) PrimaryBlue.copy(alpha = 0.4f) else DarkBorder.copy(alpha = 0.5f),
                RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = TextMuted,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 10.5.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                fontFamily = FontFamily.Monospace,
                color = if (isActive) TextPrimary else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelfTestButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(DarkSurfaceVariant)
            .border(0.5.dp, DarkBorder, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = TextPrimary
        )
    }
}

@Composable
private fun EventTableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            .background(DarkSurfaceVariant.copy(alpha = 0.7f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "序号",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextMuted,
            modifier = Modifier.width(36.dp)
        )
        Text(
            text = "事件类型",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextMuted,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = "负载参数详情 (Payload)",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextMuted,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
        )
        Text(
            text = "等级",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextMuted,
            modifier = Modifier.width(26.dp)
        )
    }
}

@Composable
private fun EventItemRow(event: UnifiedEvent) {
    val priorityColor = when (event.priority) {
        EventPriority.P0_CRITICAL -> AccentRed
        EventPriority.P1_RELIABLE -> AccentGreen
        EventPriority.P2_COALESCING -> PrimaryBlue
        EventPriority.P3_DISCARDABLE -> TextMuted
    }

    val payloadDesc = when (val p = event.payload) {
        is InputPayload.PointerMotion -> String.format(Locale.US, "dx=%+.1f dy=%+.1f btn=%d", p.dx, p.dy, p.buttons)
        is InputPayload.KeyAction -> String.format(Locale.US, "usage=0x%02X mod=0x%02X dn=%b", p.hidUsage, p.modifiers, p.isDown)
        is InputPayload.ButtonAction -> String.format(Locale.US, "code=0x%02X dn=%b", p.buttonCode, p.isDown)
        is InputPayload.ScrollMotion -> String.format(Locale.US, "v=%+.1f h=%+.1f", p.v, p.h)
        is InputPayload.GamepadAxes -> String.format(Locale.US, "lx=%+.2f ly=%+.2f rx=%+.2f ry=%+.2f", p.leftX, p.leftY, p.rightX, p.rightY)
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = String.format(Locale.US, "#%03d", event.sequence % 1000),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = TextMuted,
            modifier = Modifier.width(36.dp),
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(96.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(priorityColor.copy(alpha = 0.15f))
                .border(0.5.dp, priorityColor.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                .padding(vertical = 1.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = event.type.name,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = priorityColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = payloadDesc,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        )
        Box(
            modifier = Modifier
                .width(26.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(priorityColor.copy(alpha = 0.2f))
                .padding(vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = event.priority.name.take(2),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = priorityColor
            )
        }
    }
}

private fun describeMouseButtons(buttons: Int): String {
    val list = mutableListOf<String>()
    if (buttons and 1 != 0) list.add("左")
    if (buttons and 2 != 0) list.add("右")
    if (buttons and 4 != 0) list.add("中")
    if (buttons and 8 != 0) list.add("退")
    if (buttons and 16 != 0) list.add("进")
    return if (list.isEmpty()) "释放" else list.joinToString("+")
}

private fun formatKeyCodes(keys: Set<Int>): String {
    if (keys.isEmpty()) return "无"
    return keys.joinToString(",") { String.format(Locale.US, "0x%02X", it) }
}

private fun formatLedMask(mask: Int): String {
    val active = buildList {
        if ((mask and 0x01) != 0) add("Num")
        if ((mask and 0x02) != 0) add("Caps")
        if ((mask and 0x04) != 0) add("Scr")
    }
    return if (active.isEmpty()) "全灭" else active.joinToString("+")
}
