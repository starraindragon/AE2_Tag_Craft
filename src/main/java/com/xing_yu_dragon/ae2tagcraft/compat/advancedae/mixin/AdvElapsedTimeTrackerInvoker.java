package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.stacks.AEKeyType;
import net.pedroksl.advanced_ae.common.logic.ElapsedTimeTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = ElapsedTimeTracker.class, remap = false)
public interface AdvElapsedTimeTrackerInvoker {

    @Invoker("decrementItems")
    void ae2tagcraft$decrementItems(long itemDiff, AEKeyType keyType);
}
