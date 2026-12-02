// AnatomyForge · feature:animation （骨架阶段，不执行构建）
// 依赖铁律：仅依赖 :domain；禁止导入 filament / WebView / Room（CI dependency-guard 校验）
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.anatomyforge.feature.animation"
    compileSdk = 35
}

dependencies {
    implementation(project(":domain"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.serialization.json)
}
