package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEKey;
import appeng.helpers.InterfaceLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 读取 InterfaceLogic 的私有发货入口，供 Data Energistics 的接口子类兼容层复用。
 */
@Mixin(InterfaceLogic.class)
public interface InterfaceLogicInvoker {

    @Invoker("handleCrafting")
    boolean ae2tagcraft$handleCrafting(int slot, AEKey key, long amount);
}
