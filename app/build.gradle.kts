// 层见 · :app
// 打包由 GitHub Actions 在云端完成，推 v 标签即出 APK。
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.anatomyforge.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anatomyforge.app"
        minSdk = 27
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("domestic") { dimension = "distribution" }
        create("overseas") { dimension = "distribution" }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures { compose = true }
    packaging { jniLibs { useLegacyPackaging = false } }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":render"))
    implementation(project(":logging"))
    listOf(
        "atlas", "layer", "section", "search", "detail", "quiz", "animation",
        "meridian", "imaging", "rehab", "specialty", "notes", "ai", "media", "settings",
    ).forEach { implementation(project(":feature:$it")) }

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.activity)
    implementation(libs.compose.navigation)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
