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
}

rootProject.name = "Bondr"
include(":app")

// Build-Cache im Projekt statt in ~/.gradle: CodeQL stellt ~/.gradle aus seinem Cache wieder her,
// dann käme compileKotlin aus dem Cache, der Kotlin-Compiler liefe nicht und die Analyse fände nichts.
buildCache {
    local {
        directory = rootDir.resolve("build/gradle-cache")
    }
}
