// 层见 · 日志模块
// 借鉴 SmartMoveSystems/androidfilelogger 的滚动分片，GitHub Contents API 的上传写法，
// WorkManager 周期任务、androidx.security 加密存储、ACTION_CREATE_DOCUMENT 导出。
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
    implementation(libs.work.runtime.ktx)
    implementation(libs.security.crypto)
    implementation(libs.kotlinx.coroutines.android)
}
