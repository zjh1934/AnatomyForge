// 层见 · :domain，纯 Kotlin 契约层
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.anatomyforge.domain"
    compileSdk = 35
    defaultConfig { minSdk = 27 }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
}
