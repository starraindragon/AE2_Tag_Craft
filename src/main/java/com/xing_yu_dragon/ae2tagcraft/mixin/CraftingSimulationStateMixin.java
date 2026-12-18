package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.crafting.CraftingCalculation;
import appeng.crafting.CraftingPlan;
import appeng.crafting.inv.CraftingSimulationState;
import com.xing_yu_dragon.ae2tagcraft.ae2.PlanFinalProducers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CraftingSimulationState.class)
public abstract class CraftingSimulationStateMixin {

    @Inject(method = "buildCraftingPlan", at = @At("RETURN"))
    private static void ae2tagcraft$finishPlan(CraftingSimulationState state, CraftingCalculation calculation,
                                               long calculatedAmount,
                                               CallbackInfoReturnable<CraftingPlan> cir) {
        PlanFinalProducers.finishPlan(calculation, cir.getReturnValue());
    }
}
