package com.anatomyforge.logging

import android.util.Log
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把 Timber 的每一行写到按天分片的 Markdown 文件里。
 * 分片与总量上限借鉴 SmartMoveSystems/androidfilelogger 的 LoggerConfig：
 * 单文件到上限就开下一个分片，目录总量到上限就从最旧的开始清。
 */
class FileLogTree(filesDir: File, private val config: LogConfig) : Timber.Tree() {

    private val dir = File(filesDir, config.localDirName).apply { mkdirs() }
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val lock = Any()

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val row = buildString {
            append("| ").append(timeFmt.format(Date())).append(" | ")
            append(level(priority)).append(" | ").append(tag ?: "App").append(" | ")
            append(message.replace("|", "\\|").replace("\n", " "))
            if (t != null) {
                append(" · ").append(t.javaClass.simpleName).append(": ")
                append((t.message ?: "").replace("|", "\\|").replace("\n", " "))
            }
            append(" |")
        }
        synchronized(lock) {
            val file = activeFile(dayFmt.format(Date()))
            FileOutputStream(file, true).use { it.write((row + "\n").toByteArray(Charsets.UTF_8)) }
            trimTotal()
        }
    }

    /** 文件名形如 2026-12-02.md，写满后变 2026-12-02-2.md。 */
    private fun activeFile(day: String): File {
        var index = 1
        var file = File(dir, "$day.md")
        while (file.exists() && file.length() >= config.singleFileMaxBytes) {
            index += 1
            file = File(dir, "$day-$index.md")
        }
        if (!file.exists()) {
            file.writeText(markdownHeader(day), Charsets.UTF_8)
        }
        return file
    }

    private fun markdownHeader(day: String) = buildString {
        append("# 层见 运行日志 · ").append(day).append("\n\n")
        append("- 来源：APP · 层见客户端\n")
        append("- 设备：").append(LogConfig.deviceLabel()).append("\n")
        append("- 用途：定位问题、安排后续开发\n\n")
        append("| 时间 | 级别 | 标签 | 内容 |\n|---|---|---|---|\n")
    }

    private fun trimTotal() {
        val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".md") }
            ?.sortedBy { it.lastModified() }.orEmpty()
        var total = files.sumOf { it.length() }
        for (f in files) {
            if (total <= config.totalMaxBytes) break
            total -= f.length()
            f.delete()
        }
    }

    private fun level(priority: Int) = when (priority) {
        Log.VERBOSE -> "V"
        Log.DEBUG -> "D"
        Log.INFO -> "I"
        Log.WARN -> "W"
        Log.ERROR, Log.ASSERT -> "E"
        else -> "I"
    }

    companion object {
        fun localDir(filesDir: File, config: LogConfig = LogConfig()) = File(filesDir, config.localDirName)
    }
}
