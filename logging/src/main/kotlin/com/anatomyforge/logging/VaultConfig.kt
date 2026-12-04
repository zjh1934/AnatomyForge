package com.anatomyforge.logging

import android.os.Build

/**
 * 诊断日志仓的编译期常量。仓库地址、app_id 与路径首段全部写死，
 * 不接受用户输入拼装路径（RULES 第 14 章）。
 *
 * 附图不设张数上限：界面能加多少张就加多少张，上传时按体积续传，
 * 没传完的图留在列表里，再点一次接着传。单 App 40 MB 与仓库水位不动。
 */
object VaultConfig {
    const val APP_ID = "anatomyforge"
    const val PACKAGE_NAME = "com.anatomyforge.app"
    const val REPO_OWNER = "zjh1934"
    const val REPO_NAME = "diagnostic-vault"
    const val BRANCH = "main"
    const val TOKEN_NAME = "anatomyforge-logdrop"
    const val SANITIZE_VERSION = "cengjian-sanitize-1.2"
    const val SCHEMA_VERSION = 3
    const val IMAGE_TARGET_BYTES = 320 * 1024
    const val IMAGE_SOURCE_MAX_BYTES = 32 * 1024 * 1024
    const val IMAGE_LONG_EDGE = 1080
    const val IMAGE_JPEG_QUALITY = 82
    const val SHOT_CAPTION_MAX_CHARS = 200
    const val LOCAL_DIR = "logs"
    const val SINGLE_FILE_MAX_BYTES = 2 * 1024 * 1024
    const val SESSION_MAX_FILES = 64
    const val SESSION_MAX_BYTES = 16 * 1024 * 1024
    const val APP_QUOTA_BYTES = 40L * 1024 * 1024
    const val REPO_WARN_BYTES = 200L * 1024 * 1024
    const val REPO_FREEZE_BYTES = 500L * 1024 * 1024
    const val DEVICE_SALT = "cengjian-vault-fixed-salt-2026"
    const val NOTE_MAX_CHARS = 120

    fun deviceModel(): String = "${Build.MANUFACTURER} ${Build.MODEL}"
    fun osLabel(): String = "Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}"
    fun deviceLabel(): String = "${deviceModel()} / ${osLabel()}"
}
