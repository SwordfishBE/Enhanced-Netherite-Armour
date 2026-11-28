package net.ena.mixin;

import net.ena.recipe.WolfArmorPlatingRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RepairItemRecipe.class)
abstract class RepairItemRecipeMixin {
    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"))
    private void ena$preserveWolfArmorPlating(CraftingInput input, CallbackInfoReturnable<ItemStack> cir) {
        WolfArmorPlatingRecipe.preservePlatingOnRepair(cir.getReturnValue(), input.items());
    }
}
