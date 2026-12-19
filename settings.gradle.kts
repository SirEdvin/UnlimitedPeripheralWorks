pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://repo.repsy.io/siredvin/default") {
            name = "Repsy"
            content { includeGroupByRegex("site.siredvin.*") }
        }
        maven("https://maven.minecraftforge.net/")
        maven("https://maven.neoforged.net/releases/")
        maven("https://maven.parchmentmc.org/")
        maven("https://repo.spongepowered.org/repository/maven-public/")
    }

    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "org.spongepowered.mixin") {
                useModule("org.spongepowered:mixingradle:${requested.version}")
            }
            if (requested.id.id.startsWith("site.siredvin.")) {
                useModule("site.siredvin:modding-buildenv:${requested.version}")
            }
        }
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs121") { from(files("gradle/libs121.versions.toml")) }
    }
}

rootProject.name = "UnlimitedPeripheralWorks"

include(":core")
include(":forge")
include(":fabric")
include(":typed-peripheral-unlimitedperipheralworks")
include(":typescript-tests")

for (project in rootProject.children) {
    project.projectDir = file("projects/${project.name}")
}

stonecutter {
    create("core", "fabric", "forge") {
        versions(*providers.gradleProperty("maintainedMinecraftVersions").get().split(',').toTypedArray())
        vcsVersion = "1.20.1"
    }
}

for (version in providers.gradleProperty("maintainedMinecraftVersions").get().split(',')) {
    val node = project(":forge:$version")
    node.buildFileName = rootDir.resolve("gradle/forge-$version.gradle.kts").relativeTo(node.projectDir).path
}
