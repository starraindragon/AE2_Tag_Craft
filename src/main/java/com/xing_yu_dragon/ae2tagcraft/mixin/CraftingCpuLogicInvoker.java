package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEKey;
import appeng.crafting.execution.CraftingCpuLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CraftingCpuLogic.class)
public interface CraftingCpuLogicInvoker {

    @Invoker("postChange")
    void ae2tagcraft$postChange(AEKey what);

    @Invoker("finishJob")
    void ae2tagcraft$finishJob(boolean success);
}
