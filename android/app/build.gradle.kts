plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.facebook.react")
}

react {
    // Bundle JS into the debug APK so the preview opens without Metro.
    debuggableVariants = emptyList()
    autolinkLibrariesWithApp()
}

android {
    namespace = "com.homehost.redmipad"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.homehost.redmipad"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Keep the normal product build voice-free. The isolated Moсhi Cuteness Lab
    // flavour carries optional pre-generated Kiki clips and local voice controls.
    flavorDimensions += "edition"
    productFlavors {
        create("standard") {
            dimension = "edition"
            buildConfigField("boolean", "MOCHI_CUTENESS_LAB", "false")
        }
        create("mochiLab") {
            dimension = "edition"
            applicationIdSuffix = ".mochilab"
            versionNameSuffix = "-mochi-lab"
            buildConfigField("boolean", "MOCHI_CUTENESS_LAB", "true")
        }
    }

    androidResources {
        noCompress += "ogg"
    }

    buildFeatures {
        buildConfig = true
    }
}

// Keep legacy remote-device Java files in-tree for reference without compiling them
// into either the Standard arcade or the isolated Mochi Cuteness Lab flavour.
tasks.withType<org.gradle.api.tasks.compile.JavaCompile>().configureEach {
    exclude(
        "**/BootReceiver.java",
        "**/CloudflareTurnManager.java",
        "**/DeviceStatusRuntime.java",
        "**/FirebaseDeviceStatusSource.java",
        "**/FirebaseRuntime.java",
        "**/FileTreeAccess.java",
        "**/HostService.java",
        "**/MainActivity.java",
        "**/NotesAccessRuntime.java",
        "**/NotificationHistoryService.java",
        "**/NotificationHistoryStore.java",
        "**/SafNotesSource.java",
        "**/SecretStore.java",
        "**/WebRtcHost.java"
    )
}

dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("org.apache.commons:commons-compress:1.28.0")
    // Patched pure-Java Ed25519 verifier keeps signed plugin import compatible with API 26+.
    implementation("com.bloxbean.cardano:net-i2p-crypto-eddsa:0.3.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    // Use the real JSON implementation in local JVM tests instead of Android mock stubs.
    testImplementation("org.json:json:20261213")

    // React Native is mounted only by LittleWorldActivity; native arcade/game screens stay Java.
    implementation("com.facebook.react:react-android")
    implementation("com.facebook.react:hermes-android")
}
