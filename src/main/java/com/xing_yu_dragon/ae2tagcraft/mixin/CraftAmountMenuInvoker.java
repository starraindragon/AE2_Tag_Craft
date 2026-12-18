package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEKey;
import appeng.menu.me.crafting.CraftAmountMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CraftAmountMenu.class)
public interface CraftAmountMenuInvoker {

    @Invoker("setWhatToCraft")
    void ae2tagcraft$setWhatToCraft(AEKey whatToCraft, int initialAmount);
}
