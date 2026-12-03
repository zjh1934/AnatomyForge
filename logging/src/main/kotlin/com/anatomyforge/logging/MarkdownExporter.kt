package com.anatomyforge.logging

import android.content.Context
import android.provider.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 把本地全部分片合成一份完整 Markdown，供一键导出与云端上传共用。 */
class MarkdownExporter(
    private val context: Context,
    private val config: LogConfig = LogConfig(),
) {
    private val dir: File = File(context.applicationContext.filesDir, config.localDirName)

    /** 同一台设备的日志归到同一个文件名，方便在仓库里按天翻。 */
    fun deviceTag(): String = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)?.take(8)
    }.getOrNull() ?: "device"

    fun days(): List<String> = dir.listFiles()
        ?.filter { it.isFile && it.name.endsWith(".md") }
        ?.map { it.nameWithoutExtension.take(10) }
        ?.distinct()
        ?.sorted()
        .orEmpty()

    fun dayMarkdown(day: String): String = buildString {
        append("# 层见 运行日志 · ").append(day).append("\n\n")
        append("- 来源：APP · 层见客户端\n")
        append("- 设备：").append(LogConfig.deviceLabel()).append("\n")
        append("- 设备标识：").append(deviceTag()).append("\n")
        append("- 用途：定位问题、安排后续开发\n\n")
        append("| 时间 | 级别 | 标签 | 内容 |\n|---|---|---|---|\n")
        filesOf(day).forEach { f ->
            f.readLines(Charsets.UTF_8)
                .filter { it.startsWith("|") && !it.startsWith("| 时间") && !it.startsWith("|---") }
                .forEach { append(it).append("\n") }
        }
    }

    fun fullMarkdown(): String = buildString {
        append("# 层见 · 完整运行日志\n\n")
        append("- 来源：APP · 层见客户端\n")
        append("- 导出时间：").append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())).append("\n")
        append("- 设备：").append(LogConfig.deviceLabel()).append("\n")
        append("- 设备标识：").append(deviceTag()).append("\n")
        append("- 记录天数：").append(days().size).append("\n")
        append("- 用途：定位问题、安排后续开发\n\n")
        days().forEach { day ->
            append("## ").append(day).append("\n\n")
            append("| 时间 | 级别 | 标签 | 内容 |\n|---|---|---|---|\n")
            filesOf(day).forEach { f ->
                f.readLines(Charsets.UTF_8)
                    .filter { it.startsWith("|") && !it.startsWith("| 时间") && !it.startsWith("|---") }
                    .forEach { append(it).append("\n") }
            }
            append("\n")
        }
    }

    private fun filesOf(day: String): List<File> = dir.listFiles()
        ?.filter { it.isFile && it.name.startsWith(day) && it.name.endsWith(".md") }
        ?.sortedBy { it.name }
        .orEmpty()
}
