package com.xing_yu_dragon.ae2tagcraft.compat.de.mixin;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.EncodedCraftingPattern;
import appeng.crafting.pattern.EncodedProcessingPattern;
import appeng.crafting.pattern.EncodedSmithingTablePattern;
import appeng.crafting.pattern.EncodedStonecuttingPattern;
import com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import com.xing_yu_dragon.ae2tagcraft.mc.RecipeTags;
import com.xing_yu_dragon.ae2tagcraft.mc.SmithingIngredients;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Data Energistics 的普通/通用样板编码终端最终都会在设置输出槽前调用
 * EncodedPatternRecipeReference.applyProcessingRecipeMetadata(...)。
 * 这里在最后一步统一检查样板中的 SLOT_TAG 标记，覆盖合成 / 切石 / 锻造 / 处理样板。
 *
 * <p>此前只挂处理样板的 PackagedPatternEncoding.complete，导致合成样板
 * 仍然带着 SLOT_TAG 中间组件，没有 TagPatternData。</p>
 */
@Mixin(targets = "com.fish_dan_.data_energistics.common.crafting.pattern.EncodedPatternRecipeReference",
        remap = false)
public abstract class DataEnergisticsPatternMetadataTagMixin {

    @Inject(method = "applyProcessingRecipeMetadata", at = @At("RETURN"), remap = false)
    private static void ae2tagcraft$attachPatternTags(ItemStack encodedPattern,
                                                       ResourceLocation recipeTypeId,
                                                       ResourceLocation recipeId,
                                                       CallbackInfo ci) {
        if (encodedPattern == null || encodedPattern.isEmpty()
                || encodedPattern.has(TagPatternComponents.TAG_PATTERN.get())) {
            return;
        }
        if (encodedPattern.get(AEComponents.ENCODED_CRAFTING_PATTERN) instanceof EncodedCraftingPattern crafting) {
            ae2tagcraft$handleCrafting(encodedPattern, crafting);
        } else if (encodedPattern.get(AEComponents.ENCODED_STONECUTTING_PATTERN) instanceof EncodedStonecuttingPattern stonecutting) {
            ae2tagcraft$handleStonecutting(encodedPattern, stonecutting);
        } else if (encodedPattern.get(AEComponents.ENCODED_SMITHING_TABLE_PATTERN) instanceof EncodedSmithingTablePattern smithing) {
            ae2tagcraft$handleSmithing(encodedPattern, smithing);
        } else if (encodedPattern.get(AEComponents.ENCODED_PROCESSING_PATTERN) instanceof EncodedProcessingPattern processing) {
            ae2tagcraft$handleProcessing(encodedPattern, processing);
        }
    }

    private static void ae2tagcraft$handleCrafting(ItemStack pattern, EncodedCraftingPattern crafting) {
        List<ItemStack> inputs = crafting.inputs();
        List<ItemStack> stripped = new ArrayList<>(inputs.size());
        TagPatternData data = TagPatternData.EMPTY;
        boolean changed = false;

        for (int slot = 0; slot < inputs.size(); slot++) {
            ItemStack stack = inputs.get(slot);
            ResourceLocation tag = ae2tagcraft$tagOfStack(stack);
            if (tag != null) {
                changed = true;
                data = data.withInput(new TagStack(tag, 1));
                data = data.withSlotTag(new SlotTag(slot, tag));
                ItemStack plain = stack.copy();
                plain.remove(TagPatternComponents.SLOT_TAG.get());
                stripped.add(plain);
            } else {
                stripped.add(stack);
            }
        }
        if (changed) {
            pattern.set(AEComponents.ENCODED_CRAFTING_PATTERN, new EncodedCraftingPattern(
                    stripped, crafting.result(), crafting.recipeId(),
                    crafting.canSubstitute(), crafting.canSubstituteFluids()));
            pattern.set(TagPatternComponents.TAG_PATTERN.get(), data);
            return;
        }

        // Recipe ingredients are the source of truth for recipe-tag slots. In
        // particular, JEI recipe transfer inserts concrete display items into
        // the crafting grid; those items do not carry our SLOT_TAG component.
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        RecipeHolder<?> holder = server.getRecipeManager().byKey(crafting.recipeId()).orElse(null);
        if (holder == null || !(holder.value() instanceof CraftingRecipe recipe)) {
            return;
        }
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < 9; i++) {
            grid[i] = i < inputs.size() ? inputs.get(i) : ItemStack.EMPTY;
        }
        List<Ingredient> ingredients = recipe.getIngredients();
        boolean[] used = new boolean[ingredients.size()];
        int minX = 3;
        int minY = 3;
        if (recipe instanceof ShapedRecipe) {
            for (int i = 0; i < 9; i++) {
                if (!grid[i].isEmpty()) {
                    minX = Math.min(minX, i % 3);
                    minY = Math.min(minY, i / 3);
                }
            }
        }
        for (int slot = 0; slot < 9; slot++) {
            if (grid[slot].isEmpty()) {
                continue;
            }
            Ingredient ingredient = null;
            if (recipe instanceof ShapedRecipe shaped) {
                int rx = slot % 3 - minX;
                int ry = slot / 3 - minY;
                if (rx >= 0 && rx < shaped.getWidth() && ry >= 0 && ry < shaped.getHeight()) {
                    int idx = ry * shaped.getWidth() + rx;
                    ingredient = idx < ingredients.size() ? ingredients.get(idx) : null;
                }
            } else {
                for (int j = 0; j < ingredients.size(); j++) {
                    if (!used[j] && ingredients.get(j).test(grid[slot])) {
                        ingredient = ingredients.get(j);
                        used[j] = true;
                        break;
                    }
                }
            }
            if (ingredient == null || !ingredient.test(grid[slot])) {
                continue;
            }
            ResourceLocation tag = RecipeTags.singleTag(ingredient);
            if (tag != null) {
                data = data.withInput(new TagStack(tag, 1));
                data = data.withSlotTag(new SlotTag(slot, tag));
            }
        }
        if (!data.isEmpty()) {
            pattern.set(TagPatternComponents.TAG_PATTERN.get(), data);
        }
    }

    private static void ae2tagcraft$handleStonecutting(ItemStack pattern,
                                                       EncodedStonecuttingPattern stonecutting) {
        ItemStack input = stonecutting.input();
        ResourceLocation tag = ae2tagcraft$tagOfStack(input);
        if (tag == null) {
            tag = ae2tagcraft$stonecuttingRecipeTag(stonecutting.recipeId());
        }
        if (tag == null) {
            return;
        }
        ItemStack plain = input.copy();
        plain.remove(TagPatternComponents.SLOT_TAG.get());
        pattern.set(AEComponents.ENCODED_STONECUTTING_PATTERN, new EncodedStonecuttingPattern(
                plain, stonecutting.output(), stonecutting.canSubstitute(), stonecutting.recipeId()));
        TagPatternData data = new TagPatternData(
                List.of(new TagStack(tag, 1)), List.of(), List.of(new SlotTag(4, tag)));
        pattern.set(TagPatternComponents.TAG_PATTERN.get(), data);
    }

    private static void ae2tagcraft$handleSmithing(ItemStack pattern,
                                                   EncodedSmithingTablePattern smithing) {
        ItemStack template = smithing.template();
        ItemStack base = smithing.base();
        ItemStack addition = smithing.addition();
        ResourceLocation templateTag = ae2tagcraft$tagOfStack(template);
        ResourceLocation baseTag = ae2tagcraft$tagOfStack(base);
        ResourceLocation additionTag = ae2tagcraft$tagOfStack(addition);
        if (templateTag == null && baseTag == null && additionTag == null) {
            List<ResourceLocation> recipeTags = ae2tagcraft$smithingRecipeTags(smithing.recipeId());
            if (recipeTags.size() >= 3) {
                templateTag = recipeTags.get(0);
                baseTag = recipeTags.get(1);
                additionTag = recipeTags.get(2);
            }
        }
        if (templateTag == null && baseTag == null && additionTag == null) {
            return;
        }

        TagPatternData data = TagPatternData.EMPTY;
        if (templateTag != null) {
            data = data.withInput(new TagStack(templateTag, 1)).withSlotTag(new SlotTag(3, templateTag));
        }
        if (baseTag != null) {
            data = data.withInput(new TagStack(baseTag, 1)).withSlotTag(new SlotTag(4, baseTag));
        }
        if (additionTag != null) {
            data = data.withInput(new TagStack(additionTag, 1)).withSlotTag(new SlotTag(5, additionTag));
        }
        pattern.set(AEComponents.ENCODED_SMITHING_TABLE_PATTERN, new EncodedSmithingTablePattern(
                ae2tagcraft$withoutTag(template), ae2tagcraft$withoutTag(base),
                ae2tagcraft$withoutTag(addition), smithing.resultItem(),
                smithing.canSubstitute(), smithing.recipeId()));
        pattern.set(TagPatternComponents.TAG_PATTERN.get(), data);
    }

    private static void ae2tagcraft$handleProcessing(ItemStack pattern,
                                                     EncodedProcessingPattern processing) {
        List<GenericStack> inputs = ae2tagcraft$collectProcessing(processing.sparseInputs());
        List<GenericStack> outputs = ae2tagcraft$collectProcessing(processing.sparseOutputs());
        List<TagStack> tagInputs = ae2tagcraft$processingTags(processing.sparseInputs());
        List<TagStack> tagOutputs = ae2tagcraft$processingTags(processing.sparseOutputs());
        if (tagInputs.isEmpty() && tagOutputs.isEmpty()) {
            return;
        }

        TagPatternData data = TagPatternData.EMPTY;
        for (TagStack tag : tagInputs) {
            data = data.withInput(tag);
        }
        for (TagStack tag : tagOutputs) {
            data = data.withOutput(tag);
        }
        pattern.set(AEComponents.ENCODED_PROCESSING_PATTERN, new EncodedProcessingPattern(inputs, outputs));
        pattern.set(TagPatternComponents.TAG_PATTERN.get(), data);
    }

    private static ResourceLocation ae2tagcraft$tagOfStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation tag = TagConfigKeys.tagOf(stack);
        return tag != null && ItemTagMembers.members(tag).contains(stack.getItem()) ? tag : null;
    }

    private static ResourceLocation ae2tagcraft$stonecuttingRecipeTag(ResourceLocation recipeId) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return null;
        }
        RecipeHolder<?> holder = server.getRecipeManager().byKey(recipeId).orElse(null);
        if (holder != null && holder.value() instanceof StonecutterRecipe recipe
                && !recipe.getIngredients().isEmpty()) {
            return RecipeTags.singleTag(recipe.getIngredients().get(0));
        }
        return null;
    }

    private static List<ResourceLocation> ae2tagcraft$smithingRecipeTags(ResourceLocation recipeId) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return List.of();
        }
        RecipeHolder<?> holder = server.getRecipeManager().byKey(recipeId).orElse(null);
        if (holder != null && holder.value() instanceof SmithingRecipe recipe) {
            List<Ingredient> ingredients = SmithingIngredients.of(recipe);
            List<ResourceLocation> tags = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                tags.add(i < ingredients.size() ? RecipeTags.singleTag(ingredients.get(i)) : null);
            }
            return tags;
        }
        return List.of();
    }

    private static ItemStack ae2tagcraft$withoutTag(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.has(TagPatternComponents.SLOT_TAG.get())) {
            return stack;
        }
        ItemStack plain = stack.copy();
        plain.remove(TagPatternComponents.SLOT_TAG.get());
        return plain;
    }

    private static List<GenericStack> ae2tagcraft$collectProcessing(List<GenericStack> source) {
        List<GenericStack> result = new ArrayList<>(source.size());
        boolean changed = false;
        for (GenericStack stack : source) {
            if (stack != null && stack.what() instanceof AEItemKey itemKey
                    && itemKey.getReadOnlyStack().has(TagPatternComponents.SLOT_TAG.get())) {
                ItemStack plainStack = itemKey.toStack(1);
                plainStack.remove(TagPatternComponents.SLOT_TAG.get());
                AEItemKey plain = AEItemKey.of(plainStack);
                result.add(plain == null ? stack : new GenericStack(plain, stack.amount()));
                changed = true;
            } else {
                result.add(stack);
            }
        }
        return changed ? result : source;
    }

    private static List<TagStack> ae2tagcraft$processingTags(List<GenericStack> source) {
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
}
