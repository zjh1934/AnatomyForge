// 层见 · :render，WebView 3D 查看器与 Filament 后端边界
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.anatomyforge.render"
    compileSdk = 35
    defaultConfig { minSdk = 27 }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":logging"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio)
    implementation(libs.androidx.webkit)
}
