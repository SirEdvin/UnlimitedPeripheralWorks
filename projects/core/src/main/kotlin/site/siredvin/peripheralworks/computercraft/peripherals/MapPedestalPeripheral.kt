package site.siredvin.peripheralworks.computercraft.peripherals

import dan200.computercraft.api.lua.LuaFunction
import dan200.computercraft.api.lua.MethodResult
import net.minecraft.core.Direction
import net.minecraft.world.item.Items
import net.minecraft.world.item.MapItem
import net.minecraft.world.level.material.MapColor
import site.siredvin.peripheralworks.common.block.BasePedestal
import site.siredvin.peripheralworks.common.blockentity.MapPedestalBlockEntity
import site.siredvin.peripheralworks.common.configuration.PeripheralWorksConfig
import site.siredvin.peripheralworks.computercraft.operations.UnconditionalFreeOperations
import site.siredvin.peripheralworks.computercraft.plugins.PedestalInventoryPlugin
import site.siredvin.tweakium.modules.peripheral.OwnedPeripheral
import site.siredvin.tweakium.modules.peripheral.owner.BlockEntityPeripheralOwner
import site.siredvin.tweakium.modules.peripheral.representation.LuaRepresentation

class MapPedestalPeripheral(private val blockEntity: MapPedestalBlockEntity) :
    OwnedPeripheral<BlockEntityPeripheralOwner<MapPedestalBlockEntity>>(
        TYPE,
        BlockEntityPeripheralOwner(blockEntity, facingProperty = BasePedestal.FACING),
    ) {
    companion object {
        const val TYPE = "map_pedestal"
    }

    init {
        peripheralOwner.attachOperations(cooldownThreshold = PeripheralWorksConfig.cooldownTresholdLevel)
        addPlugin(PedestalInventoryPlugin(blockEntity))
        addOperations(listOf(UnconditionalFreeOperations.UPDATE_MAP, UnconditionalFreeOperations.EXTRACT_MAP))
    }

    override val isEnabled: Boolean
        get() = PeripheralWorksConfig.enableMapPedestal

    @LuaFunction(mainThread = true)
    fun getData(): MethodResult {
        return peripheralOwner.withOperation(UnconditionalFreeOperations.EXTRACT_MAP, null, {
            val savedData =
                MapItem.getSavedData(blockEntity.storedStack, peripheralOwner.level!!) ?: return@withOperation MethodResult.of(
                    null,
                    "Cannot get information from map",
                )
            val data = mutableMapOf<String, Any>()
            val facing = if (peripheralOwner.facing == Direction.UP || peripheralOwner.facing == Direction.DOWN) {
                Direction.EAST
            } else {
                peripheralOwner.facing
            }
            data["colors"] = savedData.colors.map { MapColor.getColorFromPackedId(it.toInt()) }
            data["scale"] = savedData.scale
            data["banners"] = savedData.banners.map {
                val mapData = mutableMapOf<String, Any>()
                //? if <1.21 {
                if (it.name != null) {
                    mapData["name"] = it.name!!.string

                    //?} else {
                /*if (it.name.isPresent) {
                    mapData["name"] = it.name.get().string
                 */
                    //?}
                }
                mapData["pos"] = LuaRepresentation.forBlockPos(it.pos, facing, peripheralOwner.pos)
                mapData["color"] = it.color.getName()
                return@map mapData
            }
            return@withOperation MethodResult.of(data)
        })
    }

    @LuaFunction(mainThread = true)
    fun updateData(): MethodResult {
        return peripheralOwner.withOperation(UnconditionalFreeOperations.UPDATE_MAP, null, {
            val savedData = MapItem.getSavedData(blockEntity.storedStack, peripheralOwner.level!!)
                ?: return@withOperation MethodResult.of(null, "Cannot get information from map")
            peripheralOwner.owner?.let { (Items.FILLED_MAP as MapItem).update(peripheralOwner.level!!, it, savedData) }
            return@withOperation MethodResult.of(true)
        })
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MapPedestalPeripheral) return false
        if (!super.equals(other)) return false

        if (blockEntity != other.blockEntity) return false

        return true
    }

    override fun hashCode(): Int {
        var result = super.hashCode()
        result = 31 * result + blockEntity.hashCode()
        return result
    }
}
