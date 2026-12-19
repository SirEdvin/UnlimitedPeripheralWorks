@Suppress("DSL_SCOPE_VIOLATION")
plugins {
    id("site.siredvin.vanilla")
    // Loom 1.18 run tasks resolve a classpath variant from every project the Fabric module depends on.
    id("net.fabricmc.fabric-loom-companion")
    id("site.siredvin.publishing")
}

val modVersion: String by extra
val minecraftVersion: String by extra
val modBaseName: String by extra

val is121 = sc.current.parsed >= "1.21"

baseShaking {
    projectPart.set("common")
    integrationRepositories.set(true)
    shake()
}

vanillaShaking {
    accessWideners.add(parent!!.file("src/main/resources/peripheralworks-common.accesswidener").absolutePath)
    accessWideners.add(file("src/main/resources/peripheralworks.accesswidener").absolutePath)
    shake()
}

val testMod = sourceSets.create("testMod") {
    compileClasspath += sourceSets.main.get().compileClasspath
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
    runtimeClasspath += sourceSets.main.get().output
}

val minimalTestEnvironment = providers.gradleProperty("minimalTestEnvironment").isPresent
if (minimalTestEnvironment) {
    // Filter compilation, not Stonecutter generation: Fabric 1.21.1 still consumes the shared EMI sources.
    tasks.compileKotlin { exclude("site/siredvin/peripheralworks/integrations/**") }
}

repositories {
    mavenLocal()
}

dependencies {
    if (is121) {
        implementation(libs121.bundles.kotlin)
        implementation(libs121.bundles.cccommon.minimal)
        compileOnly(libs121.emi.common)
        api(libs121.bundles.apicommon)
        compileOnly(libs121.mixin)
    } else {
        implementation(libs.bundles.kotlin)
        implementation(if (minimalTestEnvironment) libs.bundles.cccommon.minimal else libs.bundles.cccommon)
        api(libs.bundles.apicommon)
        compileOnly(libs.mixin)
    }
    val testiarium = (if (is121) libs121.testiarium.core else libs.testiarium.core).get().toString()
    add(testMod.implementationConfigurationName, testiarium)
    for (feature in listOf("test-mod", "cct-test-mod")) {
        add(testMod.implementationConfigurationName, "$testiarium:$feature@jar")
    }
    add(testMod.compileOnlyConfigurationName, if (is121) libs121.bundles.cccommon else libs.bundles.cccommon)
}

tasks.named<ProcessResources>(testMod.processResourcesTaskName) {
    dependsOn(":typescript-tests:compileTestLua")
    from(project(":typescript-tests").layout.buildDirectory.dir("generated/test-lua")) {
        into("computer/tests")
    }
}
