plugins {
    id("com.android.application")
}
android {
    namespace = "com.ham.pdcwriter"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ham.pdcwriter.pdc760"
        minSdk = 21
        targetSdk = 27
        versionCode = 59
        versionName = "9.1.5-PDC760"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}













