# UnlimitedPeripheralWorks
[![Download UnlimitedPeripheralWorks on CurseForge](https://img.shields.io/static/v1?label=Download&message=Curseforge&color=E04E14&logoColor=E04E14&logo=CurseForge)][CurseForge]
[![DownloadUnlimitedPeripheralWorks on Modrinth](https://img.shields.io/static/v1?label=Download&color=00AF5C&logoColor=00AF5C&logo=Modrinth&message=Modrinth)][Modrinth]

This mod provide a lot of integrations and extension for minecraft and other mods! You can find list of available integrations and another features in [documentation](https://docs.siredvin.site/UnlimitedPeripheralWorks/)

[AE2 Pattern Pedestal API definitions](projects/typed-peripheral-unlimitedperipheralworks/integrations/ae2PatternPedestal.ts)

## Building and testing

Run the Gradle 9.9.1 wrapper on JDK 25 for Stonecutter 0.10.1, including in your IDE. Install JDK 17 for Minecraft 1.20.1 (Fabric/Forge) and JDK 21 for 1.21.1 (Fabric/NeoForge). The `forge` tree selects the native loader for each game version. `core`, `fabric` and `forge` share sources under `projects/<tree>/src`; incompatible files and version-specific data live in `versions/<game>/src` under each tree. Keep the two TypeScript projects unversioned.

```sh
./gradlew build --no-daemon
./gradlew :typescript-tests:compileTestLua --no-daemon
xvfb-run -a ./gradlew gameTest --no-daemon -PminimalTestEnvironment
xvfb-run -a ./gradlew clientGameTest --no-daemon -PminimalTestEnvironment
```

Run a single node with e.g. `:fabric:1.20.1:build` or `:forge:1.21.1:runGameTestServer`. The latter needs the **full** environment to exercise Ars Nouveau's magic tomes. Minimal runs cover AE2 where supported (both 1.20.1 loaders and 1.21.1 NeoForge); Fabric 1.21.1 has no AE2 integration. Use `-PtestWithoutAE2` with minimal mode to check optional loading. Test reports are in `projects/<loader>/versions/<game>/build/test-results/`. Do not distribute minimal builds.

For GTCEu add `-PminimalTestEnvironment -PgtceuTestEnvironment -PtestiariumTags=gtceu -PtestiariumClientTags=gtceu` to `:forge:1.20.1:runGameTestServer`, `:forge:1.21.1:runGameTestServer` or `:forge:1.21.1:runClientGameTest`. NeoForge uses the checksum-pinned GTCEu 7.1.0 snapshot `7.1.0-20250727.073327-6` with the [dedicated server fix](https://github.com/GregTechCEu/GregTech-Modern/pull/3542). The stable 7.0.2 build loads `ClientLevel` on dedicated servers before tests start. GTCEu remains optional.

`runData` stages each loader's output in `projects/<loader>/versions/<game>/build/datagen`. Use version-qualified tasks and compare with both `src/generated/resources` roots: keep identical files shared and differences in the version roots. **Do not replace tracked data with minimal output**: `-PminimalTestEnvironment` omits optional upgrades and translations. Fabric 1.20.1 datagen alone omits Create and EMI to avoid incompatible development dependencies; the shipped JAR still includes their integrations.

Stonecutter checks in 1.20.1. Switch all trees with `./gradlew 'Set active project to 1.21.1' --no-daemon`, then run `./gradlew :spotlessApply --no-daemon` to normalize switched comments and imports. Build in a **separate** invocation. Before committing run `./gradlew 'Reset active project' --no-daemon`, then `./gradlew :spotlessApply --no-daemon` and rebuild. Never edit generated Stonecutter sources. Production artifacts come from `remapJar` (Fabric), `reobfJar` (Forge), or `jar` (NeoForge). GitHub release assets use `-PreleaseMinecraft=1.20.1` (default) or `1.21.1`; select matching version-qualified publishing tasks. Only the canonical `v1.20.1-*` tag publishes the shared npm package.

[curseforge]: https://www.curseforge.com/minecraft/mc-mods/unlimitedperipheralworks "Download UnlimitedPeripheralWorks from CurseForge"
[modrinth]: https://modrinth.com/mod/unlimitedperipheralworks "Download UnlimitedPeripheralWork from Modrinth"
