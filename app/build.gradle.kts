plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Optional private key from CI secrets; otherwise the committed sideload key is used,
// so every build is signed the same way and installs over the previous one.
val secretKeystore = file("release.keystore")

android {
    namespace = "com.hill.stride"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hill.stride"
        minSdk = 26
        targetSdk = 35
        // CI run number keeps every new build installable over the previous one.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    signingConfigs {
        create("release") {
            if (secretKeystore.exists()) {
                storeFile = secretKeystore
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "stride"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            } else {
                // Personal sideload key, intentionally committed (not secret).
                storeFile = file("stride-sideload.jks")
                storePassword = "stride-sideload"
                keyAlias = "stride"
                keyPassword = "stride-sideload"
            }
        }
    }

    buildTypes {
        release {
            // R8 makes Compose noticeably smoother in release builds.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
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
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
