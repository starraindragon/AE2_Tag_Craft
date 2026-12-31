package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.pedroksl.advanced_ae.common.logic.ExecutingCraftingJob$TaskProgress", remap = false)
public interface AdvTaskProgressAccessor {

    @Accessor("value")
    long ae2tagcraft$getValue();
}
