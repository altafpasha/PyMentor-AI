plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.chaquopy)
}

android {
    namespace = "com.pymentor.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pymentor.ai"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "1.2.10"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        ndk {
            abiFilters.addAll(listOf("arm64-v8a", "x86_64"))
        }
    }

    chaquopy {
        defaultConfig {
            version = "3.12"
            val macPython = file("/opt/homebrew/bin/python3.12")
            val envPython = System.getenv("CHAQUOPY_BUILD_PYTHON")
            buildPython(
                when {
                    !envPython.isNullOrBlank() -> envPython
                    macPython.exists() -> macPython.absolutePath
                    else -> "python3.12"
                }
            )
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    kotlinOptions {
        jvmTarget = "21"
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

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:device"))
    implementation(project(":core:database"))
    implementation(project(":core:storage"))
    implementation(project(":ai:runtime"))
    implementation(project(":ai:modelmanager"))
    implementation(project(":ai:prompts"))
    implementation(project(":ai:benchmark"))
    implementation(project(":ai:voice"))
    implementation(files("../ai/voice/libs/sherpa-onnx-2.0.3.aar"))
    implementation(project(":python:executor"))
    implementation(project(":python:sandbox"))
    implementation(project(":feature:ide"))
    implementation(project(":feature:tasks"))
    implementation(project(":feature:projects"))
    implementation(project(":feature:tutor"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation("androidx.graphics:graphics-path:1.0.1")
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
