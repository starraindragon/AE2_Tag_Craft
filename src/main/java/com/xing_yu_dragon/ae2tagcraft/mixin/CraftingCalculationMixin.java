package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.crafting.CraftingCalculation;
import com.xing_yu_dragon.ae2tagcraft.ae2.PlanFinalProducers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CraftingCalculation.class)
public abstract class CraftingCalculationMixin {

    @Inject(method = "runCraftAttempt", at = @At("HEAD"))
    private void ae2tagcraft$beginAttempt(boolean simulate, long amount,
                                          CallbackInfoReturnable<appeng.crafting.CraftingPlan> cir) {
        PlanFinalProducers.beginAttempt((CraftingCalculation) (Object) this);
    }
}
