package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatterns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 样板解码入口：带标签组件（ae2_tagcraft:tag_pattern）的 AE2 样板，
 * 在原生解码结果外面包一层 {@link com.xing_yu_dragon.ae2tagcraft.ae2.TaggedPatternDetails}。
 */
@Mixin(PatternDetailsHelper.class)
public abstract class PatternDetailsHelperMixin {

    @Inject(
            method = "decodePattern(Lappeng/api/stacks/AEItemKey;Lnet/minecraft/world/level/Level;)Lappeng/api/crafting/IPatternDetails;",
            at = @At("HEAD"),
            cancellable = true)
    private static void ae2tagcraft$decodeTaggedKey(AEItemKey what, Level level,
                                                    CallbackInfoReturnable<IPatternDetails> cir) {
        IPatternDetails wrapped = TagPatterns.wrap(what, level);
        if (wrapped != null) {
            cir.setReturnValue(wrapped);
        }
    }

    @Inject(
            method = "decodePattern(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Lappeng/api/crafting/IPatternDetails;",
            at = @At("HEAD"),
            cancellable = true)
    private static void ae2tagcraft$decodeTaggedStack(ItemStack stack, Level level,
                                                      CallbackInfoReturnable<IPatternDetails> cir) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        IPatternDetails wrapped = TagPatterns.wrap(AEItemKey.of(stack), level);
        if (wrapped != null) {
            cir.setReturnValue(wrapped);
        }
    }
}
