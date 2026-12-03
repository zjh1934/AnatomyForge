package com.anatomyforge.logging

import java.security.MessageDigest

/**
 * RULES 第 10 章五步流水线，顺序固定：裁剪 → 正则替换 → 业务红线 → 复验 → sha256。
 * 分片与压缩一律在脱敏之后；命中黑名单即中止上传，不给静默绕过。
 */
object Sanitizer {

    data class Outcome(
        val text: String,
        val ok: Boolean,
        val droppedLines: Int,
        val sha12: String,
        val rule: String,
    )

    private val REDACT: List<Pair<Regex, String>> = listOf(
        Regex("ghp_[A-Za-z0-9]{20,}") to "[REDACTED:token]",
        Regex("github_pat_[A-Za-z0-9_]{20,}") to "[REDACTED:token]",
        Regex("gh[ousr]_[A-Za-z0-9]{20,}") to "[REDACTED:token]",
        Regex("(?i)authorization\\s*:\\s*bearer\\s+\\S+") to "[REDACTED:auth]",
        Regex("(?i)\\b(sig|token|key)=[^&\\s\"']+") to "\$1=[REDACTED:query]",
        Regex("1[3-9]\\d{9}") to "[REDACTED:phone]",
        Regex("\\d{17}[\\dXx]") to "[REDACTED:id]",
        Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}") to "[REDACTED:email]",
        Regex("(?<!\\d)(?:\\d{1,3}\\.){3}\\d{1,3}(?!\\d)") to "[REDACTED:ip]",
        Regex("《[^》]+》") to "[REDACTED:book]",
        Regex("/data/data/[^\\s]*") to "[REDACTED:path]",
        Regex("/data/user/\\d+/[^\\s]*") to "[REDACTED:path]",
        Regex("/storage/emulated/0/[^\\s]*") to "[REDACTED:path]",
    )

    /** 复验用的黑名单：替换后仍命中就说明有漏网，直接中止。 */
    private val BLACKLIST = listOf(
        Regex("ghp_[A-Za-z0-9]{20,}"),
        Regex("github_pat_[A-Za-z0-9_]{20,}"),
        Regex("(?i)authorization\\s*:\\s*bearer\\s+\\S+"),
        Regex("1[3-9]\\d{9}"),
        Regex("\\d{17}[\\dXx]"),
        Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"),
        Regex("/storage/emulated/0/"),
        Regex("/data/data/"),
    )

    /** 层见的内容红线：用户录入与整行正文，源头已不写，这里再兜一层。 */
    private val CONTENT_MARKERS = listOf(
        "收藏笔记", "断面书签留言", "搜索词", "定位输入", "note=", "这一层看到什么",
    )
    private val CJK = Regex("[\\u4e00-\\u9fff]")

    fun run(raw: String): Outcome {
        var text = clip(raw)
        REDACT.forEach { (pattern, mask) -> text = pattern.replace(text, mask) }

        var dropped = 0
        val kept = text.lines().filter { line ->
            val cjkCount = CJK.findAll(line).count()
            val bad = CONTENT_MARKERS.any { line.contains(it) } || cjkCount > 40
            if (bad) dropped += 1
            !bad
        }
        text = kept.joinToString("\n")
        if (dropped > 0) text += "\n[DROP:content $dropped lines]\n"

        val hits = BLACKLIST.count { it.containsMatchIn(text) }
        return Outcome(text, hits == 0, dropped, sha12(text), VaultConfig.SANITIZE_VERSION)
    }

    /** 单文件 >2 MiB 时按「头 20% + 尾 60%」裁剪并标 TRUNCATED。 */
    private fun clip(raw: String): String {
        if (raw.toByteArray(Charsets.UTF_8).size <= VaultConfig.SINGLE_FILE_MAX_BYTES) return raw
        val head = raw.take((raw.length * 0.2).toInt())
        val tail = raw.takeLast((raw.length * 0.6).toInt())
        return "$head\n[TRUNCATED]\n$tail"
    }

    /** 留言是 RULES 第 8 章明确允许的 ≤120 字录入：只抹敏感片段，不按整行内容丢弃。 */
    fun note(raw: String): Outcome {
        var text = raw.take(VaultConfig.NOTE_MAX_CHARS)
        REDACT.forEach { (pattern, mask) -> text = pattern.replace(text, mask) }
        val hits = BLACKLIST.count { it.containsMatchIn(text) }
        return Outcome(text, hits == 0, 0, sha12(text), VaultConfig.SANITIZE_VERSION)
    }

    fun sha12(text: String): String = sha12Bytes(text.toByteArray(Charsets.UTF_8))

    fun sha12Bytes(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        .take(12)
}
