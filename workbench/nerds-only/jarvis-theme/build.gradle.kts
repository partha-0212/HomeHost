plugins {
    id("com.android.library")
}

android {
    namespace = "com.homehost.nerdsonly.jarvis"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":device-status"))
    testImplementation("junit:junit:4.13.2")
}
