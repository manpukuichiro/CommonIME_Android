plugins {
    alias(libs.plugins.android.application)
}

android {
    ndkVersion = "28.2.13676358"
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    namespace = "com.manpukuichiro.commonime"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.manpukuichiro.commonime"
        minSdk = 30
        targetSdk = 36
        versionCode = 48
        versionName = "1.47"
        val includeX86 = providers.gradleProperty("includeX86_64").orNull == "true"
        ndk { abiFilters += if (includeX86) listOf("arm64-v8a", "x86_64") else listOf("arm64-v8a") }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "src/main/keepRules/rules.keep",
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    androidResources {
        // Small .bin models are mapped directly; .z (gzip) models stay compressed without AAPT2 auto-unzip and are extracted once for mmap.
        noCompress += listOf("bin", "z")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
