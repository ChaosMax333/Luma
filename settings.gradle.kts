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
rootProject.name = "Luma"
include(":app")

if (providers.gradleProperty("grammarCoreLab").orNull == "true") {
    includeBuild("luma-grammar-core") {
        dependencySubstitution {
            substitute(module("de.luma.core:engine")).using(project(":engine"))
        }
    }
}
