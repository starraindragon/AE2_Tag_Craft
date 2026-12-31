package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.GenericStack;
import appeng.crafting.CraftingLink;
import appeng.crafting.inv.ListCraftingInventory;
import net.pedroksl.advanced_ae.common.logic.ElapsedTimeTracker;
import net.pedroksl.advanced_ae.common.logic.ExecutingCraftingJob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(value = ExecutingCraftingJob.class, remap = false)
public interface AdvExecutingCraftingJobAccessor {

    @Accessor("waitingFor")
    ListCraftingInventory ae2tagcraft$getWaitingFor();

    @Accessor("timeTracker")
    ElapsedTimeTracker ae2tagcraft$getTimeTracker();

    @Accessor("finalOutput")
    GenericStack ae2tagcraft$getFinalOutput();

    @Accessor("remainingAmount")
    long ae2tagcraft$getRemainingAmount();

    @Accessor("remainingAmount")
    void ae2tagcraft$setRemainingAmount(long remainingAmount);

    @Accessor("link")
    CraftingLink ae2tagcraft$getLink();

    @Accessor("tasks")
    Map<IPatternDetails, ?> ae2tagcraft$getTasks();

    @Accessor("suspended")
    boolean ae2tagcraft$isSuspended();

    @Accessor("playerId")
    Integer ae2tagcraft$getPlayerId();
}
