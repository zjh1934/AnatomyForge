// 层见 · :app
// 打包由 GitHub Actions 在云端完成，推 v 标签即出 APK。
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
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
        versionCode = 31
        versionName = "0.9.22"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("domestic") { dimension = "distribution" }
        create("overseas") { dimension = "distribution" }
    }

    // 本地、云端、Release 用同一张证书，推 v 标签出的每个包都能直接覆盖装。
    signingConfigs {
        create("fixed") {
            storeFile = file("../signing/debug.keystore")
            storeType = "PKCS12"
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("fixed")
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("fixed")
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
        "home", "atlas", "layer", "section", "search", "detail", "quiz", "animation",
        "meridian", "imaging", "rehab", "specialty", "notes", "ai", "media", "settings",
    ).forEach { implementation(project(":feature:$it")) }

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.activity)
    implementation(libs.compose.navigation)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.lifecycle.runtime.compose)
    ksp(libs.hilt.compiler)
}
