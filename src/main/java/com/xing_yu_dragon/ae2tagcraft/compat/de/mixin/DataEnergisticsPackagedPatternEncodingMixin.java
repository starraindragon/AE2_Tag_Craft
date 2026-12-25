package com.xing_yu_dragon.ae2tagcraft.compat.de.mixin;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.EncodedProcessingPattern;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Data Energistics 的样板编码最终都会经过 PackagedPatternEncoding.complete
 * 返回样板。普通 AE2 编码终端在 DE 接管 encode 后，旧的 encodePattern 注入
 * 可能不会产出标签组件；这里从最终样板中的 SLOT_TAG 标记反推标签需求，
 * 覆盖普通终端和通用终端的处理样板编码路径。
 */
@Mixin(targets = "com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding",
        remap = false)
public abstract class DataEnergisticsPackagedPatternEncodingMixin {

    @Inject(method = "complete", at = @At("RETURN"), cancellable = true, remap = false)
    private static void ae2tagcraft$attachTags(ServerLevel level, ResourceLocation type,
                                               ResourceLocation recipeId, ItemStack encodedPattern,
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

        List<TagStack> inputTags = ae2tagcraft$collectTags(encoded.sparseInputs());
        List<TagStack> outputTags = ae2tagcraft$collectTags(encoded.sparseOutputs());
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

    private static List<TagStack> ae2tagcraft$collectTags(List<GenericStack> source) {
        List<TagStack> tags = new ArrayList<>();
        for (GenericStack stack : source) {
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
