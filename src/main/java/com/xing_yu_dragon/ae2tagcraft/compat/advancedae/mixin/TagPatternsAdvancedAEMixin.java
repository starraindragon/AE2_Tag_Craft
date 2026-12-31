package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.crafting.IPatternDetails;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatterns;
import com.xing_yu_dragon.ae2tagcraft.compat.advancedae_support.TaggedAdvProcessingPattern;
import net.pedroksl.advanced_ae.common.patterns.AdvProcessingPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TagPatterns.class, remap = false)
public abstract class TagPatternsAdvancedAEMixin {

    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void ae2tagcraft$createAdvancedProcessing(IPatternDetails base, TagPatternData data,
                                                             CallbackInfoReturnable<IPatternDetails> cir) {
        if (base instanceof AdvProcessingPattern advanced) {
            cir.setReturnValue(new TaggedAdvProcessingPattern(advanced, data));
        }
    }
}
