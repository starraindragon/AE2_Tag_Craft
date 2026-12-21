package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.helpers.MultiCraftingTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MultiCraftingTracker.class)
public interface MultiCraftingTrackerInvoker {

    @Invoker("isBusy")
    boolean ae2tagcraft$isBusy(int slot);
}
