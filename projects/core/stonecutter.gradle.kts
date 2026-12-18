plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.20.1"

stonecutter parameters {
    replacements.string(current.parsed >= "1.21") {
        replace("ResourceLocation(PeripheralWorksCore.MOD_ID,", "ResourceLocation.fromNamespaceAndPath(PeripheralWorksCore.MOD_ID,")
        replace("ResourceLocation(ComputerCraftAPI.MOD_ID,", "ResourceLocation.fromNamespaceAndPath(ComputerCraftAPI.MOD_ID,")
        replace("import net.minecraftforge.common.ForgeConfigSpec", "import net.neoforged.neoforge.common.ModConfigSpec as ForgeConfigSpec")
    }
}
