plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.bili.core.danmaku"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    // api：DanmakuCanvasView 继承自库中的 DanmakuView，使用方需要可见
    api(libs.danmakuflamemaster)
    implementation(libs.kotlinx.coroutines.android)
}
