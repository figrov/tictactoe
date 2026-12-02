pluginManagement {
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.://googleapis.com") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.://googleapis.com") }
        mavenCentral()
    }
}

rootProject.name = "tictactoe"
include(":app")