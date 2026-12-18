plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.20.1"

stonecutter parameters {
    replacements.string(current.parsed >= "1.21") {
        replace("import net.minecraftforge.", "import net.neoforged.neoforge.")
        replace("storageController.maxSlots", "storageController.maxItemTypes")
        replace("storageController.usedSlots", "storageController.usedItemTypes")
    }
}
