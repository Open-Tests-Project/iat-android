// The app: the screens around the core. Kotlin comes with the Android plugin.
plugins {
    id("com.android.application")
    kotlin("plugin.compose")
}

android {
    // Where the code lives. The id of the app on a device and on Google Play
    // is the one of the app of 2013, whose record this app updates.
    namespace = "com.zsimolabs.iat.app"
    // The newest libraries are written against Android 17; what the app is
    // built for, and behaves as, is targetSdk below.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "your.zsimolabs.iat"
        minSdk = 26
        // Google Play takes nothing built for less than Android 16.
        targetSdk = 36
        // The app of 2013 ended at code 6, version 1.0.1.
        versionCode = 11
        versionName = "2.1.0"
    }

    buildTypes {
        // A build for trying things out lives beside the app from the store,
        // and its saved sessions say which of the two made them.
        debug {
            applicationIdSuffix = ".debug"
        }
        // Google Play asks for optimised code from February 2027: what is not
        // used is left out and names are shortened (R8). The libraries bring
        // their own rules; the app needs none.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(project(":iatcore"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // Material's own signs for the bars: settings, back, share, delete.
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")

    testImplementation(kotlin("test-junit"))
}
