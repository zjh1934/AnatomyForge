// 层见 · 日志模块
// 按 diagnostic-vault 的 RULES：本机落纯文本 .log，只有用户主动点上传才经
// GitHub Contents API 写进私有仓。借鉴 SmartMoveSystems/androidfilelogger 的滚动分片、
// GitHub 官方「创建或更新文件内容」端点、AndroidKeystore AES/GCM 与 OkHttp 的成熟写法。
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.anatomyforge.logging"
    compileSdk = 35
    defaultConfig { minSdk = 27 }
}

dependencies {
    implementation(libs.timber)
    implementation(libs.okhttp)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.coroutines.android)
}
