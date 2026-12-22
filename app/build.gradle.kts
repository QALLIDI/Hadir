plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "ma.qallidi.hadir"
    compileSdk = 35

    defaultConfig {
        applicationId = "ma.qallidi.hadir"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        // CI sets HADIR_VERSION: the tag for releases (v0.3.0 -> 0.3.0), "0.<run>-dev" for main builds.
        versionName = System.getenv("HADIR_VERSION") ?: "0.0-local"
    }

    // One stable key for every CI build, so a new APK installs over the old one and keeps your data.
    // CI decodes the HADIR_KEYSTORE_BASE64 secret to this path; without it Gradle's random debug key is used.
    val keystorePath: String? = System.getenv("HADIR_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) {
            create("hadir") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("HADIR_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("HADIR_KEY_ALIAS")
                keyPassword = System.getenv("HADIR_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Test version: separate app ("Hadir Test") next to the real one, with the test buttons,
            // so testing never touches your real history or settings.
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
            manifestPlaceholders["appLabel"] = "Hadir Test"
            if (keystorePath != null) signingConfig = signingConfigs.getByName("hadir")
        }
        release {
            manifestPlaceholders["appLabel"] = "Hadir"
            // Production build: R8 shrinks and optimises code and drops unused resources.
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (keystorePath != null) "hadir" else "debug")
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
        // Lint findings are reported (see the lint report artifact) but never block an APK.
        abortOnError = false
        checkReleaseBuilds = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.location)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.biometric)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
