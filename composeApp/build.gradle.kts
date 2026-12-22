import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // iosX64: Intel slice for browser simulators like Appetize
    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach {
        it.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        optIn.add("kotlin.time.ExperimentalTime")
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")
            implementation("org.jetbrains.kotlinx:atomicfu:0.29.0")
            implementation("androidx.sqlite:sqlite-bundled:2.5.1")
            // food photos
            implementation("io.coil-kt.coil3:coil-compose:3.3.0")
            implementation("io.coil-kt.coil3:coil-network-ktor3:3.3.0")
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.9.3")
            implementation("androidx.core:core-ktx:1.15.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
            implementation("io.ktor:ktor-client-okhttp:3.2.3")
            implementation("com.squareup.okhttp3:okhttp:4.12.0")
            // Google code scanner: camera barcode scanning UI, no camera permission needed
            implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
            // reads nutrition labels from photos, on the phone (Latin text model bundled in the app)
            implementation("com.google.mlkit:text-recognition:16.0.1")
        }
        iosMain.dependencies {
            implementation("io.ktor:ktor-client-darwin:3.2.3")
        }
    }
}

android {
    namespace = "com.bbb.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bbb.app"
        minSdk = 26
        targetSdk = 35
        val build = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = build
        versionName = "1.0 (build $build)"
    }
    sourceSets["main"].assets.srcDirs("src/androidMain/assets")
    // One fixed key, so each new APK installs over the old one and keeps your data.
    // The key file is in the repo; its password comes from the ANDROID_KEY_PASSWORD secret.
    val keyPassword = System.getenv("ANDROID_KEY_PASSWORD").orEmpty().trim()
    signingConfigs {
        create("release") {
            storeFile = file("release.keystore")
            storePassword = keyPassword
            keyAlias = "brokeback"
            this.keyPassword = keyPassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keyPassword.isNotBlank()) signingConfigs.getByName("release")
            else signingConfigs.getByName("debug")   // no secret yet: throwaway key, updates need a reinstall
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { buildConfig = true }
    // Release lint uses an older Kotlin than the app; it isn't needed to build the APK.
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "com.bbb.app.generated"
    generateResClass = always
}
