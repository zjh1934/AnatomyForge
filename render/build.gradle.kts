// AnatomyForge · :render （骨架阶段，不执行构建）
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.anatomyforge.render"
    compileSdk = 35
}

dependencies {
    implementation(project(":domain"))
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio)
}
