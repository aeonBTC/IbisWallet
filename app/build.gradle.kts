plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    jacoco
}

android {
    namespace = "github.aeonbtc.ibiswallet"
    compileSdk = 37
    compileSdkMinor = 2
    val sparkApiKey = providers
        .gradleProperty("SPARK_API_KEY")
        .orElse(providers.environmentVariable("SPARK_API_KEY"))
        .orElse("")

    defaultConfig {
        applicationId = "github.aeonbtc.ibiswallet"
        minSdk = 26
        targetSdk = 36
        versionCode = 26
        versionName = "1.0.1"

        vectorDrawables {
            useSupportLibrary = true
        }

        val escapedSparkApiKey = sparkApiKey.get()
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        buildConfigField("String", "SPARK_API_KEY", "\"$escapedSparkApiKey\"")

        // ARM only - x86/x86_64 emulators have native-lib compatibility issues
        ndk {
            //noinspection ChromeOsAbiSupport
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
    bundle {
        // In-app locale switching (AppLocale) needs every language in the base split.
        language {
            enableSplit = false
        }
    }
    packaging {
        // Extract native libs so Bark/JNA UniFFI can load libbark_ffi_kotlin.so
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/fr/acinq/secp256k1/jni/native/**"
            // BouncyCastle PQC (Picnic) tables are unused by the app and R8 only
            // keeps two BC classes; the resource shrinker does not touch jar resources.
            excludes += "/org/bouncycastle/pqc/**"
        }
    }
    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
            it.extensions.configure(JacocoTaskExtension::class) {
                isIncludeNoLocationClasses = true
                excludes = listOf("jdk.internal.*")
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.register<JacocoReport>("jacocoUnitTestReport") {
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    sourceDirectories.setFrom(files("${projectDir}/src/main/java"))

    val excludes = listOf(
        "**/R.class", "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "android/**/*.*",
        "**/databinding/**",
        "**/ui/**",
        "**/theme/**",
        "org/payjoindevkit/**",
    )
    classDirectories.setFrom(
        fileTree("${layout.buildDirectory.get().asFile}/intermediates/javac/debug/classes") { exclude(excludes) },
        fileTree("${layout.buildDirectory.get().asFile}/tmp/kotlin-classes/debug") { exclude(excludes) },
    )

    executionData.setFrom(
        fileTree(layout.buildDirectory) { include("jacoco/testDebugUnitTest.exec") },
    )
}

dependencies {
    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // ViewModel
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Bitcoin Development Kit
    implementation(libs.bdk.android)

    // Security & Storage
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.biometric)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // QR Code
    implementation(libs.zxing.core)

    // Camera
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // Tor Network
    implementation(libs.tor.android)

    // HTTP Client
    implementation(libs.okhttp)

    // BC-UR (Uniform Resources) for animated QR codes (PSBT exchange with hardware wallets)
    implementation(libs.hummingbird)

    // Liquid Wallet Kit (LWK) - Blockstream's Liquid Network wallet toolkit
    implementation(libs.lwk)
    implementation(libs.jna) { artifact { type = "aar" } }
    implementation(libs.lightning.kmp.core.jvm)
    implementation(libs.bitcoinj.core)

    // Spark SDK - Breez Spark Layer 2 Android bindings
    implementation(libs.spark.sdk.android)

    // Bark SDK - Second Ark protocol Android bindings (UniFFI/JNA)
    implementation(libs.bark.sdk.android) {
        exclude(group = "net.java.dev.jna", module = "jna")
    }

    // Testing
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
}
