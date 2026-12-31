package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import com.xing_yu_dragon.ae2tagcraft.compat.advancedae_support.QuantumCrafterCompat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.pedroksl.advanced_ae.common.entities.QuantumCrafterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = QuantumCrafterEntity.class, remap = false)
public abstract class QuantumCrafterEntityMixin {

    @Redirect(
            method = "makeCraftingRecipeList",
            at = @At(
                    value = "INVOKE",
                    target = "Lappeng/api/crafting/PatternDetailsHelper;decodePattern(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Lappeng/api/crafting/IPatternDetails;"))
    private IPatternDetails ae2tagcraft$decodeTaggedCraftingPattern(ItemStack stack, Level level) {
        return QuantumCrafterCompat.decodePattern(stack, level);
    }
}
