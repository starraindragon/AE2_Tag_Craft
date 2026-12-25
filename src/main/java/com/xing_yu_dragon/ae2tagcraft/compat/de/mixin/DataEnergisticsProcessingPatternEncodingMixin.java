package com.xing_yu_dragon.ae2tagcraft.compat.de.mixin;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.EncodedProcessingPattern;
import appeng.util.ConfigInventory;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Data Energistics 的通用样板编码终端不走 AE2 的 {@code encodePattern}，
 * 而是直接调用 {@code PatternEncodingSourceHelper.encodeProcessingPattern}
 * 组装处理样板。这里给这条旁路补上标签编码：
 * <ul>
 *   <li>把输入/输出槽里的 SLOT_TAG 中间组件从基础处理样板中剥离；</li>
 *   <li>把这些标记收集为 TagPatternData 组件。</li>
 * </ul>
 *
 * <p>普通 AE2 终端已经由 {@code PatternEncodingTermMenuMixin} 在
 * {@code encodePattern} 处理；若该路径已经写入标签组件，这里会直接跳过。</p>
 */
@Mixin(targets = "com.fish_dan_.data_energistics.menu.patternencoding.source.PatternEncodingSourceHelper",
        remap = false)
public abstract class DataEnergisticsProcessingPatternEncodingMixin {

    @Inject(method = "encodeProcessingPattern", at = @At("RETURN"), cancellable = true, remap = false)
    private static void ae2tagcraft$attachProcessingTags(ConfigInventory inputs, ConfigInventory outputs,
                                                         CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty()) {
            return;
        }
        if (result.has(TagPatternComponents.TAG_PATTERN.get())) {
            return;
        }
        EncodedProcessingPattern encoded = result.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (encoded == null) {
            return;
        }

        List<TagStack> inputTags = ae2tagcraft$collectTags(inputs);
        List<TagStack> outputTags = ae2tagcraft$collectTags(outputs);
        ItemStack plain = ae2tagcraft$stripSlotTagComponents(result, encoded);
        if (!inputTags.isEmpty() || !outputTags.isEmpty()) {
            TagPatternData data = plain.getOrDefault(
                    TagPatternComponents.TAG_PATTERN.get(), TagPatternData.EMPTY);
            for (TagStack tag : inputTags) {
                data = data.withInput(tag);
            }
            for (TagStack tag : outputTags) {
                data = data.withOutput(tag);
            }
            plain.set(TagPatternComponents.TAG_PATTERN.get(), data);
        }
        if (plain != result) {
            cir.setReturnValue(plain);
        }
    }

    private static List<TagStack> ae2tagcraft$collectTags(ConfigInventory inventory) {
        List<TagStack> tags = new ArrayList<>();
        for (int slot = 0; slot < inventory.size(); slot++) {
            GenericStack stack = inventory.getStack(slot);
            if (stack == null || stack.amount() <= 0L) {
                continue;
            }
            ResourceLocation tag = TagConfigKeys.tagOf(stack.what());
            if (tag != null && TagConfigKeys.isTagMember(tag, stack.what())) {
                tags.add(new TagStack(tag, stack.amount()));
            }
        }
        return tags;
    }

    private static ItemStack ae2tagcraft$stripSlotTagComponents(ItemStack result,
                                                                EncodedProcessingPattern encoded) {
        List<GenericStack> inputs = ae2tagcraft$stripList(encoded.sparseInputs());
        List<GenericStack> outputs = ae2tagcraft$stripList(encoded.sparseOutputs());
        if (inputs == encoded.sparseInputs() && outputs == encoded.sparseOutputs()) {
            return result;
        }
        ItemStack plain = result.copy();
        plain.set(AEComponents.ENCODED_PROCESSING_PATTERN, new EncodedProcessingPattern(inputs, outputs));
        return plain;
    }

    private static List<GenericStack> ae2tagcraft$stripList(List<GenericStack> source) {
        List<GenericStack> out = new ArrayList<>(source.size());
        boolean changed = false;
        for (GenericStack stack : source) {
            if (stack != null && stack.what() instanceof AEItemKey itemKey
                    && itemKey.getReadOnlyStack().has(TagPatternComponents.SLOT_TAG.get())) {
                ItemStack plainStack = itemKey.toStack(1);
                plainStack.remove(TagPatternComponents.SLOT_TAG.get());
                AEItemKey plain = AEItemKey.of(plainStack);
                if (plain != null) {
                    out.add(new GenericStack(plain, stack.amount()));
                    changed = true;
                    continue;
                }
            }
            out.add(stack);
        }
        return changed ? out : source;
    }
}
