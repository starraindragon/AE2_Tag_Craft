package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.stacks.AEKey;
import net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = AdvCraftingCPULogic.class, remap = false)
public interface AdvCraftingCPULogicInvoker {

    @Invoker("postChange")
    void ae2tagcraft$postChange(AEKey what);

    @Invoker("finishJob")
    void ae2tagcraft$finishJob(boolean success);
}
