plugins {
    id("com.android.application")
}

val pinSalt = providers.gradleProperty("nerdsOnlyPinSalt")
    .orElse(providers.environmentVariable("NERDS_ONLY_PIN_SALT"))
    .getOrElse("")
val pinHash = providers.gradleProperty("nerdsOnlyPinHash")
    .orElse(providers.environmentVariable("NERDS_ONLY_PIN_HASH"))
    .getOrElse("")

require(pinSalt.matches(Regex("^[0-9a-fA-F]*$"))) {
    "nerdsOnlyPinSalt must be an empty value or hexadecimal text."
}
require(pinHash.matches(Regex("^[0-9a-fA-F]*$"))) {
    "nerdsOnlyPinHash must be an empty value or hexadecimal text."
}

android {
    namespace = "com.homehost.nerdsonly.preview"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.homehost.nerdsonly.preview"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "NERDS_ONLY_PIN_SALT", "\"$pinSalt\"")
        buildConfigField("String", "NERDS_ONLY_PIN_HASH", "\"$pinHash\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":feature"))
}
