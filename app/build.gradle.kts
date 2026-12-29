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
        targetSdk = 36
        versionCode = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 4
        versionName = (project.findProperty("appVersionName") as String?) ?: "2.0.0"
        buildConfigField("boolean", "SHIZUKU_ENABLED", "false")
        buildConfigField("boolean", "ADS_ENABLED", "true")
    }

    sourceSets {
        getByName("main") {
            // AGP 9 built-in Kotlin only compiles custom Kotlin roots registered
            // through AndroidSourceSet.kotlin, not AndroidSourceSet.java.
            kotlin.directories += "src/play/java"
        }
    }

    signingConfigs {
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

    // Google Play ads and consent SDKs
    "implementation"("com.google.android.gms:play-services-ads:23.6.0")
    "implementation"("com.google.android.ump:user-messaging-platform:3.1.0")
}

// Safety net for the file you upload to Google Play. A Play release must never
// silently fall back to debug signing or use placeholder/test AdMob configuration.
// Validate Store signing and AdMob configuration immediately before packaging.
// Configure lazily so debug-only builds do not require a release bundle task.
tasks.configureEach {
    if (name == "bundleRelease") {
        doFirst {
            val requiredKeys = listOf(
                "storeFile",
                "storePassword",
                "keyAlias",
                "keyPassword",
                "admobAppId",
                "admobBannerId"
            )
            val missingKeys = requiredKeys.filter { keystoreProps.getProperty(it).isNullOrBlank() }
            if (missingKeys.isNotEmpty()) {
                throw GradleException(
                    "Store release configuration is incomplete in local keystore.properties. " +
                        "Missing: ${missingKeys.joinToString()}. See keystore.properties.example."
                )
            }

            val signingFile = rootProject.file(keystoreProps.getProperty("storeFile"))
            if (!signingFile.isFile) {
                throw GradleException(
                    "Store signing keystore was not found at the configured storeFile path. " +
                        "Check local keystore.properties."
                )
            }

            val configuredAppId = keystoreProps.getProperty("admobAppId")
            val configuredBannerId = keystoreProps.getProperty("admobBannerId")
            if (configuredAppId == testAppId || configuredBannerId == testBannerId ||
                !configuredAppId.startsWith("ca-app-pub-") ||
                !configuredBannerId.startsWith("ca-app-pub-")
            ) {
                throw GradleException(
                    "Configure real AdMob App ID and banner unit ID in local keystore.properties " +
                        "before building the Store bundle."
                )
            }
        }
    }
}
