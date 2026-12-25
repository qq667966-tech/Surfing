plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.qq667966.surfingallinone"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "com.qq667966.surfingallinone"
        minSdk = 29
        targetSdk = 34
        versionCode = 54
        versionName = "0.9.1beta"
    }
    signingConfigs {
        create("release") {
            storeFile = file("../../app/signing/surfing-allinone.keystore")
            storePassword = System.getenv("SURFING_KS_PASS") ?: ""
            keyAlias = "surfing-allinone"
            keyPassword = System.getenv("SURFING_KS_PASS") ?: ""
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    sourceSets.getByName("main") {
        java.srcDirs("src/main/java", "src/main/kotlin")
    }
    packaging { resources.excludes += "META-INF/**" }
}

dependencies {
    implementation("top.yukonga.miuix.kmp:miuix-android:0.8.8")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("top.yukonga.miuix.kmp:miuix-icons-android:0.8.8")
    implementation(files("libs/zxing-core-3.5.3.jar"))
}
