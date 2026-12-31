package com.xing_yu_dragon.ae2tagcraft.compat.advancedae_support;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsTooltip;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagAwarePatternDetails;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedPatternDetails;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.pedroksl.advanced_ae.common.patterns.AdvProcessingPattern;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Keeps AdvancedAE's concrete {@link AdvProcessingPattern} type (so its pattern
 * encoder, terminal and pattern provider recognize it) while delegating tag
 * input/output semantics to the normal tag wrapper.
 */
public final class TaggedAdvProcessingPattern extends AdvProcessingPattern implements TagAwarePatternDetails {

    private final TaggedPatternDetails tagged;

    public TaggedAdvProcessingPattern(AdvProcessingPattern base, TagPatternData data) {
        super(base.getDefinition());
        this.tagged = new TaggedPatternDetails(base, data);
    }

    @Override
    public AEItemKey getDefinition() {
        return this.tagged.getDefinition();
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
        return o instanceof TaggedAdvProcessingPattern other && this.tagged.equals(other.tagged);
    }

    @Override
    public int hashCode() {
        return this.tagged.hashCode();
    }
}
