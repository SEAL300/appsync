import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val ciKeystorePath = System.getenv("APPSYNC_CI_KEYSTORE_PATH")
val ciStorePassword = System.getenv("APPSYNC_CI_STORE_PASSWORD")
val ciKeyAlias = System.getenv("APPSYNC_CI_KEY_ALIAS")
val ciKeyPassword = System.getenv("APPSYNC_CI_KEY_PASSWORD")
val hasCiSigningKey = !ciKeystorePath.isNullOrBlank() &&
    !ciStorePassword.isNullOrBlank() &&
    !ciKeyAlias.isNullOrBlank() &&
    !ciKeyPassword.isNullOrBlank()

// Your real AdMob ids go in keystore.properties (git-ignored): admobAppId=ca-app-pub-...~..., admobBannerId=ca-app-pub-.../...
val testAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"
val admobAppId: String = keystoreProps.getProperty("admobAppId") ?: "ca-app-pub-3014127140592916~6166972880"
val admobBannerId: String = keystoreProps.getProperty("admobBannerId") ?: "ca-app-pub-3014127140592916/1318291689"

android {
    namespace = "com.appsync.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.appsync.app"
        minSdk = 24
        targetSdk = 34
        versionCode = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 4
        versionName = (project.findProperty("appVersionName") as String?) ?: "2.0.0"
        buildConfigField("boolean", "SHIZUKU_ENABLED", "true")
        buildConfigField("boolean", "ADS_ENABLED", "false")
    }

    sourceSets {
        getByName("main") {
            // AGP 9 built-in Kotlin discovers additional Kotlin roots through kotlin.directories.
            kotlin.directories += "src/github/java"
        }
    }

    signingConfigs {
        if (hasCiSigningKey) {
            create("betaCi") {
                storeFile = rootProject.file(ciKeystorePath!!)
                storePassword = ciStorePassword
                keyAlias = ciKeyAlias
                keyPassword = ciKeyPassword
            }
        }
        if (keystoreProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Use the stable Actions key for beta APK upgrades when CI secrets are configured.
            signingConfig = signingConfigs.findByName("betaCi") ?: signingConfigs.getByName("debug")
            // Google's public test ids: debug builds can never show or click real ads.
            resValue("string", "admob_app_id", "ca-app-pub-3940256099942544~3347511713")
            resValue("string", "admob_banner_id", "ca-app-pub-3940256099942544/9214589741")
        }
        release {
            resValue("string", "admob_app_id", admobAppId)
            resValue("string", "admob_banner_id", admobBannerId)
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        // AGP 9 disables generated resource values by default; this app uses resValue for AdMob IDs.
        resValues = true
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // QR code: generate (zxing) and scan (Google code scanner, needs no camera permission)
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // Shizuku: silent installs (GitHub build only)
    "implementation"("dev.rikka.shizuku:api:13.1.5")
    "implementation"("dev.rikka.shizuku:provider:13.1.5")

}
