package site.siredvin.peripheralworks.integrations.occultism

import com.klikli_dev.occultism.common.blockentity.GoldenSacrificialBowlBlockEntity
import dan200.computercraft.api.lua.LuaFunction
import site.siredvin.tweakium.modules.peripheral.api.IPeripheralPlugin

class GoldenSacrificialBowlPlugin(private val bowl: GoldenSacrificialBowlBlockEntity) : IPeripheralPlugin {

    @LuaFunction(mainThread = true)
    fun isBusy(): Boolean = bowl.currentRitualRecipe != null

    @LuaFunction(mainThread = true)
    fun getCraftingInformation(): Map<String, Any>? {
        //? if <1.21 {
        if (bowl.currentRitualRecipe == null) {
            return null
        }

        //?} else {
        /*val recipe = bowl.currentRitualRecipe?.value() ?: return null
         */
        //?}
        return mapOf(
            //? if <1.21 {
            "pentacle" to bowl.currentRitualRecipe.pentacleId.toString(),
            "ritual" to bowl.currentRitualRecipe.ritual.ritualID,

            //?} else {
            /*"pentacle" to recipe.pentacleId.toString(),
            "ritual" to recipe.ritualType.toString(),
             */
            //?}
            "itemUseFulfilled" to bowl.itemUseFulfilled(),
            "sacrificeFulfilled" to bowl.sacrificeFulfilled(),
            //? if <1.21 {
            "leftTime" to bowl.currentRitualRecipe.duration - bowl.currentTime,

            //?} else {
            /*"leftTime" to recipe.duration - bowl.currentTime,
             */
            //?}
        )
    }
}
