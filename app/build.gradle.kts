plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Short commit ID shown on screen. CI passes -PgitSha=<sha>; local builds say "local".
val gitSha: String = (findProperty("gitSha") as String?)?.take(7)?.ifBlank { null } ?: "local"
val ciBuildNumber: Int = (findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "com.gawah.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.gawah.app"
        minSdk = 26
        targetSdk = 36
        versionCode = ciBuildNumber
        versionName = "0.0.$ciBuildNumber-$gitSha"
        buildConfigField("String", "GIT_SHA", "\"$gitSha\"")
    }

    signingConfigs {
        // DEBUG-ONLY TEST KEY, committed on purpose so every build installs over the last.
        // Its password is not a secret. Never use this key for a store release.
        create("gawahTest") {
            storeFile = rootProject.file("keystore/gawah-test.p12")
            storeType = "pkcs12"
            storePassword = "gawah-test-only"
            keyAlias = "gawahtest"
            keyPassword = "gawah-test-only"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("gawahTest")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("gawahTest")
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // Glass blur. Falls back to a solid tint below Android 12.
    implementation("dev.chrisbanes.haze:haze:1.6.0")

    // Screens and state
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")

    // Records on the phone
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")

    // Camera
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("androidx.exifinterface:exifinterface:1.4.1")

    // Bundled text recognition: the model ships inside the APK, nothing is downloaded.
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Hindi and Marathi papers (Devanagari), also bundled: works with no internet.
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")

    testImplementation("junit:junit:4.13.2")
}
