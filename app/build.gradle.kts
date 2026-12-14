plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.fountainpdl.monopoly"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.fountainpdl.monopoly"
        minSdk = 26
        targetSdk = 34
        versionCode = runNumber
        versionName = "0.2.$runNumber"
    }
    signingConfigs {
        create("release") {
            val ks = System.getenv("FPM_KEYSTORE_FILE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("FPM_STORE_PASSWORD")
                keyAlias = System.getenv("FPM_KEY_ALIAS")
                keyPassword = System.getenv("FPM_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release { signingConfig = signingConfigs.getByName("release"); isMinifyEnabled = false }
        debug { signingConfig = signingConfigs.getByName("release") }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":engine"))
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.9.2")
}
