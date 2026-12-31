package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.parts.automation.IOBusPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(IOBusPart.class)
public interface IOBusPartInvoker {

    @Invoker("availableSlots")
    int ae2tagcraft$availableSlots();
}
