package com.anatomyforge.logging

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * 令牌存 Android Keystore 加密的偏好里，日志正文从不写入令牌。
 * 加密偏好已通过 backup_rules / data_extraction_rules 排除出备份，设备迁移后重新引导一次即可。
 */
class TokenStore(context: Context) {

    private val app = context.applicationContext
    private val masterKey = MasterKey.Builder(app)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val secrets: SharedPreferences = EncryptedSharedPreferences.create(
        app,
        FILE_SECRETS,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private val state: SharedPreferences =
        app.getSharedPreferences(FILE_STATE, Context.MODE_PRIVATE)

    fun read(): String? = runCatching {
        secrets.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun save(token: String) {
        secrets.edit().putString(KEY_TOKEN, token.trim()).apply()
        markDecided()
        AppLog.i("自动上传已开启")
    }

    fun clear() {
        secrets.edit().remove(KEY_TOKEN).apply()
        AppLog.i("自动上传已关闭，本地日志继续记录")
    }

    fun isEnabled(): Boolean = read() != null

    /** 首启引导是否走过；跳过也会记下来，之后从设置页还能回来填。 */
    fun isDecided(): Boolean = state.getBoolean(KEY_DECIDED, false)
    fun markDecided() = state.edit().putBoolean(KEY_DECIDED, true).apply()

    companion object {
        const val FILE_SECRETS = "anatomyforge_secrets"
        const val FILE_STATE = "anatomyforge_state"
        const val KEY_TOKEN = "github_log_token"
        const val KEY_DECIDED = "first_run_decided"
    }
}
