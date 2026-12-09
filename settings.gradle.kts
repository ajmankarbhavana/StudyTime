// C:/Users/Saivamshi/AndroidStudioProjects/StudyTime4/settings.gradle.kts

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
    // THIS IS THE ONLY PLACE WHERE 'libs' SHOULD BE CREATED
    versionCatalogs {
        create("libs") {
            from(files("gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "StudyTime4"
include(":app")
