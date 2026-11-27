pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "PyMentor"

include(":app")
include(":core:common")
include(":core:device")
include(":core:model")
include(":core:database")
include(":core:storage")
include(":ai:runtime")
include(":ai:modelmanager")
include(":ai:prompts")
include(":ai:benchmark")
include(":ai:voice")
include(":python:executor")
include(":python:sandbox")
include(":feature:ide")
include(":feature:tasks")
include(":feature:projects")
include(":feature:tutor")
