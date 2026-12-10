plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

android {
    namespace = "app.plainwright.page"
    compileSdk = 36
    // The Jetpack PDF viewer is built against SDK extension 19 (platform "android-36-ext19").
    compileSdkExtension = 19

    defaultConfig {
        // Never change the application ID after the first release.
        applicationId = "app.plainwright.page"
        minSdk = 30 // Android 11
        targetSdk = 36 // Android 16
        // Raise versionCode by 1 for every release; versionName follows CHANGELOG.md.
        versionCode = 2
        versionName = "0.0.2"
    }

    androidResources {
        localeFilters += listOf("en")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

ksp {
    // Keep every database version's layout in git, so later versions can move recent files forward safely.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":common"))

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.compose.material.icons.extended)
    // The reader: Google's Jetpack PDF viewer, a Fragment hosted inside Compose.
    implementation(libs.androidx.pdf.viewer.fragment)
    implementation(libs.androidx.fragment.compose)
    implementation(libs.androidx.fragment.ktx)
    // The PDF viewer's own views are Material Components, so the window theme comes from here.
    implementation(libs.material)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
