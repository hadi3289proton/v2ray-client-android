plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.v2rayconnect.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.v2rayconnect.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("keystore/v2rayconnect.jks")
            storePassword = "V2RConnect2026Rel"
            keyAlias = "v2rayconnect"
            keyPassword = "V2RConnect2026Rel"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // نسخه‌ی Release به تفکیک معماری ساخته می‌شود تا حجم نصب کاهش یابد
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86_64")
            isUniversalApk = true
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
        viewBinding = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

// قبل از هر Build چک می‌شود که کتابخانه‌ی هسته‌ی Xray داخل libs باشد
val xrayAar = file("libs/libv2ray.aar")
tasks.register("checkXrayAar") {
    doLast {
        if (!xrayAar.exists()) {
            throw GradleException(
                "فایل libs/libv2ray.aar پیدا نشد!\n" +
                "طبق فایل BUILD_GUIDE.md آن را دانلود کرده و داخل پوشه‌ی app/libs قرار دهید."
            )
        }
    }
}
tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn("checkXrayAar")
}

dependencies {
    // هسته‌ی Xray (Go) — فایل AAR محلی در app/libs
    implementation(files("libs/libv2ray.aar"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // اسکن QR برای وارد کردن کانفیگ
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
