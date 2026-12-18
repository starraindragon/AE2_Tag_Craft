package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.me.service.helpers.NetworkCraftingProviders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(NetworkCraftingProviders.class)
public interface NetworkCraftingProvidersAccessor {

    @Accessor("craftableItems")
    Map<AEKey, Object> ae2tagcraft$getCraftableItems();

    @Accessor("craftableItemsList")
    KeyCounter ae2tagcraft$getCraftableItemsList();
}
