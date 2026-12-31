package com.xing_yu_dragon.ae2tagcraft.compat.extendedaeplus.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedPatternDetails;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ExtendedAE-Plus wraps molecular patterns in StrictMolecularAssemblerPattern,
 * which reduces every input's possible members to the first one. Tag inputs
 * must keep their complete member pool so the super assembler matrix can use
 * any member, just like AE2's normal molecular assembler.
 */
@Mixin(targets = "com.extendedae_plus.util.crafting.StrictMolecularAssemblerPattern", remap = false)
public abstract class StrictMolecularAssemblerPatternMixin {

    @Shadow
    private IMolecularAssemblerSupportedPattern delegate;

    @Inject(method = "getInputs", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$keepTagInputs(CallbackInfoReturnable<IPatternDetails.IInput[]> cir) {
        if (this.delegate instanceof TaggedPatternDetails) {
            cir.setReturnValue(this.delegate.getInputs());
        }
    }

    @Inject(method = "isItemValid", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$validateTagInputs(int slot, AEItemKey key, Level level,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (this.delegate instanceof TaggedPatternDetails) {
            cir.setReturnValue(this.delegate.isItemValid(slot, key, level));
        }
    }
}
