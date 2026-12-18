package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.crafting.CraftBranchFailure;
import appeng.crafting.CraftingTreeProcess;
import appeng.crafting.inv.CraftingSimulationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CraftingTreeProcess.class)
public interface CraftingTreeProcessAccessor {

    @Accessor("possible")
    boolean ae2tagcraft$isPossible();

    @Accessor("possible")
    void ae2tagcraft$setPossible(boolean possible);

    @Accessor("details")
    IPatternDetails ae2tagcraft$getDetails();

    @Invoker("limitsQuantity")
    boolean ae2tagcraft$limitsQuantity();

    @Invoker("notRecursive")
    boolean ae2tagcraft$notRecursive(IPatternDetails details);

    @Invoker("request")
    void ae2tagcraft$request(CraftingSimulationState inv, long times)
            throws CraftBranchFailure, InterruptedException;
}
