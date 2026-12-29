plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.ratatosk"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        // Permanent: changing this would make updates install as a different app, without the person's library.
        applicationId = "io.github.dapperdodger.ratatosk"
        minSdk = 33
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The key only exists on Tim's PC and in GitHub Actions secrets. Without it a release build stays unsigned.
    val keystore = System.getenv("RATATOSK_KEYSTORE")
    if (!keystore.isNullOrEmpty()) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("RATATOSK_KEYSTORE_PASSWORD")
            keyAlias = "ratatosk"
            keyPassword = System.getenv("RATATOSK_KEY_PASSWORD")
        }
    }

    buildTypes {
        debug { applicationIdSuffix = ".spike" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = true
        // Versions are pinned on purpose; a new release somewhere must not turn the build red.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)

    implementation("me.saket.telephoto:sub-sampling-image:0.19.0")

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.ext)
    debugImplementation(libs.compose.ui.test.manifest)
}
