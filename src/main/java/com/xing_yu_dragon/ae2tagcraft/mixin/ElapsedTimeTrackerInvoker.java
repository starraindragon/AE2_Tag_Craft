package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEKeyType;
import appeng.crafting.execution.ElapsedTimeTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ElapsedTimeTracker.class)
public interface ElapsedTimeTrackerInvoker {

    @Invoker("decrementItems")
    void ae2tagcraft$decrementItems(long itemDiff, AEKeyType keyType);
}
