package com.xing_yu_dragon.ae2tagcraft.compat.advancedae_support;

import appeng.api.crafting.PatternDetailsTooltip;
import appeng.api.crafting.IPatternDetails.IInput;
import appeng.api.crafting.IPatternDetails.PatternInputSink;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.AECraftingPattern;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagAwarePatternDetails;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedMolecularPatternDetails;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * QuantumCrafter stores AECraftingPattern and calls methods specific to that
 * type. This subclass keeps that type while delegating tag-aware input/output
 * behavior to the normal molecular tag wrapper.
 */
public final class TaggedAECraftingPattern extends AECraftingPattern implements TagAwarePatternDetails {

    private final TaggedMolecularPatternDetails tagged;

    public TaggedAECraftingPattern(AECraftingPattern base, TagPatternData data, Level level) {
        super(base.getDefinition(), level);
        this.tagged = new TaggedMolecularPatternDetails(base, data);
    }

    @Override
    public IInput[] getInputs() {
        return this.tagged.getInputs();
    }

    @Override
    public List<GenericStack> getOutputs() {
        return this.tagged.getOutputs();
    }

    @Override
    public GenericStack getPrimaryOutput() {
        return this.tagged.getPrimaryOutput();
    }

    @Override
    public PatternDetailsTooltip getTooltip(Level level, TooltipFlag flags) {
        return this.tagged.getTooltip(level, flags);
    }

    @Override
    public ItemStack assemble(CraftingInput input, Level level) {
        return this.tagged.assemble(input, level);
    }

    @Override
    public net.minecraft.core.NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return this.tagged.getRemainingItems(input);
    }

    @Override
    public boolean isItemValid(int slot, appeng.api.stacks.AEItemKey key, Level level) {
        return this.tagged.isItemValid(slot, key, level);
    }

    @Override
    public boolean isSlotEnabled(int slot) {
        return this.tagged.isSlotEnabled(slot);
    }

    @Override
    public void fillCraftingGrid(KeyCounter[] table, IMolecularAssemblerSupportedPattern.CraftingGridAccessor gridAccessor) {
        this.tagged.fillCraftingGrid(table, gridAccessor);
    }

    @Override
    public boolean supportsPushInputsToExternalInventory() {
        return this.tagged.supportsPushInputsToExternalInventory();
    }

    @Override
    public void pushInputsToExternalInventory(KeyCounter[] inputHolder, PatternInputSink inputSink) {
        this.tagged.pushInputsToExternalInventory(inputHolder, inputSink);
    }

    @Override
    public boolean ae2tagcraft$hasTagOutputs() {
        return this.tagged.ae2tagcraft$hasTagOutputs();
    }

    @Nullable
    @Override
    public GenericStack ae2tagcraft$resolveOutput(GenericStack out, List<AEKey> demandKeys) {
        return this.tagged.ae2tagcraft$resolveOutput(out, demandKeys);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TaggedAECraftingPattern other && this.tagged.equals(other.tagged);
    }

    @Override
    public int hashCode() {
        return this.tagged.hashCode();
    }
}
