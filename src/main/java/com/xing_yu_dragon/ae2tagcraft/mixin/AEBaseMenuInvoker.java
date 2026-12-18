package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.networking.security.IActionHost;
import appeng.menu.AEBaseMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.function.Consumer;

/**
 * 通过 Mixin 的 @Invoker 调用 AEBaseMenu 的 protected 客户端动作注册/发送方法。
 */
@Mixin(AEBaseMenu.class)
public interface AEBaseMenuInvoker {

    @Invoker("registerClientAction")
    void ae2tagcraft$registerClientAction(String name, Class<?> argClass, Consumer<?> handler);

    @Invoker("registerClientAction")
    void ae2tagcraft$registerClientActionNoArg(String name, Runnable handler);

    @Invoker("sendClientAction")
    void ae2tagcraft$sendClientAction(String action, Object arg);

    @Invoker("sendClientAction")
    void ae2tagcraft$sendClientActionNoArg(String action);

    @Invoker("getActionHost")
    IActionHost ae2tagcraft$getActionHost();
}
