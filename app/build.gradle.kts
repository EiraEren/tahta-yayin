plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val calismaNo = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.eira.tahtayayin"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.eira.tahtayayin"
        minSdk = 26
        targetSdk = 34
        versionCode = calismaNo
        versionName = "1.0.$calismaNo"
    }

    signingConfigs {
        create("sabit") {
            storeFile = rootProject.file("imza.keystore")
            storePassword = "tahtayayin"
            keyAlias = "tahta"
            keyPassword = "tahtayayin"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("sabit")
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("sabit")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("com.google.zxing:core:3.5.3")
}
