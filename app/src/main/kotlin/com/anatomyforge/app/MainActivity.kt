package com.anatomyforge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogScheduler
import com.anatomyforge.logging.MarkdownExporter
import com.anatomyforge.logging.TokenStore
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 启动直接进主页：看状态、导出完整 md、随时回来改令牌。 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = TokenStore(applicationContext)
        val exporter = MarkdownExporter(applicationContext)

        setContent {
            var showSetup by rememberSaveable { mutableStateOf(!store.isDecided()) }
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/markdown"),
            ) { uri ->
                uri?.let {
                    contentResolver.openOutputStream(it)?.use { out ->
                        out.write(exporter.fullMarkdown().toByteArray(Charsets.UTF_8))
                    }
                    AppLog.i("完整日志已导出")
                }
            }

            MaterialTheme {
                if (showSetup) {
                    FirstRunScreen(
                        currentToken = store.read().orEmpty(),
                        onSave = { token ->
                            if (token.isNullOrBlank()) {
                                store.clear()
                                LogScheduler.disable(applicationContext)
                            } else {
                                store.save(token)
                                LogScheduler.enable(applicationContext)
                            }
                            showSetup = false
                        },
                        onSkip = {
                            store.markDecided()
                            showSetup = false
                        },
                    )
                } else {
                    HomeScreen(
                        uploading = store.isEnabled(),
                        onExport = {
                            val day = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                            exportLauncher.launch("层见-日志-$day.md")
                        },
                        onSetup = { showSetup = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    uploading: Boolean,
    onExport: () -> Unit,
    onSetup: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(96.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        Text(
            if (uploading) "日志每 15 分钟自动送到仓库，本地也留一份" else "日志记在本机，随时可以导出",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
            Text("导出完整日志（Markdown）")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onSetup, modifier = Modifier.fillMaxWidth()) {
            Text("令牌与上传设置")
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.disclaimer_education), style = MaterialTheme.typography.bodySmall)
    }
}
