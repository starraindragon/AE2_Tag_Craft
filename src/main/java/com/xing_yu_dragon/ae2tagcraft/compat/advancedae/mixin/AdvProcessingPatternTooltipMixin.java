package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsTooltip;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedPatternDetails;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.pedroksl.advanced_ae.common.patterns.AdvProcessingPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(value = AdvProcessingPattern.class, remap = false)
public abstract class AdvProcessingPatternTooltipMixin {

    public PatternDetailsTooltip getTooltip(Level level, TooltipFlag flags) {
        AdvProcessingPattern self = (AdvProcessingPattern) (Object) this;
        PatternDetailsTooltip tooltip = new PatternDetailsTooltip(
                PatternDetailsTooltip.OUTPUT_TEXT_PRODUCES);
        TagPatternData data = self.getDefinition().get(TagPatternComponents.TAG_PATTERN.get());
        if (data != null && !data.isEmpty()) {
            try {
                // 高级样板自带 decoder，不会经过 PatternDetailsHelper 的标签包装器；
                // 这里按同样的标签扣除规则生成显示条目，让标签直接替换掉被覆盖的具体输入。
                TaggedPatternDetails tagged = new TaggedPatternDetails(self, data);
                for (GenericStack input : tagged.ae2tagcraft$getTooltipInputs()) {
                    tooltip.addInput(input);
                }
                for (GenericStack output : tagged.getOutputs()) {
                    if (output != null) {
                        tooltip.addOutput(output);
                    }
                }
                return tooltip;
            } catch (RuntimeException ignored) {
                // fall through to the original display if tag data cannot be resolved
            }
        }
        tooltip.addInputsAndOutputs((IPatternDetails) (Object) this);
        return tooltip;
    }

    /**
     * Tooltip 中的标签输入使用 AETagKey，而原生方向表以具体物品为键。
     * 找到该标签覆盖的原生输入方向，让 AdvancedAE 的方向后缀（如 (U)）能显示在标签行上。
     */
    @Inject(method = "getDirectionSideForInputKey", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$resolveTagDirection(AEKey key, CallbackInfoReturnable<Direction> cir) {
        if (!(key instanceof AETagKey tagKey)) {
            return;
        }
        AdvProcessingPattern self = (AdvProcessingPattern) (Object) this;
        for (Map.Entry<AEKey, Direction> entry : self.getDirectionMap().entrySet()) {
            if (entry.getValue() != null
                    && entry.getKey() instanceof AEItemKey itemKey
                    && ItemTagMembers.members(tagKey.tagId()).contains(itemKey.getItem())) {
                cir.setReturnValue(entry.getValue());
                return;
            }
        }
    }
}
