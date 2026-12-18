package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.crafting.EncodedPatternDecoder;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.crafting.pattern.EncodedPatternItem;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatterns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AE2 的样板物品在 tooltip / getOutput 里直接调用自己的 decoder，绕过了 PatternDetailsHelper，
 * 这里在 EncodedPatternItem 上再包一层，保证带标签组件的样板在所有路径都返回 TaggedPatternDetails。
 */
@Mixin(EncodedPatternItem.class)
public abstract class EncodedPatternItemMixin {

    @Inject(
            method = "decode(Lappeng/api/stacks/AEItemKey;Lnet/minecraft/world/level/Level;)Lappeng/api/crafting/IPatternDetails;",
            at = @At("RETURN"),
            cancellable = true)
    private void ae2tagcraft$wrapDecodedKey(AEItemKey what, Level level,
                                            CallbackInfoReturnable<IPatternDetails> cir) {
        IPatternDetails wrapped = TagPatterns.wrapDecoded(what, cir.getReturnValue());
        if (wrapped != null) {
            cir.setReturnValue(wrapped);
        }
    }

    @Inject(
            method = "decode(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Lappeng/api/crafting/IPatternDetails;",
            at = @At("RETURN"),
            cancellable = true)
    private void ae2tagcraft$wrapDecodedStack(ItemStack stack, Level level,
                                              CallbackInfoReturnable<IPatternDetails> cir) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        IPatternDetails wrapped = TagPatterns.wrapDecoded(AEItemKey.of(stack), cir.getReturnValue());
        if (wrapped != null) {
            cir.setReturnValue(wrapped);
        }
    }

    @Redirect(
            method = "appendHoverText",
            at = @At(value = "INVOKE",
                    target = "Lappeng/api/crafting/EncodedPatternDecoder;decode(Lappeng/api/stacks/AEItemKey;Lnet/minecraft/world/level/Level;)Lappeng/api/crafting/IPatternDetails;"))
    private IPatternDetails ae2tagcraft$wrapTooltip(EncodedPatternDecoder<?> decoder, AEItemKey what, Level level) {
        IPatternDetails base = decoder.decode(what, level);
        if (base == null) {
            return null;
        }
        IPatternDetails wrapped = TagPatterns.wrapDecoded(what, base);
        return wrapped != null ? wrapped : base;
    }
}
