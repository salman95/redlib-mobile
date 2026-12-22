pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "RedlibMobile"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// The iOS app is an Xcode project in iosApp/ that builds and embeds :shared.
include(":shared")
include(":androidApp")
