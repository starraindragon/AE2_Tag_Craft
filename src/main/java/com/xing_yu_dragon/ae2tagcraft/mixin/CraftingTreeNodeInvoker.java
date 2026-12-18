package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.KeyCounter;
import appeng.crafting.CraftBranchFailure;
import appeng.crafting.CraftingTreeNode;
import appeng.crafting.inv.CraftingSimulationState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CraftingTreeNode.class)
public interface CraftingTreeNodeInvoker {

    @Invoker("request")
    void ae2tagcraft$request(CraftingSimulationState inv, long requestedAmount,
                             @Nullable KeyCounter containerItems)
            throws CraftBranchFailure, InterruptedException;
}
