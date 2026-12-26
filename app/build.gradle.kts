plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

// Release signing. The key never goes into git: Gradle reads where it is and its passwords from these Gradle
// properties or environment variables. Without PW_KEYSTORE_PATH, assembleRelease builds an unsigned APK, which is
// what contributors and F-Droid build from a clean checkout.
val releaseSigning = listOf("PW_KEYSTORE_PATH", "PW_KEYSTORE_PASS", "PW_KEY_ALIAS", "PW_KEY_PASS").associateWith {
    providers.gradleProperty(it).orElse(providers.environmentVariable(it)).orNull?.takeIf(String::isNotBlank)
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
        versionCode = 12
        versionName = "0.5.0"
    }

    packaging {
        dex {
            // Compressed in the APK: a download about half as big. The phone unpacks the code once, when it installs the app.
            useLegacyPackaging = true
        }
    }

    androidResources {
        localeFilters += listOf("en")
    }

    // Leave out the list of libraries the build would otherwise add to the APK's signing block, encrypted with a key
    // only Google can read. F-Droid asks apps to turn it off.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        val keystore = releaseSigning["PW_KEYSTORE_PATH"]
        if (keystore != null) {
            val missing = releaseSigning.filterValues { it == null }.keys
            if (missing.isNotEmpty()) {
                throw GradleException(
                    "PW_KEYSTORE_PATH is set, so release builds are signed, but these are missing: ${missing.joinToString()}"
                )
            }
            create("release") {
                storeFile = file(keystore)
                storePassword = releaseSigning["PW_KEYSTORE_PASS"]
                keyAlias = releaseSigning["PW_KEY_ALIAS"]
                keyPassword = releaseSigning["PW_KEY_PASS"]
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Unsigned unless the four PW_ settings above are given.
            signingConfig = signingConfigs.findByName("release")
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

    testOptions {
        unitTests {
            // The Fill & sign tests run the real PDF library, which reads its font files from the app's assets
            // and writes to Android's log.
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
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
    // Fill & sign: Android's own PDF code can only draw pages, so forms, text and signatures are written with
    // PdfBox-Android. BouncyCastle is left out: it is only for PDFs locked with certificates, which Fill & sign
    // doesn't change.
    implementation(libs.pdfbox.android) {
        exclude(group = "org.bouncycastle")
    }
    // The PDF viewer's own views are Material Components, so the window theme comes from here.
    implementation(libs.material)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
}
