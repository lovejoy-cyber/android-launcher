plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.lovejoy.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lovejoy.launcher"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // Hardware-backed secure vault: biometric auth (fingerprint sensor)
    // gated Android Keystore encryption.
    implementation("androidx.biometric:biometric:1.1.0")

    // registerForActivityResult (real runtime permission request flow)
    implementation("androidx.activity:activity-ktx:1.9.0")
}
