package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEKey;
import appeng.crafting.CraftingCalculation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CraftingCalculation.class)
public interface CraftingCalculationInvoker {

    @Invoker("handlePausing")
    void ae2tagcraft$handlePausing() throws InterruptedException;

    @Invoker("addMissing")
    void ae2tagcraft$addMissing(AEKey what, long amount);
}
