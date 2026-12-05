import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val keystoreJsonPath: String? = (findProperty("releaseKeystoreConfig") as String?)
    ?.takeIf { it.isNotBlank() }
    ?: System.getenv("ANDROID_RELEASE_KEYSTORE_CONFIG")?.takeIf { it.isNotBlank() }
val keystoreJsonFile = keystoreJsonPath?.let { file(it) }

@Suppress("UNCHECKED_CAST")
val keystoreMeta: Map<String, Any?>? = if (keystoreJsonFile != null && keystoreJsonFile.exists()) {
    runCatching { JsonSlurper().parse(keystoreJsonFile) as? Map<String, Any?> }.getOrNull()
} else {
    null
}

android {
    namespace = "com.inkandkin.lanchat"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    lint {
        checkReleaseBuilds = true
        abortOnError = true
    }

    defaultConfig {
        applicationId = "com.inkandkin.lanchat"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "1.2.13"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystoreMeta != null) {
            create("release") {
                storeFile = file(keystoreMeta["storeFile"].toString())
                storePassword = keystoreMeta["storePassword"].toString()
                keyAlias = keystoreMeta["keyAlias"].toString()
                keyPassword = keystoreMeta["keyPassword"].toString()
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            if (keystoreMeta != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.1")

    // 原生离线二维码相机扫描与图片解码（零 GMS 依赖）
    implementation("androidx.camera:camera-core:1.4.0")
    implementation("androidx.camera:camera-camera2:1.4.0")
    implementation("androidx.camera:camera-lifecycle:1.4.0")
    implementation("androidx.camera:camera-view:1.4.0")
    implementation("com.google.zxing:core:3.5.3")
}
