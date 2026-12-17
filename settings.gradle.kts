pluginManagement {
    includeBuild("build-logic")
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
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "animal-park-android"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app")

include(":core:data")
include(":core:database")
include(":core:designsystem")
include(":core:domain")
include(":core:i18n")
include(":core:input")
include(":core:model")
include(":core:pictures")
include(":core:sound")
include(":core:speech")
include(":core:ui")
include(":core:world3d")

include(":feature:bear")
include(":feature:beaver")
include(":feature:bee")
include(":feature:chameleon")
include(":feature:dog")
include(":feature:elephant")
include(":feature:fox")
include(":feature:frog")
include(":feature:octopus")
include(":feature:owl")
include(":feature:parrot")
include(":feature:penguin")
include(":feature:rabbit")
include(":feature:rooster")
include(":feature:squirrel")
include(":feature:island")
include(":feature:parentarea")
include(":feature:profiles")
