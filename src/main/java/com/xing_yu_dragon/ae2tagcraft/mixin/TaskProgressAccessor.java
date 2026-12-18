package com.xing_yu_dragon.ae2tagcraft.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "appeng.crafting.execution.ExecutingCraftingJob$TaskProgress")
public interface TaskProgressAccessor {

    @Accessor("value")
    long ae2tagcraft$getValue();
}
