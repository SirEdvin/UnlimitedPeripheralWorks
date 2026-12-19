import com.diffplug.gradle.spotless.SpotlessExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    java
    alias(libs.plugins.loom) apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.142" apply false
    id("site.siredvin.root") version "0.9.4"
    id("site.siredvin.release") version "0.9.4"
    id("site.siredvin.linting") version "0.9.4"
    id("com.dorongold.task-tree") version "4.0.0"
    id("com.github.ben-manes.versions") version "0.51.0"
}

val minecraftVersions = providers.gradleProperty("maintainedMinecraftVersions").get().split(',')
val releaseMinecraft = providers.gradleProperty("releaseMinecraft").orElse("1.20.1").get()
require(releaseMinecraft in minecraftVersions)
val modVersion: String by project
val modVersion121: String by project
val mavenGroup: String by project

tasks.register("gameTest") {
    group = "verification"
    description = "Run server GameTests on all maintained versions and loaders."
    dependsOn(minecraftVersions.flatMap { listOf(":forge:$it:runGameTestServer", ":fabric:$it:runPeripheralWorksGameTest") })
}

tasks.register("clientGameTest") {
    group = "verification"
    description = "Run client GameTests on all maintained versions and loaders."
    dependsOn(minecraftVersions.flatMap { listOf(":forge:$it:runClientGameTest", ":fabric:$it:runPeripheralWorksClientGameTest") })
}

tasks.build {
    dependsOn(minecraftVersions.flatMap { v -> listOf("core", "fabric", "forge").map { ":$it:$v:build" } })
}

val config = subprojectShaking
config.withKotlin.set(true)
// Stonecutter needs the controller flags before the root configures each node's extras.
listOf("core", "fabric", "forge").forEach { evaluationDependsOn(":$it") }
subprojects {
    if (projectDir.parentFile.name != "versions") return@subprojects
    val mc = name
    val legacy = mc == "1.20.1"
    extra["minecraftVersion"] = mc
    if (!legacy) {
        extra["modVersion"] = modVersion121
        extra["MODRINTH_RELEASE_TYPE"] = rootProject.property("MODRINTH_RELEASE_TYPE121")
    }
    config.javaVersion.set(if (legacy) JavaVersion.VERSION_17 else JavaVersion.VERSION_21)
    config.kotlinVersion.set(if (legacy) "2.0.0" else "2.2.0")
    config.setupSubproject(this)
    // Same-named nodes need distinct internal identities, not new Maven coordinates.
    group = "$mavenGroup.${parent!!.name}"
    pluginManager.withPlugin("maven-publish") {
        extensions.configure<PublishingExtension> {
            publications.withType<MavenPublication>().configureEach { groupId = mavenGroup }
        }
    }
    extensions.configure<SpotlessExtension> {
        java { target(emptyList<String>()) }
        kotlin { target(emptyList<String>()) }
        kotlinGradle { target(emptyList<String>()) }
    }
    tasks.withType<KotlinCompile>().configureEach {
        // Switching changes Kotlin's source roots even for byte-identical files.
        inputs.file(project.parent!!.file("stonecutter.gradle.kts"))
        // Both existing lines emit Kotlin 2.2 metadata and JVM interface defaults.
        compilerOptions.languageVersion.set(KotlinVersion.KOTLIN_2_2)
        compilerOptions.apiVersion.set(KotlinVersion.KOTLIN_2_2)
    }
    tasks.withType<ProcessResources>().configureEach { dependsOn("stonecutterGenerate") }
    tasks.withType<Jar>().configureEach { dependsOn("stonecutterGenerate") }
    if (parent!!.name == "core") {
        pluginManager.apply("net.fabricmc.fabric-loom-companion")
    } else {
        val common = project(":core:$mc")
        evaluationDependsOn(common.path)
        val fabric = parent!!.name == "fabric"
        val gtceu = !fabric && !legacy && providers.gradleProperty("gtceuTestEnvironment").isPresent
        val reports = mapOf(
            (if (fabric) "runPeripheralWorksGameTest" else "runGameTestServer") to (if (gtceu) "gtceu-server" else "peripheralworks"),
            (if (fabric) "runPeripheralWorksClientGameTest" else "runClientGameTest") to (if (gtceu) "gtceu-client" else "network-manager-client"),
        )
        tasks.withType<JavaExec>().configureEach {
            val report = reports[name] ?: return@configureEach
            val xml = layout.buildDirectory.file("test-results/$report-gametest.xml")
            doFirst { xml.get().asFile.delete() }
            doLast {
                // Some loaders exit zero even when mod loading failed.
                val result = xml.get().asFile
                check(result.isFile && result.readText().contains("<testcase ")) { "No fresh GameTests in $result" }
            }
        }
        afterEvaluate {
            tasks.withType<ProcessResources>().configureEach { dependsOn(":core:$mc:stonecutterGenerate") }
            tasks.withType<Jar>().configureEach { dependsOn(":core:$mc:stonecutterGenerate") }
            val main = extensions.getByType<SourceSetContainer>().getByName("main")
            val excluded = (main.extensions.getByName("kotlin") as SourceDirectorySet).excludes
            val sharedKotlin = parent!!.file("src/main/kotlin")
            tasks.named<Jar>("sourcesJar") {
                // 0.10 omits compile-excluded integrations from inactive roots, but we publish their sources.
                if (excluded.isNotEmpty()) from(sharedKotlin) { include(excluded) }
                from(common.extensions.getByType<SourceSetContainer>().getByName("main").allSource)
                duplicatesStrategy = DuplicatesStrategy.EXCLUDE
            }
        }
    }
}

// Keep the existing per-game tags and never attach development or test JARs.
githubShaking {
    modBranch.set("multiversion")
    projectRepo.set("unlimitedperipheralworks")
    mastodonProjectName.set("UnlimitedPeripheralWorks")
    useFabric.set(false)
    useForge.set(false)
    shake()
}

extensions.configure<com.github.breadmoirai.githubreleaseplugin.GithubReleaseExtension> {
    val releaseVersion = if (releaseMinecraft == "1.20.1") modVersion else modVersion121
    tagName.set("v$releaseMinecraft-$releaseVersion")
    releaseName.set("Unlimited Peripheral Works $releaseVersion ($releaseMinecraft)")
    overwrite.set(false)
    allowUploadToExisting.set(false)
    gradle.projectsEvaluated {
        releaseAssets.from(project(":fabric:$releaseMinecraft").tasks.named("remapJar"))
        releaseAssets.from(project(":forge:$releaseMinecraft").tasks.named(if (releaseMinecraft == "1.20.1") "reobfJar" else "jar"))
    }
}

repositories { mavenCentral() }

spotless {
    java { target(fileTree("projects") { include("*/src/**/*.java", "*/versions/*/src/**/*.java") }) }
    kotlin {
        target(fileTree("projects") { include("*/src/**/*.kt", "*/versions/*/src/**/*.kt") })
        // ktlint inserts a space that turns Stonecutter conditions into ordinary comments.
        replaceRegex("stonecutter", "// \\?(?= if |})", "//?")
        // Switching adds a blank line before the closing delimiter of inactive blocks.
        replaceRegex("stonecutterEnd", "\\n\\n+(?= *\\*/\\n *//\\?})", "\n")
    }
    kotlinGradle { target("*.gradle.kts", "gradle/*.gradle.kts", "projects/core/*.gradle.kts", "projects/fabric/*.gradle.kts", "projects/forge/*.gradle.kts") }
}
