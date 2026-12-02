plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val keystorePassword: String? = System.getenv("REDLIB_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: (findProperty("redlibKeystorePassword") as String?)?.takeIf { it.isNotBlank() }

android {
    namespace = "app.redlib.mobile"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.redlib.mobile"
        minSdk = 26
        targetSdk = 35
        // CI builds count up automatically so each APK installs as an update over the last one.
        val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
    }

    // One fixed key for official builds, so new APKs install over old ones. The keystore is in the
    // repo but encrypted; its password comes from the REDLIB_KEYSTORE_PASSWORD secret (CI) or the
    // redlibKeystorePassword Gradle property (local). Without it, builds use the debug key.
    if (keystorePassword != null) {
        signingConfigs {
            create("shared") {
                storeFile = file("signing/redlib.jks")
                storePassword = keystorePassword
                keyAlias = "redlib"
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (keystorePassword != null) "shared" else "debug")
        }
        debug {
            if (keystorePassword != null) signingConfig = signingConfigs.getByName("shared")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.browser)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui)
    implementation(libs.media3.datasource.okhttp)

    testImplementation(libs.junit)
}
