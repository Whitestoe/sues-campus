plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.sues.campusassistant"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sues.campusassistant"
        minSdk = 26
        targetSdk = 36
        versionCode = 10_302_003
        versionName = "1.3.2-test.3"
    }

    buildFeatures {
        compose = true
    }

    val releaseKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    val releaseKeystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
    val hasReleaseSigning = listOf(
        releaseKeystorePath,
        releaseKeystorePassword,
        releaseKeyAlias,
        releaseKeyPassword,
    ).all { !it.isNullOrBlank() }

    // 缺签名变量时 AGP 会静默产出 app-release-unsigned.apk，这里直接失败，
    // 避免把未签名包当成正式产物发布。
    val buildingRelease = gradle.startParameter.taskNames.any { task ->
        val name = task.substringAfterLast(':')
        (name.startsWith("assemble") || name.startsWith("bundle") || name.startsWith("package")) &&
            name.contains("Release", ignoreCase = true)
    }
    if (buildingRelease && !hasReleaseSigning) {
        throw GradleException(
            "发布构建缺少签名环境变量：ANDROID_KEYSTORE_PATH、ANDROID_KEYSTORE_PASSWORD、" +
                "ANDROID_KEY_ALIAS、ANDROID_KEY_PASSWORD",
        )
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    // 应用内可即时切换中英文，AAB 需携带全部语言资源，不能依赖 Play Core 按需下载。
    bundle {
        language {
            enableSplit = false
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
