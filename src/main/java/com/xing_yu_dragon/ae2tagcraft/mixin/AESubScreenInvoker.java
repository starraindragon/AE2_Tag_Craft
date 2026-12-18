package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.AESubScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 调用 AESubScreen 的 protected returnToParent()，用于选完标签后回到样板编码终端。
 */
@Mixin(AESubScreen.class)
public interface AESubScreenInvoker {

    @Invoker("returnToParent")
    void ae2tagcraft$returnToParent();
}
