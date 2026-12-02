package com.anatomyforge.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/**
 * 首次打开的一页引导：填令牌就自动上传日志，跳过就只记本机。
 * 状态用 rememberSaveable 接住旋转屏幕，输入框沿用 Compose 官方 onboarding 的写法。
 */
@Composable
fun FirstRunScreen(
    currentToken: String,
    onSave: (String?) -> Unit,
    onSkip: () -> Unit,
) {
    var token by rememberSaveable { mutableStateOf(currentToken) }
    var reveal by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = "层见",
            modifier = Modifier.size(96.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text("层见", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "填一个 GitHub 令牌，运行日志会每 15 分钟自动送到仓库，随时能翻看、查问题、安排后面的开发。",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text("GitHub 令牌") },
            singleLine = true,
            visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { reveal = !reveal }) { Text(if (reveal) "收起" else "显示") }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onSave(token) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (token.isBlank()) "关闭上传，只记本机" else "开启自动上传")
        }
        TextButton(onClick = onSkip) { Text("先跳过，日志只存本机") }
        Spacer(Modifier.height(8.dp))
        Text(
            "令牌保存在系统加密存储里，日志正文只记运行事件与设备信息。",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
