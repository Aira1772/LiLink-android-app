import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "top.lilink.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "top.lilink.app"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Production host by default; a local stack is opt-in per build:
        //   ./gradlew :app:assembleDebug -Plilink.apiBaseUrl=http://10.0.0.254:4000/v1
        // BuildConfig is compiled in, so the value is baked into the APK rather than read at runtime.
        val apiBaseUrl = (project.findProperty("lilink.apiBaseUrl") as String?) ?: "https://api.lilink.top/v1"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        debug {
            // No applicationIdSuffix: debug and release both install as top.lilink.app, so the
            // package name on the device is the one users see in the store listing.
            versionNameSuffix = "-debug"
        }
        release {
            // TODO(P5): enable R8 + resource shrinking once the real screens exist.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Per-ABI release builds for GitHub Releases distribution:
            // armeabi-v7a (32-bit), arm64-v8a (64-bit), x86_64 (emulator/PC).
            // Signed with the same lilink-release.p12 key, so all variants upgrade each other.
            splits {
                abi {
                    isEnable = true
                    reset()
                    include("armeabi-v7a", "arm64-v8a", "x86_64")
                    isUniversalApk = false
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // minSdk 23 + java.time / java.util.function on the KGP side.
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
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
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    // 15-minute reveal fallback when the exact alarm cannot be scheduled (§6.4).
    implementation(libs.androidx.work.runtime.ktx)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    // Coupon redemption and referral QR codes render offline, so the encoder ships in the APK.
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
