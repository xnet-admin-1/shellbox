plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.shellbox"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.shellbox"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "0.2.2"
        ndk { abiFilters += "arm64-v8a" }
    }

    packaging {
        jniLibs { useLegacyPackaging = true }
    }

    buildTypes {
        debug { isDebuggable = true }
        release {
            // R8 renames com.termux.terminal.JNI, breaking the reflection bridge.
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    // Termux terminal — emulator for native JNI (forkpty), view is local copy
    implementation("com.github.termux.termux-app:terminal-emulator:v0.118.0")
    // Shizuku
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
