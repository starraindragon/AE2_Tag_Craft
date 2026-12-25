package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让“具体成员 matches 标签最终产物”成立。
 *
 * <p>AE2 原生和部分附属模组（例如 Data Energistics 的虚拟完成）会用
 * {@code concreteKey.matches(finalOutput)} 判断当前交付是否命中任务的最终产物。
 * 标签任务的目标是标签池，任何一个成员的最终产物都应被视为命中。</p>
 */
@Mixin(AEKey.class)
public abstract class AEKeyMixin {

    @Inject(method = "matches", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$matchTagFinalOutput(GenericStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack == null || !(stack.what() instanceof AETagKey tag)) {
            return;
        }
        if ((Object) this instanceof AEItemKey itemKey
                && ItemTagMembers.members(tag.tagId()).contains(itemKey.getItem())) {
            cir.setReturnValue(true);
        }
    }
}
