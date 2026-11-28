package io.github.frank94chan.androidhidemulator.ui.screens

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.HostDeviceCategory
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import io.github.frank94chan.androidhidemulator.model.TargetOsPlatform
import io.github.frank94chan.androidhidemulator.transport.BluetoothAddressUtils
import io.github.frank94chan.androidhidemulator.transport.TransportAdapter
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
fun DeviceManagerScreen(
    transport: TransportAdapter,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    engine: InputEngine? = null
) {
    BackHandler(onBack = onBack)

    val connectionStatus by transport.connectionStatus.collectAsState()
    val connectedHost by transport.connectedHost.collectAsState()
    val pairedHosts by transport.pairedHosts.collectAsState()
    val rawDiscoveredHosts by transport.discoveredHosts.collectAsState()
    val discoveredHosts = remember(rawDiscoveredHosts) {
        rawDiscoveredHosts.filter { host ->
            val n = host.name.trim()
            n.isNotEmpty() &&
                !n.equals("unknown", ignoreCase = true) &&
                !n.equals("unknown device", ignoreCase = true) &&
                n != "未知设备"
        }
    }
    val isScanning by transport.isScanning.collectAsState()
    val diagnostics by transport.diagnostics.collectAsState()
    val activeDescriptorProfile by transport.activeDescriptorProfile.collectAsState()
    val settingsState = engine?.settingsFlow?.collectAsState()
    val currentSettings = settingsState?.value

    var connectingAddress by remember { mutableStateOf<String?>(null) }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_CANCELED) {
            transport.clearLastError()
        }
    }

    DisposableEffect(transport) {
        onDispose {
            if (transport.isScanning.value) {
                transport.stopDiscovery()
            }
        }
    }

    LaunchedEffect(connectionStatus) {
        if (connectionStatus != HidConnectionStatus.CONNECTING && connectingAddress != null) {
            connectingAddress = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = AppIcons.ArrowBack, contentDescription = "返回", tint = TextPrimary)
                }
                Text(
                    "受控端与多平台蓝牙管理",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isScanning) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = AccentCyan, strokeWidth = 2.dp)
                    TextButton(onClick = { transport.stopDiscovery() }) {
                        Text("停止扫描", fontSize = 12.sp, color = AccentRed)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { transport.startDiscovery() },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = AppIcons.BluetoothSearching, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" 扫描新设备", fontSize = 12.sp)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkSurfaceVariant)
                        .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Bluetooth,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "本机蓝牙名称: ${transport.localDeviceName}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "当前描述符: ${activeDescriptorProfile.displayName}",
                                    fontSize = 11.sp,
                                    color = AccentCyan
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                    putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 180)
                                }
                                discoverableLauncher.launch(intent)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(" 设为可被发现", fontSize = 11.sp)
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkSurface)
                        .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (engine != null && currentSettings != null) {
                        Text(
                            text = "① 选择受控端系统类型 (自动匹配系统导航键与快捷键)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentCyan
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TargetOsPlatform.entries.forEach { os ->
                                val selected = currentSettings.targetOsPlatform == os
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) PrimaryBlue else DarkSurfaceVariant)
                                        .border(1.dp, if (selected) AccentCyan else DarkBorder, RoundedCornerShape(8.dp))
                                        .clickable {
                                            val recommendedProfile = when {
                                                os == TargetOsPlatform.IOS_IPADOS &&
                                                    currentSettings.hidDescriptorProfile == HidDescriptorProfile.COMBO_ALL ->
                                                    HidDescriptorProfile.IOS_COMPAT
                                                os != TargetOsPlatform.IOS_IPADOS &&
                                                    currentSettings.hidDescriptorProfile == HidDescriptorProfile.IOS_COMPAT ->
                                                    HidDescriptorProfile.COMBO_ALL
                                                else -> currentSettings.hidDescriptorProfile
                                            }
                                            engine.settings = currentSettings.copy(
                                                targetOsPlatform = os,
                                                hidDescriptorProfile = recommendedProfile
                                            )
                                        }
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = os.shortLabel,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) TextPrimary else TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "② 蓝牙 HID 硬件描述符模式 (解决 iOS 拒连与手机软键盘消失)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentYellow
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HidDescriptorProfile.entries.forEach { profile ->
                            val selected = activeDescriptorProfile == profile
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) AccentGreen.copy(alpha = 0.22f) else DarkSurfaceVariant)
                                    .border(1.dp, if (selected) AccentGreen else DarkBorder, RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (engine != null && currentSettings != null) {
                                            engine.settings = currentSettings.copy(hidDescriptorProfile = profile)
                                        } else {
                                            transport.setDescriptorProfile(profile)
                                        }
                                    }
                                    .padding(vertical = 7.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.shortLabel,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) AccentGreen else TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Text(
                        text = "当前模式说明：${activeDescriptorProfile.summary}（注：切换描述符模式后，若受控端曾配对过，请先在受控端忽略本机再重新配对）",
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                }
            }

            diagnostics.lastError?.let { errorText ->
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AccentRed.copy(alpha = 0.12f))
                            .border(1.dp, AccentRed.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Warning,
                                contentDescription = "提示",
                                tint = AccentRed,
                                modifier = Modifier.size(18.dp).padding(top = 2.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "连接提示 / 状态",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentRed
                                )
                                Text(
                                    text = errorText,
                                    fontSize = 11.sp,
                                    color = TextPrimary
                                )
                            }
                            IconButton(
                                onClick = { transport.clearLastError() },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "关闭",
                                    tint = TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (connectionStatus == HidConnectionStatus.CONNECTING) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkSurfaceVariant)
                            .border(1.dp, AccentYellow.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentYellow)
                        Text(
                            text = "正在建立蓝牙HID通道，请稍候...",
                            fontSize = 12.sp,
                            color = AccentYellow,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (connectedHost != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DarkSurface)
                            .border(1.5.dp, AccentGreen, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = categoryIcon(connectedHost?.category ?: HostDeviceCategory.UNKNOWN),
                                    contentDescription = null,
                                    tint = AccentGreen,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        connectedHost?.name?.ifBlank { "未知主机" } ?: "未知主机",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        "${connectedHost?.category?.label ?: "蓝牙主机"} · ${BluetoothAddressUtils.maskMacAddress(connectedHost?.address)}",
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                    Text("已建立蓝牙HID通道 (已连接)", fontSize = 11.sp, color = AccentGreen)
                                }
                            }
                            Button(
                                onClick = { transport.disconnect() },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("断开连接", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "已配对的受控端 (${pairedHosts.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentCyan
                    )
                    IconButton(
                        onClick = { transport.refreshPairedDevices() },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Refresh,
                            contentDescription = "刷新已配对列表",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (pairedHosts.isEmpty()) {
                item {
                    Text(
                        "暂无已配对受控端。请点击上方「设为可被发现」，然后在电脑、另一台 Android 手机或 iPhone/iPad 的蓝牙设置中搜索本机配对。",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
            } else {
                items(pairedHosts, key = { "paired_${it.address}" }) { host ->
                    val isConnected = host.address == connectedHost?.address
                    val isThisConnecting = connectionStatus == HidConnectionStatus.CONNECTING && connectingAddress == host.address
                    HostItemCard(
                        host = host,
                        isConnected = isConnected,
                        isConnecting = isThisConnecting,
                        anyConnecting = connectionStatus == HidConnectionStatus.CONNECTING,
                        onConnect = {
                            connectingAddress = host.address
                            transport.connect(host.address)
                        }
                    )
                }
            }

            if (discoveredHosts.isNotEmpty()) {
                item {
                    Text(
                        "附近发现的蓝牙设备 (${discoveredHosts.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentYellow,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(discoveredHosts, key = { "disc_${it.address}" }) { host ->
                    val isThisConnecting = connectionStatus == HidConnectionStatus.CONNECTING && connectingAddress == host.address
                    HostItemCard(
                        host = host,
                        isConnected = false,
                        isConnecting = isThisConnecting,
                        anyConnecting = connectionStatus == HidConnectionStatus.CONNECTING,
                        onConnect = {
                            connectingAddress = host.address
                            transport.connect(host.address)
                        }
                    )
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DarkSurfaceVariant)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("💡 电脑 / Android / iOS 全平台连接指南", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(
                            "1. 【控制另一台 Android 手机 / 平板 / TV】：上方选择「Android」；若需要打字+鼠标+手柄选「全功能四合一」；若只想当鼠标/刷短视频遥控器且希望受控手机正常弹出屏幕输入法，请选「纯鼠媒(保输入法)」。点击「设为可被发现」，在受控 Android 蓝牙中点击本机即可自动出现鼠标光标。",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                        Text(
                            "2. 【控制 iPhone / iPad (iOS / iPadOS)】：① 上方选择「iOS/iPad」（自动切换为「iOS 键鼠兼容」描述符，也可切换为「纯鼠媒」）；② 点击「设为可被发现」，务必从 iPhone/iPad 的「设置 -> 蓝牙 -> 其他设备」中主动点击本机配对；③ 在 iPhone 上使用鼠标光标与刷视频滑动，请开启 iPhone「设置 -> 辅助功能 -> 触控 -> 辅助触控 (AssistiveTouch)」；在 iPadOS 13.4+ 上光标原生自动显示。",
                            fontSize = 11.sp,
                            color = AccentCyan
                        )
                        Text(
                            "3. 【重要排查：切换模式后不生效或秒断】：操作系统会在首次配对时永久缓存蓝牙 HID 描述符。每当切换「HID 描述符模式」或此前曾以普通音频/文件传输配对过时，请先在受控端蓝牙设置中【忽略此设备 / 取消配对】，再重新搜索配对！",
                            fontSize = 11.sp,
                            color = AccentYellow
                        )
                    }
                }
            }
        }
    }
}

private fun categoryIcon(category: HostDeviceCategory): ImageVector = when (category) {
    HostDeviceCategory.COMPUTER -> AppIcons.Computer
    HostDeviceCategory.PHONE_TABLET -> AppIcons.Smartphone
    HostDeviceCategory.TV_DISPLAY -> AppIcons.Tv
    HostDeviceCategory.UNKNOWN -> AppIcons.Computer
}

@Composable
private fun HostItemCard(
    host: HostDeviceInfo,
    isConnected: Boolean,
    isConnecting: Boolean,
    anyConnecting: Boolean,
    onConnect: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DarkSurface)
            .border(1.dp, if (isConnected) AccentGreen else DarkBorder, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = categoryIcon(host.category),
                    contentDescription = null,
                    tint = if (isConnected) AccentGreen else AccentCyan,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(host.name.ifBlank { "未知主机" }, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                    Text("${host.category.label} · ${BluetoothAddressUtils.maskMacAddress(host.address)}", fontSize = 11.sp, color = TextMuted)
                }
            }

            if (isConnected) {
                Text("已连接", fontSize = 12.sp, color = AccentGreen, fontWeight = FontWeight.Bold)
            } else if (isConnecting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentYellow)
                    Text(
                        if (host.isBonded) "连接中…" else "配对中…",
                        fontSize = 12.sp,
                        color = AccentYellow
                    )
                }
            } else {
                Button(
                    onClick = onConnect,
                    enabled = !anyConnecting,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (host.isBonded) PrimaryBlue else AccentCyan
                    )
                ) {
                    if (!host.isBonded) {
                        Icon(
                            imageVector = AppIcons.Link,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp).padding(end = 2.dp)
                        )
                    }
                    Text(if (host.isBonded) "连接" else "配对", fontSize = 12.sp)
                }
            }
        }
    }
}
