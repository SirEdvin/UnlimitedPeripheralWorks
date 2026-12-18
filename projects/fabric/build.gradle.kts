import net.darkhax.curseforgegradle.TaskPublishCurseForge
import java.io.ByteArrayInputStream
import java.util.UUID

@Suppress("DSL_SCOPE_VIOLATION")
plugins {
    id("site.siredvin.fabric")
    id("site.siredvin.publishing")
    id("site.siredvin.mod-publishing")
}

val modVersion: String by extra
val minecraftVersion: String by extra
val commonProject = project(":core:$minecraftVersion")
val is121 = sc.current.parsed >= "1.21"
val minimalTestEnvironment = providers.gradleProperty("minimalTestEnvironment").isPresent
val testWithoutAE2 = providers.gradleProperty("testWithoutAE2").isPresent
require(!testWithoutAE2 || minimalTestEnvironment) { "testWithoutAE2 requires minimalTestEnvironment" }

tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileKotlin") {
    if (!is121) source(rootProject.fileTree("projects/core/src/ae2Integration/kotlin"), commonProject.fileTree("src/ae2Integration/kotlin"))
}

baseShaking {
    projectPart.set("fabric")
    integrationRepositories.set(true)
    shake()
}

fabricShaking {
    commonProjectName.set("core:$minecraftVersion")
    createRefmap.set(true)
    stablePlayer.set(true)
    accessWidener.set(commonProject.file("src/main/resources/peripheralworks.accesswidener"))
    extraVersionMappings.set(
        mapOf(
            "computercraft" to "cc-tweaked",
            "peripheralium" to "peripheralium",
            "tweakium" to "tweakium",
            "broccolium" to "broccolium",
        ),
    )
    shake()
}

// Keep the pre-Stonecutter runtime coordinate in both the POM and Gradle metadata.
val coreModule = "${rootProject.property("mavenGroup")}:core"
val implementationDeps = configurations.implementation.get().dependencies
val commonDependency = implementationDeps.withType<ProjectDependency>().single { it.path == commonProject.path }
implementationDeps.remove(commonDependency)
dependencies {
    implementation("$coreModule:$modVersion") {
        commonDependency.excludeRules.forEach { exclude(group = it.group, module = it.module) }
    }
}
configurations.configureEach {
    resolutionStrategy.dependencySubstitution {
        substitute(module(coreModule)).using(project(commonProject.path))
    }
}

if (is121) {
    sourceSets.main {
        kotlin {
            exclude("site/siredvin/peripheralworks/integrations/additionallanterns/**")
            exclude("site/siredvin/peripheralworks/integrations/ae2/**")
            exclude("site/siredvin/peripheralworks/integrations/alloy_forgery/**")
            exclude("site/siredvin/peripheralworks/integrations/create/**")
            exclude("site/siredvin/peripheralworks/integrations/kubejs/**")
            exclude("site/siredvin/peripheralworks/integrations/modern_industrialization/**")
            exclude("site/siredvin/peripheralworks/integrations/naturescompass/**")
            exclude("site/siredvin/peripheralworks/integrations/powah/**")
            exclude("site/siredvin/peripheralworks/integrations/toms_storage/**")
            exclude("site/siredvin/peripheralworks/integrations/universal_shops/**")
        }
    }
} else if (minimalTestEnvironment) {
    val excludedIntegrations = listOf(parent!!.projectDir, projectDir)
        .flatMap { it.resolve("src/main/kotlin/site/siredvin/peripheralworks/integrations").listFiles().orEmpty().toList() }
        .filter { it.isDirectory && it.name != "ae2" }
        .map { "**/integrations/${it.name}/**" }
    sourceSets.main { kotlin.exclude(excludedIntegrations) }
    tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileKotlin") { exclude(excludedIntegrations) }
}

val testMod = sourceSets.create("testMod") {
    compileClasspath += sourceSets.main.get().compileClasspath
    compileClasspath += sourceSets.main.get().output
    compileClasspath += commonProject.sourceSets["testMod"].output
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
    runtimeClasspath += sourceSets.main.get().output
    runtimeClasspath += commonProject.sourceSets["testMod"].output
}
tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileTestModKotlin") {
    if (!is121) source(commonProject.fileTree("src/ae2Test/kotlin"))
}

if (is121) testMod.kotlin.exclude("**/AE2TestWiredLookup.kt")

tasks.named<Jar>("sourcesJar") {
    if (!is121) from(rootProject.file("projects/core/src/ae2Integration/kotlin"), commonProject.file("src/ae2Integration/kotlin"))
}

net.fabricmc.loom.configuration.RemapConfigurations.setupForSourceSet(project, testMod)

loom {
    mods {
        register("peripheralworks-testmod") {
            sourceSet(testMod)
            sourceSet(commonProject.sourceSets["testMod"])
        }
    }
    runs {
        named("data") {
            jvmArguments.set(jvmArguments.get().filterNot { it.startsWith("-Dfabric-api.datagen.output-dir=") })
            property("fabric-api.datagen.output-dir", layout.buildDirectory.dir("datagen").get().asFile.absolutePath)
            // Legacy CC expects newer Create APIs, and EMI picks up Forge classes during datagen.
            if (!is121) property("fabric.debug.disableModIds", "create,emi")
        }
        create("peripheralWorksGameTest") {
            server()
            source(testMod)
            property("fabric-api.gametest", "true")
            property("fabric.debug.disableModIds", "create")
            property("fabric.debug.loadLate", if (is121) "testiarium_testmod" else "testiarium_cct_testmod")
            property("testiarium.tags", providers.gradleProperty("testiariumTags").orElse(if (!is121 && minimalTestEnvironment) "peripheralworks,ae2,ae2-configurable-peripherals" else "peripheralworks").get())
            property("testiarium.structures", commonProject.layout.buildDirectory.dir("resources/testMod/gameteststructures").get().asFile.absolutePath)
            property("testiarium.fixture-source", rootProject.file("projects/core/src/testMod/resources/gameteststructures").absolutePath)
            property("testiarium.cct-fixtures", commonProject.layout.buildDirectory.dir("resources/testMod/computer").get().asFile.absolutePath)
            property("testiarium.gametest-report", layout.buildDirectory.file("test-results/peripheralworks-gametest.xml").get().asFile.absolutePath)
            vmArg("-ea")
            // Saved fixture computers reboot before tests replace them; each run needs an isolated world.
            runDir(layout.buildDirectory.dir("gametest-runs/${UUID.randomUUID()}").get().asFile.absolutePath)
        }
        create("peripheralWorksClientGameTest") {
            client()
            source(testMod)
            property("fabric-api.gametest", "true")
            if (!is121) property("fabric.debug.disableModIds", "create,testiarium_testmod,testiarium_cct_testmod")
            // Testiarium scans only once; register UPW's client cases first.
            property("fabric.debug.loadLate", "testiarium_testmod")
            property("testiarium.client", "true")
            property("testiarium.tags", providers.gradleProperty(if (is121) "testiariumClientTags" else "testiariumTags").orElse(if (is121) "network-manager-client,display-pedestal-client" else "network-manager-client").get())
            property("testiarium.structures", commonProject.layout.buildDirectory.dir("resources/testMod/gameteststructures").get().asFile.absolutePath)
            property("testiarium.gametest-report", layout.buildDirectory.file("test-results/network-manager-client-gametest.xml").get().asFile.absolutePath)
            property("testiarium.screenshots", layout.buildDirectory.dir("screenshots/network-manager-client").get().asFile.absolutePath)
            vmArg("-ea")
            runDir(layout.buildDirectory.dir("client-runs/${UUID.randomUUID()}").get().asFile.absolutePath)
        }
        create("peripheralWorksTestClient") {
            client()
            source(testMod)
            property("fabric-api.gametest", "true")
            property("fabric.debug.disableModIds", "create,testiarium_testmod,testiarium_cct_testmod")
            property("fabric.debug.loadLate", "testiarium_testmod")
            property("testiarium.tags", providers.gradleProperty("testiariumTags").orElse("peripheralworks,ae2-configurable-peripherals").get())
            property("testiarium.structures", commonProject.layout.buildDirectory.dir("resources/testMod/gameteststructures").get().asFile.absolutePath)
            property("testiarium.fixture-source", rootProject.file("projects/core/src/testMod/resources/gameteststructures").absolutePath)
            property("testiarium.cct-fixtures", commonProject.layout.buildDirectory.dir("resources/testMod/computer").get().asFile.absolutePath)
            vmArg("-ea")
            runDir("run/test-client")
        }
    }
}

if (is121) {
    tasks.named<JavaExec>("runPeripheralWorksGameTest") {
        standardInput = ByteArrayInputStream("true\n".toByteArray())
    }
}

repositories {
    maven("https://oss.sonatype.org/content/repositories/snapshots") { content { includeGroup("me.lucko") } }
    maven("https://maven.draylar.dev/releases") { content { includeGroup("dev.draylar") } }
    mavenLocal()
    maven("https://maven.fabricmc.net/") { content { includeGroup("teamreborn") } }
    maven("https://maven.blamejared.com/") { content { includeGroup("mezz.jei") } }
    maven("https://maven.wispforest.io") {
        content {
            includeGroup("io.wispforest")
            includeGroup("io.wispforest.endec")
        }
    }
    maven("https://maven.nucleoid.xyz") {
        content {
            includeGroup("eu.pb4")
            includeGroup("xyz.nucleoid")
        }
    }
    maven("https://maven.terraformersmc.com/") {
        content {
            includeGroup("com.terraformersmc")
            includeGroup("dev.emi")
        }
    }
    maven("https://maven.ladysnake.org/releases") {
        content {
            includeGroup("io.github.ladysnake")
            includeGroupByRegex("io\\.github\\.onyxstudios.*")
        }
    }
    maven("https://mvn.devos.one/snapshots/") {
        content {
            includeGroup("com.simibubi.create")
            includeGroup("com.tterrag.registrate_fabric")
            includeGroup("io.github.tropheusj")
            includeGroupByRegex("io\\.github\\.fabricators_of_create.*")
        }
    }
    maven("https://maven.jamieswhiteshirt.com/libs-release/") { content { includeGroup("com.jamieswhiteshirt") } }
    maven("https://modmaven.dev/") { content { includeGroup("com.jozufozu.flywheel") } }
    maven("https://maven.latvian.dev/releases") {
        content {
            includeGroup("dev.latvian.mods")
            includeGroup("dev.latvian.apps")
        }
    }
    maven("https://jitpack.io") {
        content {
            includeGroup("com.github.llamalad7.mixinextras")
            includeGroup("com.github.Chocohead")
            includeGroup("com.github.rtyley")
            includeGroup("com.github.Draylar.omega-config")
        }
    }
}

if (is121) {
    val testiariumMainArtifacts = configurations.detachedConfiguration(
        dependencies.create(libs121.testiarium.core.get()),
        dependencies.create(libs121.testiarium.fabric.get()),
    ).apply { isTransitive = false }

    val testiariumTestArtifacts = configurations.detachedConfiguration(
        dependencies.create("site.siredvin:testiarium-core-1.21.1:${libs121.versions.testiarium.get()}:test-mod@jar"),
        dependencies.create("site.siredvin:testiarium-core-1.21.1:${libs121.versions.testiarium.get()}:cct-test-mod@jar"),
        dependencies.create("site.siredvin:testiarium-fabric-1.21.1:${libs121.versions.testiarium.get()}:test-mod@jar"),
    ).apply { isTransitive = false }

    dependencies {
        modApi(libs121.bundles.externalMods.fabric.integrations.api) {
            exclude("net.fabricmc.fabric-api")
        }

        modImplementation(libs121.bundles.fabric.core)
        modImplementation(libs121.bundles.fabric)

        modCompileOnly(libs121.emi.fabric)
        modCompileOnly(libs121.endec)
        modCompileOnly(libs121.automobility.fabric)
        modImplementation(libs121.bundles.ccfabric) {
            exclude("net.fabricmc.fabric-api")
            exclude("net.fabricmc", "fabric-loader")
            exclude("mezz.jei")
        }
        modImplementation(libs121.bundles.fabric.include) {
            isTransitive = false
        }
        include(libs121.bundles.fabric.include)

        modRuntimeOnly(libs121.bundles.externalMods.fabric.runtime) {
            exclude("net.fabricmc.fabric-api")
            exclude("net.fabricmc", "fabric-loader")
        }

        libs121.bundles.externalMods.fabric.integrations.full.get().map { modCompileOnly(it) }
        runtimeOnly(libs121.endec)
        runtimeOnly(libs121.endec.gson)
        runtimeOnly(libs121.endec.jankson)
        runtimeOnly(libs121.endec.netty)
        if (!minimalTestEnvironment) {
            libs121.bundles.externalMods.fabric.integrations.active.get().map { modRuntimeOnly(it) }
            libs121.bundles.externalMods.fabric.integrations.activedep.get().map { modRuntimeOnly(it) }
        }

        add("modTestModImplementation", files(testiariumMainArtifacts))
        add("modTestModImplementation", files(testiariumTestArtifacts))
    }
} else {
    val testiariumCctArtifacts = configurations.detachedConfiguration(
        project.dependencies.create("site.siredvin:testiarium-core-1.20.1:${libs.versions.testiarium.get()}:cct-test-mod@jar"),
        project.dependencies.create("site.siredvin:testiarium-fabric-1.20.1:${libs.versions.testiarium.get()}:cct-test-mod@jar"),
    ).apply { isTransitive = false }

    val testiariumTestModArtifacts = configurations.detachedConfiguration(
        project.dependencies.create("site.siredvin:testiarium-core-1.20.1:${libs.versions.testiarium.get()}:test-mod@jar"),
    ).apply { isTransitive = false }

    val testiariumMainArtifacts = configurations.detachedConfiguration(
        project.dependencies.create("site.siredvin:testiarium-core-1.20.1:${libs.versions.testiarium.get()}"),
        project.dependencies.create("site.siredvin:testiarium-fabric-1.20.1:${libs.versions.testiarium.get()}"),
    ).apply { isTransitive = false }

    dependencies {
        modApi(libs.bundles.externalMods.fabric.integrations.api) {
            exclude("net.fabricmc.fabric-api")
        }

        modImplementation(libs.bundles.fabric.core)
        modImplementation(libs.bundles.fabric)
        modImplementation(libs.bundles.ccfabric) {
            exclude("net.fabricmc.fabric-api")
            exclude("net.fabricmc", "fabric-loader")
            exclude("mezz.jei")
        }
        modImplementation(libs.bundles.fabric.include) {
            isTransitive = false
        }
        include(libs.bundles.fabric.include)

        modRuntimeOnly(libs.bundles.externalMods.fabric.runtime) {
            exclude("net.fabricmc.fabric-api")
            exclude("net.fabricmc", "fabric-loader")
        }

        if (minimalTestEnvironment) {
            if (testWithoutAE2) {
                modCompileOnly(libs.ae2.fabric)
            } else {
                modImplementation(libs.ae2.fabric)
            }
        } else {
            modRuntimeOnly(libs.jade.fabric)
            libs.bundles.externalMods.fabric.integrations.full.get().map { modCompileOnly(it) }
            libs.bundles.externalMods.fabric.integrations.active.get().map { modRuntimeOnly(it) }
            libs.bundles.externalMods.fabric.integrations.activedep.get().map { modRuntimeOnly(it) }
        }

        add("modTestModImplementation", libs.bundles.kotlin)
        add("modTestModImplementation", libs.bundles.fabric.core)
        add("modTestModImplementation", libs.bundles.ccfabric)
        add("modTestModImplementation", files(testiariumMainArtifacts))
        add(testMod.implementationConfigurationName, files(testiariumTestModArtifacts))
        add("modTestModImplementation", files(testiariumCctArtifacts))
    }
}

publishingShaking {
    shake()
}

modPublishing {
    output.set(tasks.remapJar)
    requiredDependencies.set(
        listOf(
            "cc-tweaked",
            "fabric-language-kotlin",
        ),
    )
    requiredDependenciesCurseforge.add("forge-config-api-port")
    requiredDependenciesModrinth.add("forge-config-api-port")
    shake()
}

tasks.withType<TaskPublishCurseForge>().configureEach {
    uploadArtifacts.forEach { it.addEnvironment("Client", "Server") }
}
