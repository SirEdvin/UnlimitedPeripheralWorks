package site.siredvin.peripheralworks.testmod

import dan200.computercraft.api.network.wired.WiredElement
import dan200.computercraft.api.network.wired.WiredElementLookup
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.Level

object AE2TestWiredLookup {
    // A null side requests the unsided CC wired node, not an arbitrary face.
    @Suppress("NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    fun find(level: Level, pos: BlockPos, side: Direction?): WiredElement? = WiredElementLookup.get().find(level, pos, side)
}
