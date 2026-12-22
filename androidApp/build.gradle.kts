import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

val keystorePassword: String? = System.getenv("REDLIB_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: (findProperty("redlibKeystorePassword") as String?)?.takeIf { it.isNotBlank() }

android {
    namespace = "app.redlib.mobile"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "app.redlib.mobile"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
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
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.runtime)
    implementation(libs.kotlinx.coroutines.core)
}
