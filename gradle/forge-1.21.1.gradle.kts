import net.darkhax.curseforgegradle.TaskPublishCurseForge
import site.siredvin.peripheralium.gradle.mavenDependencies
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID

@Suppress("DSL_SCOPE_VIOLATION")
plugins {
    id("site.siredvin.publishing")
    id("site.siredvin.mod-publishing")
    id("site.siredvin.neoforge")
}
val modVersion: String by extra
val minecraftVersion: String by extra
val commonProject = project(":core:$minecraftVersion")

val minimalTestEnvironment = providers.gradleProperty("minimalTestEnvironment").isPresent
val gtceuTestEnvironment = providers.gradleProperty("gtceuTestEnvironment").isPresent
val neuralTestEnvironment = providers.gradleProperty("neuralTestEnvironment").orElse("none").get()
require(neuralTestEnvironment in setOf("none", "hnn", "extra")) { "neuralTestEnvironment must be none, hnn or extra" }
val gameTestRunDirectory = layout.buildDirectory.dir("gametest-runs/${UUID.randomUUID()}")
val testWithoutAE2 = providers.gradleProperty("testWithoutAE2").isPresent
require(!testWithoutAE2 || minimalTestEnvironment) { "testWithoutAE2 requires minimalTestEnvironment" }

tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileKotlin") {
    source(rootProject.fileTree("projects/core/src/ae2Integration/kotlin"), commonProject.fileTree("src/ae2Integration/kotlin"))
}

val embeddedIntegrationDependencies = configurations.create("embeddedIntegrationDependencies")
val embeddedIntegrationJars = layout.buildDirectory.dir("embedded-integration-dependencies")
val developmentRuntime = configurations.create("developmentRuntime")
val cctTestMod = configurations.create("cctTestMod")
configurations.runtimeClasspath {
    extendsFrom(developmentRuntime)
}

baseShaking {
    projectPart.set("forge")
    integrationRepositories.set(true)
    shake()
}

neoforgeShaking {
    commonProjectName.set("core:$minecraftVersion")
    useAT.set(true)
    extraVersionMappings.set(
        mapOf(
            "computercraft" to "cc-tweaked",
            "peripheralium" to "peripheralium",
            "broccolium" to "broccolium",
            "tweakium" to "tweakium",
        ),
    )
    shake()
}

sourceSets.main {
    kotlin {
        exclude("site/siredvin/peripheralworks/integrations/embers/**")
        exclude("site/siredvin/peripheralworks/integrations/mna/**")
    }
}

val testMod = sourceSets.create("testMod") {
    compileClasspath += sourceSets.main.get().compileClasspath
    compileClasspath += sourceSets.main.get().output
    compileClasspath += commonProject.sourceSets["testMod"].output
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
    runtimeClasspath += sourceSets.main.get().output
    runtimeClasspath += commonProject.sourceSets["testMod"].output
}
configurations.named(testMod.implementationConfigurationName) {
    extendsFrom(cctTestMod)
}
tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileTestModKotlin") {
    source(commonProject.fileTree("src/ae2Test/kotlin"))
    if (!minimalTestEnvironment || gtceuTestEnvironment) {
        source(fileTree("src/gtceuTest/kotlin"))
    }
    // Ars Nouveau is only on the classpath in the full environment.
    if (!minimalTestEnvironment) {
        source(fileTree("src/arsTest/kotlin"))
    }
}

if (minimalTestEnvironment) {
    val excludedIntegrations = listOf(parent!!.projectDir, projectDir)
        .flatMap { it.resolve("src/main/kotlin/site/siredvin/peripheralworks/integrations").listFiles().orEmpty().toList() }
        .filter { it.isDirectory && it.name !in setOf("ae2", "hostilenetworks", "extrahnn") && !(gtceuTestEnvironment && it.name == "gtceu") }
        .map { "**/integrations/${it.name}/**" }
    sourceSets.main { kotlin.exclude(excludedIntegrations) }
    tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileKotlin") { exclude(excludedIntegrations) }
}

repositories {
    // Resolve only the pinned distribution, never the moving snapshot or its development dependencies.
    exclusiveContent {
        forRepository {
            ivy {
                name = "GTCEuPinned"
                url = uri("https://maven.gtceu.com/com/gregtechceu/gtceu/")
                patternLayout { artifact("[module]/7.1.0-SNAPSHOT/[module]-[revision].[ext]") }
                metadataSources { artifact() }
            }
        }
        filter { includeModule("com.gregtechceu.gtceu", "gtceu-1.21.1") }
    }
    maven {
        url = uri("https://cursemaven.com")
        content { includeModule("curse.maven", "extra-hostile-neural-networks-1162278") }
    }
    mavenLocal()
    // location of the maven that hosts JEI files since January 2023
    maven {
        name = "Jared's maven"
        url = uri("https://maven.blamejared.com/")
        content {
            includeGroup("mezz.jei")
        }
    }
    maven {
        name = "Kotlin for Forge"
        url = uri("https://thedarkcolour.github.io/KotlinForForge/")
        content {
            includeGroup("thedarkcolour")
        }
    }
    // Integration dependencies
    maven {
        name = "KliKli Dev Repsy Maven (Occultism)"
        url = uri("https://repo.repsy.io/mvn/klikli-dev/mods")
        content {
            includeGroup("com.klikli_dev")
        }
    }

    maven {
        name = "Curios Maven"
        url = uri("https://maven.theillusivec4.top/")
        content {
            includeGroup("top.theillusivec4.curios")
        }
    }

    maven {
        name = "SBL Maven"
        url = uri("https://dl.cloudsmith.io/public/tslat/sbl/maven/")
        content {
            includeGroup("net.tslat.smartbrainlib")
        }
    }
    maven {
        name = "Geckolib Maven"
        url = uri("https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/")
        content {
            includeGroup("software.bernie.geckolib")
            includeGroupByRegex("software\\.bernie.*")
            includeGroup("com.eliotlash.mclib")
        }
    }
    maven {
        name = "tterrag maven"
        url = uri("https://maven.tterrag.com/")
        content {
            includeGroup("com.tterrag.registrate")
            includeGroup("com.jozufozu.flywheel")
        }
    }
    maven {
        name = "Create maven"
        url = uri("https://maven.createmod.net")
        content {
            includeGroup("com.simibubi.create")
            includeGroup("net.createmod.ponder")
            includeGroup("dev.engine-room.flywheel")
        }
    }
    maven {
        name = "Occultism maven"
        url = uri("https://dl.cloudsmith.io/public/klikli-dev/mods/maven/")
        content {
            includeGroup("com.klikli_dev")
        }
    }
    maven {
        name = "Latvian mods, mostly KubeJS"
        url = uri("https://maven.latvian.dev/releases")
        content {
            includeGroup("dev.latvian.mods")
            includeGroup("dev.latvian.apps")
        }
    }

    maven {
        name = "Dependencies for kubej"
        url = uri("https://jitpack.io")
        content {
            includeGroup("com.github.rtyley")
        }
    }
}

dependencies {
    implementation(libs121.bundles.kotlin)
    listOf(libs121.hostile.networks.get(), libs121.extra.hnn.get(), libs121.placebo.get()).forEach { compileOnly(it) }
    if (minimalTestEnvironment && gtceuTestEnvironment) {
        implementation(libs121.gtceu)
    }
    if (!minimalTestEnvironment || neuralTestEnvironment != "none") {
        runtimeOnly(libs121.hostile.networks)
        runtimeOnly(libs121.placebo)
    }
    if (!minimalTestEnvironment || neuralTestEnvironment == "extra") {
        runtimeOnly(libs121.extra.hnn)
    }
    implementation(libs121.bundles.forge.raw)
    implementation(libs121.bundles.forge.base)
    implementation(libs121.bundles.forge.include)

    runtimeOnly(libs121.bundles.externalMods.forge.runtime)

    if (minimalTestEnvironment) {
        compileOnly(libs121.ae2.forge)
        if (!testWithoutAE2) {
            runtimeOnly(libs121.ae2.forge)
            runtimeOnly(libs121.guideme)
        }
    } else {
        libs121.bundles.externalMods.forge.integrations.full.get().map { compileOnly(it) }
        libs121.bundles.externalMods.forge.integrations.active.get().map { runtimeOnly(it) }
        libs121.bundles.externalMods.forge.integrations.activedep.get().map { runtimeOnly(it) }
    }

    jarJar(libs121.bundles.forge.jjar) {
        isTransitive = false
    }

    add(embeddedIntegrationDependencies.name, libs121.create.forge)
    add(embeddedIntegrationDependencies.name, libs121.gtceu)
    compileOnly(fileTree(embeddedIntegrationJars) { include("*.jar") })

    add(testMod.implementationConfigurationName, libs121.testiarium.core)
    add(testMod.implementationConfigurationName, libs121.testiarium.forge)
    add(testMod.implementationConfigurationName, "site.siredvin:testiarium-core-1.21.1:${libs121.versions.testiarium.get()}:test-mod@jar") {
        isTransitive = false
    }
    add(testMod.implementationConfigurationName, "site.siredvin:testiarium-forge-1.21.1:${libs121.versions.testiarium.get()}:test-mod@jar") {
        isTransitive = false
    }
    add(cctTestMod.name, "site.siredvin:testiarium-core-1.21.1:${libs121.versions.testiarium.get()}:cct-test-mod@jar") {
        isTransitive = false
    }
    add(developmentRuntime.name, libs121.testiarium.forge)
    add(developmentRuntime.name, "site.siredvin:testiarium-forge-1.21.1:${libs121.versions.testiarium.get()}:test-mod@jar") {
        isTransitive = false
    }
    if (!minimalTestEnvironment) add(developmentRuntime.name, "maven.modrinth:refined-storage:lHHiI26k")
}

tasks.named<ProcessResources>(testMod.processResourcesTaskName) {
    from(cctTestMod.map { zipTree(it) }) {
        include("site/siredvin/testiarium/cct/**")
    }
}

neoForge {
    parchment {
        minecraftVersion = libs121.versions.parchmentMc.get()
        mappingsVersion = libs121.versions.parchment.get()
    }
    runs.named("data") {
        programArguments.set(
            listOf(
                "--mod", "peripheralworks", "--all", "--output", layout.buildDirectory.dir("datagen").get().asFile.absolutePath,
                "--existing", commonProject.file("src/main/resources").absolutePath,
                "--existing", rootProject.file("projects/core/src/main/resources").absolutePath,
                "--existing", rootProject.file("projects/forge/src/main/resources").absolutePath,
                "--existing", file("src/main/resources").absolutePath,
            ),
        )
    }
    val peripheralworks = mods.named("peripheralworks")
    val peripheralworksTestMod by mods.registering {
        sourceSet(testMod)
        sourceSet(commonProject.sourceSets["testMod"])
    }
    runs {
        configureEach {
            if (name !in setOf("gameTestServer", "clientGameTest")) loadedMods.set(setOf(peripheralworks.get()))
        }
        register("gameTestServer") {
            type = "gameTestServer"
            gameDirectory = gameTestRunDirectory.get().asFile
            systemProperty("neoforge.enabledGameTestNamespaces", "peripheralworks_testmod")
            systemProperty("testiarium.tags", providers.gradleProperty("testiariumTags").orElse(if (minimalTestEnvironment) "peripheralworks,ae2,ae2-configurable-peripherals" else "peripheralworks").get())
            systemProperty("testiarium.structures", commonProject.layout.buildDirectory.dir("resources/testMod/gameteststructures").get().asFile.absolutePath)
            systemProperty("testiarium.fixture-source", rootProject.file("projects/core/src/testMod/resources/gameteststructures").absolutePath)
            systemProperty("testiarium.cct-fixtures", commonProject.layout.buildDirectory.dir("resources/testMod/computer").get().asFile.absolutePath)
            systemProperty("testiarium.gametest-report", layout.buildDirectory.file(if (gtceuTestEnvironment) "test-results/gtceu-server-gametest.xml" else "test-results/peripheralworks-gametest.xml").get().asFile.absolutePath)
            jvmArgument("-ea")
            programArgument("--nogui")
            loadedMods.add(peripheralworks.get())
            loadedMods.add(peripheralworksTestMod.get())
        }
        register("clientGameTest") {
            type = "client"
            gameDirectory = if (gtceuTestEnvironment) gameTestRunDirectory.get().asFile else layout.buildDirectory.dir("client-runs/${UUID.randomUUID()}").get().asFile
            systemProperty("neoforge.enabledGameTestNamespaces", "peripheralworks_testmod")
            systemProperty("testiarium.client", "true")
            systemProperty("testiarium.tags", providers.gradleProperty("testiariumClientTags").orElse("network-manager-client,display-pedestal-client").get())
            systemProperty("testiarium.structures", commonProject.layout.buildDirectory.dir("resources/testMod/gameteststructures").get().asFile.absolutePath)
            systemProperty("testiarium.cct-fixtures", commonProject.layout.buildDirectory.dir("resources/testMod/computer").get().asFile.absolutePath)
            systemProperty("testiarium.gametest-report", layout.buildDirectory.file(if (gtceuTestEnvironment) "test-results/gtceu-client-gametest.xml" else "test-results/network-manager-client-gametest.xml").get().asFile.absolutePath)
            systemProperty("testiarium.screenshots", layout.buildDirectory.dir("screenshots/network-manager-client").get().asFile.absolutePath)
            jvmArgument("-ea")
            loadedMods.add(peripheralworks.get())
            loadedMods.add(peripheralworksTestMod.get())
        }
    }
}

val extractEmbeddedIntegrationDependencies by tasks.register<Copy>("extractEmbeddedIntegrationDependencies") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    val gtceuJar = embeddedIntegrationDependencies.single { it.name == "gtceu-1.21.1-${libs121.versions.gregtech.get()}.jar" }
    val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(gtceuJar.readBytes()))
    check(digest == "2ff0f11bbcc5198724d932bb9e1d5b4b2796391e9bb323a3331fbf989b239527") {
        "Unexpected GTCEu distribution: $digest"
    }
    from(embeddedIntegrationDependencies.map { zipTree(it) }) {
        include(
            "META-INF/jarjar/Registrate-MC1.21-1.3.0+67.jar",
            "META-INF/jarjar/flywheel-neoforge-1.21.1-1.0.6.jar",
            "META-INF/jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar",
            "META-INF/jarjar/ldlib-neoforge-1.21.1-1.0.35.a.jar",
        )
        eachFile { path = name }
        includeEmptyDirs = false
    }
    into(embeddedIntegrationJars)
}

tasks.compileKotlin {
    dependsOn(extractEmbeddedIntegrationDependencies)
    compilerOptions.freeCompilerArgs.add("-Xwarning-level=OVERRIDE_DEPRECATION:disabled")
}

publishingShaking {
    shake()
    project.publishing {
        publications {
            named<MavenPublication>("maven") {
                mavenDependencies {
                    exclude(libs121.testiarium.forge.get())
                    exclude(dependencies.create("maven.modrinth:refined-storage:lHHiI26k"))
                }
            }
        }
    }
}

modPublishing {
    output.set(tasks.jar)
    requiredDependencies.set(
        listOf(
            "cc-tweaked",
            "kotlin-for-forge",
        ),
    )
    shake()
}
tasks.withType<JavaExec>().configureEach {
    if (name == "runGameTestServer" && providers.gradleProperty("neuralTestDisabled").isPresent) {
        doFirst {
            val config = gameTestRunDirectory.get().asFile.resolve("config/peripheralworks.toml")
            config.parentFile.mkdirs()
            config.writeText("[integrations.hostilenetworks]\nenabled=false\n[integrations.extrahnn]\nenabled=false\n")
        }
    }
}

tasks.withType<TaskPublishCurseForge>().configureEach {
    uploadArtifacts.forEach { it.addEnvironment("Client", "Server") }
}

tasks.named("createMinecraftArtifacts") { dependsOn("stonecutterGenerate") }
tasks.named<Jar>("sourcesJar") {
    from(rootProject.file("projects/core/src/ae2Integration/kotlin"), commonProject.file("src/ae2Integration/kotlin"))
}
