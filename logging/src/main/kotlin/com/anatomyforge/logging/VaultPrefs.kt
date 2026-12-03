package com.anatomyforge.logging

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 令牌用 AndroidKeystore 的 AES-256/GCM 加密后落私有偏好，IV 与密文一起存。
 * 不启用锁屏认证（低频手动上传会被认证卡死）；换机或清数据后解密失败就走重配。
 * 写法取自 Android 官方 Keystore 文档与社区稳态实现，不再用那套已弃用的加密偏好库。
 */
class VaultPrefs(context: Context) {

    private val app = context.applicationContext
    private val secrets = app.getSharedPreferences(FILE_SECRETS, Context.MODE_PRIVATE)
    private val state = app.getSharedPreferences(FILE_STATE, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!ks.containsAlias(KEY_ALIAS)) {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generator.generateKey()
        }
        return ks.getKey(KEY_ALIAS, null) as SecretKey
    }

    /** 校验通过后才会调用；日志正文从不写令牌。 */
    fun saveToken(token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val blob = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(
                cipher.doFinal(token.trim().toByteArray(Charsets.UTF_8)), Base64.NO_WRAP,
            )
        secrets.edit().putString(KEY_TOKEN, blob).apply()
    }

    fun token(): String? {
        val blob = secrets.getString(KEY_TOKEN, null) ?: return null
        return runCatching {
            val parts = blob.split(":", limit = 2)
            if (parts.size != 2) return@runCatching null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, key(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)),
            )
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        }.getOrNull()
    }

    fun clearToken() = secrets.edit().remove(KEY_TOKEN).apply()
    fun isConfigured(): Boolean = token() != null

    /** 首次进上传页的独立说明页，点「我已知晓，上传」才记住。 */
    fun acknowledged(): Boolean = state.getBoolean(KEY_ACK, false)
    fun markAcknowledged() = state.edit().putBoolean(KEY_ACK, true).apply()

    /** 中途失败的会话：重试复用同一个 session_id 补缺，不新开目录。 */
    fun pendingSession(): String = state.getString(KEY_PENDING, "").orEmpty()
    fun setPendingSession(id: String) = state.edit().putString(KEY_PENDING, id).apply()
    fun clearPendingSession() = state.edit().remove(KEY_PENDING).apply()
    fun pendingDone(): String = state.getString(KEY_PENDING_DONE, "").orEmpty()
    fun setPendingDone(names: String) = state.edit().putString(KEY_PENDING_DONE, names).apply()

    /** 同 App 10 分钟内 ≤3 次、日 ≤10 次，时间按东八区算。 */
    fun canUpload(now: Long): Boolean {
        val times = recentTimes(now)
        return times.count { it > now - 10L * 60 * 1000 } < 3 &&
            times.count { it >= dayStart(now) } < 10
    }

    fun noteUpload(now: Long) {
        val times = (recentTimes(now) + now).takeLast(10)
        state.edit().putString(KEY_TIMES, times.joinToString(",")).apply()
    }

    private fun recentTimes(now: Long): List<Long> = state.getString(KEY_TIMES, "")
        .orEmpty().split(",").mapNotNull { it.toLongOrNull() }.filter { it <= now }.takeLast(10)

    private fun dayStart(now: Long): Long {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        }
        return runCatching { fmt.parse(fmt.format(Date(now)))?.time ?: 0L }.getOrDefault(0L)
    }

    fun usedBytes(): Long = state.getLong(KEY_USED, 0L)
    fun setUsedBytes(value: Long) = state.edit().putLong(KEY_USED, value).apply()
    fun repoBytes(): Long = state.getLong(KEY_REPO, 0L)
    fun setRepoBytes(value: Long) = state.edit().putLong(KEY_REPO, value).apply()
    fun sessionSeq(): Int = state.getInt(KEY_SEQ, 0)
    fun setSessionSeq(value: Int) = state.edit().putInt(KEY_SEQ, value).apply()

    companion object {
        const val FILE_SECRETS = "anatomyforge_secrets"
        const val FILE_STATE = "anatomyforge_state"
        const val KEY_ALIAS = "anatomyforge_vault_key"
        private const val KEY_TOKEN = "vault_token"
        private const val KEY_ACK = "vault_ack"
        private const val KEY_PENDING = "vault_pending"
        private const val KEY_PENDING_DONE = "vault_pending_done"
        private const val KEY_TIMES = "vault_times"
        private const val KEY_USED = "vault_used_bytes"
        private const val KEY_REPO = "vault_repo_bytes"
        private const val KEY_SEQ = "vault_session_seq"
    }
}
