package com.anatomyforge.logging

import android.util.Log
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 本机日志按天落纯文本：UTF-8 无 BOM、LF、只留最近 24 小时窗口。
 * 滚动分片沿用 SmartMoveSystems/androidfilelogger 的思路：单文件到上限开下一片，
 * 目录总量到上限从最旧的开始清；行首不带 logcat 的包名前缀。
 */
class FileLogTree(filesDir: File) : Timber.Tree() {

    private val dir = File(filesDir, VaultConfig.LOCAL_DIR).apply { mkdirs() }
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Shanghai")
    }
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Shanghai")
    }
    private val lock = Any()

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val row = buildString {
            append(timeFmt.format(Date())).append(' ')
            append(level(priority)).append('/').append(tag ?: "App").append(": ")
            append(message.replace('\n', ' '))
            if (t != null) {
                append(" · ").append(t.javaClass.simpleName).append(':')
                append((t.message ?: "").replace('\n', ' '))
            }
        }
        synchronized(lock) {
            val file = activeFile(dayFmt.format(Date()))
            FileOutputStream(file, true).use { it.write((row + "\n").toByteArray(Charsets.UTF_8)) }
            trim()
        }
    }

    /** 文件名形如 2026-12-04.log，写满后变 2026-12-04-2.log。 */
    private fun activeFile(day: String): File {
        var index = 1
        var file = File(dir, "$day.log")
        while (file.exists() && file.length() >= SPLIT_BYTES) {
            index += 1
            file = File(dir, "$day-$index.log")
        }
        return file
    }

    private fun trim() {
        val cutoff = System.currentTimeMillis() - 24L * 3600 * 1000
        val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".log") }
            ?.sortedBy { it.lastModified() }.orEmpty()
        for (f in files) if (f.lastModified() < cutoff) f.delete()
        var total = files.filter { it.exists() }.sumOf { it.length() }
        for (f in files) {
            if (total <= TOTAL_BYTES) break
            if (f.exists()) {
                total -= f.length()
                f.delete()
            }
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
        const val SPLIT_BYTES = 512 * 1024L
        const val TOTAL_BYTES = 4 * 1024 * 1024L
        fun localDir(filesDir: File) = File(filesDir, VaultConfig.LOCAL_DIR)
    }
}
