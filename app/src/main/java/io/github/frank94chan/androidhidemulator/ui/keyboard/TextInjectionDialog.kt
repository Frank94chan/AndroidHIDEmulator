package io.github.frank94chan.androidhidemulator.ui.keyboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.hid.KeycodeMapper
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted

@Composable
internal fun TextInjectionDialog(
    onDismiss: () -> Unit,
    onSendText: (String) -> Unit
) {
    var textInputContent by remember { mutableStateOf("") }
    val unmappable = remember(textInputContent) {
        KeycodeMapper.findUnmappableChars(textInputContent)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发送文本到受控端 (支持手机中文/语音输入法)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "使用手机原生输入法输入或粘贴文字，点击发送即可自动键入到受控端（已自动将中文全角标点如「，。！？」转换为标准键码；若需直接输出汉字，请先在受控端切换中文输入法后发送拼音）：",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                OutlinedTextField(
                    value = textInputContent,
                    onValueChange = { textInputContent = it },
                    placeholder = { Text("请输入或粘贴文字…") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (unmappable.isNotEmpty()) {
                    Text(
                        text = "提示：检测到 ${unmappable.size} 种非 ASCII 字符（如 ${unmappable.take(4).joinToString("")}），蓝牙标准 HID 键盘报文无法直接发送汉字/Emoji，发送时将跳过这些字符。",
                        fontSize = 11.sp,
                        color = AccentYellow
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = textInputContent.isNotEmpty(),
                onClick = {
                    if (textInputContent.isNotEmpty()) {
                        onSendText(textInputContent)
                    }
                }
            ) {
                Icon(imageVector = AppIcons.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" 发送", modifier = Modifier.padding(start = 4.dp))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

