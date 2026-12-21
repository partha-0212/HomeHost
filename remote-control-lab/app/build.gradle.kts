plugins { id("com.android.application") }
android {
    namespace = "com.homehost.remotelab"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.homehost.remotelab"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-database")
    implementation("io.github.webrtc-sdk:android:150.7871.10")
    testImplementation("junit:junit:4.13.2")
}
