package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.me.crafting.CraftAmountScreen;
import appeng.client.gui.widgets.NumberEntryWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CraftAmountScreen.class)
public interface CraftAmountScreenAccessor {

    @Accessor("amountToCraft")
    NumberEntryWidget ae2tagcraft$getAmountWidget();
}
