package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.IPatternTerminalMenuHost;
import appeng.menu.SlotSemantic;
import appeng.menu.guisync.GuiSync;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.EncodingMode;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagSlotLookup;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagSubstitutionToggle;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import com.xing_yu_dragon.ae2tagcraft.mc.RecipeTags;
import com.xing_yu_dragon.ae2tagcraft.mc.SmithingIngredients;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 样板编码终端：
 * <ul>
 *   <li>编码时把配方里的标签配料自动附加成 {@code TagPatternData}（合成 / 切石 / 锻造）；</li>
 *   <li>给界面提供「该槽位是什么标签」的查询，用于按 JEI 风格循环显示标签成员。</li>
 * </ul>
 */
@Mixin(PatternEncodingTermMenu.class)
public abstract class PatternEncodingTermMenuMixin implements TagSlotLookup, TagSubstitutionToggle {

    @Shadow private EncodingMode mode;
    @Shadow private RecipeHolder<CraftingRecipe> currentRecipe;
    @Shadow @Nullable public ResourceLocation stonecuttingRecipeId;
    @Shadow private appeng.util.ConfigInventory encodedInputsInv;
    @Shadow private appeng.util.ConfigInventory encodedOutputsInv;

    @Unique
    @GuiSync(3287)
    public boolean ae2tagcraft$tagSubstitutionEnabled = true;

    @Inject(
            method = "<init>(Lnet/minecraft/world/inventory/MenuType;ILnet/minecraft/world/entity/player/Inventory;Lappeng/helpers/IPatternTerminalMenuHost;Z)V",
            at = @At("RETURN"))
    private void ae2tagcraft$registerClientActions(MenuType<?> menuType, int id, Inventory playerInventory,
                                                   IPatternTerminalMenuHost host, boolean bindInventory, CallbackInfo ci) {
        Consumer<Boolean> handler = value -> this.ae2tagcraft$tagSubstitutionEnabled = value;
        ((AEBaseMenuInvoker) (Object) this).ae2tagcraft$registerClientAction(
                "ae2tagcraftTagSubstitution", Boolean.class, handler);
    }

    @Override
    public boolean ae2tagcraft$isTagSubstitutionEnabled() {
        return this.ae2tagcraft$tagSubstitutionEnabled;
    }

    @Override
    public void ae2tagcraft$setTagSubstitutionEnabled(boolean enabled) {
        PatternEncodingTermMenu self = this.ae2tagcraft$menu();
        if (self.isClientSide()) {
            ((AEBaseMenuInvoker) self).ae2tagcraft$sendClientAction(
                    "ae2tagcraftTagSubstitution", Boolean.valueOf(enabled));
        }
        this.ae2tagcraft$tagSubstitutionEnabled = enabled;
    }

    @Inject(method = "encodePattern", at = @At("RETURN"), cancellable = true)
    private void ae2tagcraft$attachTags(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty()) {
            return;
        }
        if (this.mode == EncodingMode.PROCESSING) {
            ae2tagcraft$stripSlotTagComponent(result);
        }
        if (!this.ae2tagcraft$tagSubstitutionEnabled) {
            return;
        }
        List<TagStack> tags = this.ae2tagcraft$collectRecipeTags();
        List<TagStack> outputTags = this.ae2tagcraft$collectOutputTags();
        List<com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag> slotTags = this.ae2tagcraft$collectSlotTags();
        if (tags.isEmpty() && outputTags.isEmpty() && slotTags.isEmpty()) {
            return;
        }
        TagPatternData data = result.getOrDefault(TagPatternComponents.TAG_PATTERN.get(), TagPatternData.EMPTY);
        for (TagStack tag : tags) {
            data = data.withInput(tag);
        }
        for (TagStack tag : outputTags) {
            data = data.withOutput(tag);
        }
        for (com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag slotTag : slotTags) {
            data = data.withSlotTag(slotTag);
        }
        result.set(TagPatternComponents.TAG_PATTERN.get(), data);
    }

    /** 槽位 → 标签绑定（合成网格 0..8 / 切石 4 / 锻造 3,4,5）。 */
    @Unique
    private List<com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag> ae2tagcraft$collectSlotTags() {
        List<com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag> out = new ArrayList<>();
        Level level = this.ae2tagcraft$menu().getPlayer().level();
        if (level == null || this.mode == null) {
            return out;
        }
        switch (this.mode) {
            case CRAFTING -> {
                if (this.currentRecipe == null) {
                    break;
                }
                for (int i = 0; i < 9; i++) {
                    GenericStack stack = this.encodedInputsInv.getStack(i);
                    if (stack == null || stack.amount() <= 0 || !(stack.what() instanceof AEItemKey key)) {
                        continue;
                    }
                    Ingredient ingredient = this.ae2tagcraft$ingredientForCraftingSlot(i);
                    if (ingredient == null) {
                        continue;
                    }
                    if (!ingredient.test(key.toStack(1))) {
                        continue;
                    }
                    ResourceLocation tag = RecipeTags.singleTag(ingredient);
                    if (tag != null) {
                        out.add(new com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag(i, tag));
                    }
                }
            }
            case STONECUTTING -> {
                if (this.stonecuttingRecipeId != null) {
                    var holder = level.getRecipeManager().byKey(this.stonecuttingRecipeId).orElse(null);
                    if (holder != null && holder.value() instanceof StonecutterRecipe stonecutter) {
                        List<Ingredient> ingredients = stonecutter.getIngredients();
                        if (!ingredients.isEmpty()) {
                            ResourceLocation tag = RecipeTags.singleTag(ingredients.get(0));
                            if (tag != null) {
                                out.add(new com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag(4, tag));
                            }
                        }
                    }
                }
            }
            case SMITHING_TABLE -> {
                var holder = this.ae2tagcraft$findSmithingRecipe(level);
                if (holder != null && holder.value() instanceof SmithingRecipe recipe) {
                    List<Ingredient> ingredients = SmithingIngredients.of(recipe);
                    for (int k = 0; k < 3 && k < ingredients.size(); k++) {
                        ResourceLocation tag = RecipeTags.singleTag(ingredients.get(k));
                        if (tag != null) {
                            out.add(new com.xing_yu_dragon.ae2tagcraft.ae2.SlotTag(3 + k, tag));
                        }
                    }
                }
            }
            default -> {
            }
        }
        return out;
    }

    /** 输出槽上的标签（目前只有处理样板的输出槽支持标记）。 */
    @Unique
    private List<TagStack> ae2tagcraft$collectOutputTags() {
        List<TagStack> out = new ArrayList<>();
        if (this.mode != EncodingMode.PROCESSING) {
            return out;
        }
        for (int i = 0; i < this.encodedOutputsInv.size(); i++) {
            GenericStack stack = this.encodedOutputsInv.getStack(i);
            if (stack == null || stack.amount() <= 0) {
                continue;
            }
            ResourceLocation tag = ae2tagcraft$slotTag(stack);
            if (tag != null) {
                out.add(new TagStack(tag, stack.amount()));
            }
        }
        return out;
    }

    /**
     * 处理样板槽位里用来标记标签的 SLOT_TAG 组件只是界面/编码用的中间数据，
     * 编码后要从基础配方输入里去掉，否则机器会要求带该组件的特殊物品。
     */
    @Unique
    private static void ae2tagcraft$stripSlotTagComponent(ItemStack result) {
        appeng.crafting.pattern.EncodedProcessingPattern encoded =
                result.get(appeng.api.ids.AEComponents.ENCODED_PROCESSING_PATTERN);
        if (encoded == null) {
            return;
        }
        List<appeng.api.stacks.GenericStack> inputs = ae2tagcraft$stripList(encoded.sparseInputs());
        List<appeng.api.stacks.GenericStack> outputs = ae2tagcraft$stripList(encoded.sparseOutputs());
        if (inputs != encoded.sparseInputs() || outputs != encoded.sparseOutputs()) {
            result.set(appeng.api.ids.AEComponents.ENCODED_PROCESSING_PATTERN,
                    new appeng.crafting.pattern.EncodedProcessingPattern(inputs, outputs));
        }
    }

    @Unique
    private static List<appeng.api.stacks.GenericStack> ae2tagcraft$stripList(
            List<appeng.api.stacks.GenericStack> source) {
        List<appeng.api.stacks.GenericStack> out = new ArrayList<>(source.size());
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

    @Unique
    private List<TagStack> ae2tagcraft$collectRecipeTags() {
        List<TagStack> out = new ArrayList<>();
        Level level = this.ae2tagcraft$menu().getPlayer().level();
        if (level == null || this.mode == null) {
            return out;
        }
        switch (this.mode) {
            case CRAFTING -> {
                if (this.currentRecipe != null) {
                    for (Ingredient ingredient : this.currentRecipe.value().getIngredients()) {
                        ResourceLocation tag = RecipeTags.singleTag(ingredient);
                        if (tag != null) {
                            out.add(new TagStack(tag, 1));
                        }
                    }
                }
            }
            case STONECUTTING -> {
                if (this.stonecuttingRecipeId != null) {
                    var holder = level.getRecipeManager().byKey(this.stonecuttingRecipeId).orElse(null);
                    if (holder != null && holder.value() instanceof StonecutterRecipe stonecutter) {
                        for (Ingredient ingredient : stonecutter.getIngredients()) {
                            ResourceLocation tag = RecipeTags.singleTag(ingredient);
                            if (tag != null) {
                                out.add(new TagStack(tag, 1));
                            }
                        }
                    }
                }
            }
            case SMITHING_TABLE -> {
                var holder = this.ae2tagcraft$findSmithingRecipe(level);
                if (holder != null && holder.value() instanceof SmithingRecipe recipe) {
                    for (Ingredient ingredient : SmithingIngredients.of(recipe)) {
                        ResourceLocation tag = RecipeTags.singleTag(ingredient);
                        if (tag != null) {
                            out.add(new TagStack(tag, 1));
                        }
                    }
                }
            }
            case PROCESSING -> {
                // 处理样板：槽位里带 SLOT_TAG 组件的输入项按标签需求记录
                for (int i = 0; i < this.encodedInputsInv.size(); i++) {
                    appeng.api.stacks.GenericStack stack = this.encodedInputsInv.getStack(i);
                    if (stack == null || stack.amount() <= 0) {
                        continue;
                    }
                    ResourceLocation tag = ae2tagcraft$slotTag(stack);
                    if (tag != null) {
                        out.add(new TagStack(tag, stack.amount()));
                    }
                }
            }
            default -> {
            }
        }
        return out;
    }

    /** 槽位物品/容器键上标记的标签（仅当该物品仍在标签成员里才有效）。 */
    @Unique
    @Nullable
    private static ResourceLocation ae2tagcraft$slotTag(appeng.api.stacks.GenericStack stack) {
        if (!(stack.what() instanceof AEItemKey itemKey)) {
            return null;
        }
        ResourceLocation tag = itemKey.getReadOnlyStack().get(TagPatternComponents.SLOT_TAG.get());
        if (tag == null) {
            return null;
        }
        return com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers.members(tag).contains(itemKey.getItem()) ? tag : null;
    }

    @Unique
    private PatternEncodingTermMenu ae2tagcraft$menu() {
        return (PatternEncodingTermMenu) (Object) this;
    }

    @Unique
    @Nullable
    private RecipeHolder<SmithingRecipe> ae2tagcraft$findSmithingRecipe(Level level) {
        if (this.encodedInputsInv.getKey(0) instanceof AEItemKey template
                && this.encodedInputsInv.getKey(1) instanceof AEItemKey base
                && this.encodedInputsInv.getKey(2) instanceof AEItemKey addition) {
            SmithingRecipeInput input = new SmithingRecipeInput(template.toStack(), base.toStack(), addition.toStack());
            @SuppressWarnings("unchecked")
            RecipeHolder<SmithingRecipe> holder = (RecipeHolder<SmithingRecipe>)
                    level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level).orElse(null);
            return holder;
        }
        return null;
    }

    @Override
    @Nullable
    public TagStack ae2tagcraft$tagAtSlot(Slot slot) {
        if (!this.ae2tagcraft$tagSubstitutionEnabled) {
            return null;
        }
        if (this.mode == null) {
            return null;
        }
        Level level = this.ae2tagcraft$menu().getPlayer().level();
        if (level == null) {
            return null;
        }
        SlotSemantic semantic = this.ae2tagcraft$menu().getSlotSemantic(slot);
        if (semantic == null) {
            return null;
        }
        if (appeng.menu.SlotSemantics.CRAFTING_GRID.equals(semantic)) {
            if (this.mode != EncodingMode.CRAFTING || this.currentRecipe == null) {
                return null;
            }
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                return null;
            }
            // 按槽位对应的配方配料判断（不能拿所有配料去碰，否则混合配方里具体成员的槽位也会被认成标签）
            Ingredient ingredient = this.ae2tagcraft$ingredientForCraftingSlot(slot.getSlotIndex());
            if (ingredient == null || !ingredient.test(stack)) {
                return null;
            }
            ResourceLocation tag = RecipeTags.firstTag(ingredient);
            if (tag != null) {
                return new TagStack(tag, 1);
            }
        } else if (appeng.menu.SlotSemantics.PROCESSING_INPUTS.equals(semantic)) {
            if (this.mode != EncodingMode.PROCESSING) {
                return null;
            }
            appeng.api.stacks.GenericStack stack = this.encodedInputsInv.getStack(slot.getSlotIndex());
            if (stack == null || stack.amount() <= 0) {
                return null;
            }
            ResourceLocation tag = ae2tagcraft$slotTag(stack);
            return tag == null ? null : new TagStack(tag, stack.amount());
        } else if (appeng.menu.SlotSemantics.PROCESSING_OUTPUTS.equals(semantic)) {
            if (this.mode != EncodingMode.PROCESSING) {
                return null;
            }
            GenericStack stack = this.encodedOutputsInv.getStack(slot.getSlotIndex());
            if (stack == null || stack.amount() <= 0) {
                return null;
            }
            ResourceLocation tag = ae2tagcraft$slotTag(stack);
            return tag == null ? null : new TagStack(tag, stack.amount());
        } else if (appeng.menu.SlotSemantics.STONECUTTING_INPUT.equals(semantic)) {
            if (this.stonecuttingRecipeId == null) {
                return null;
            }
            var holder = level.getRecipeManager().byKey(this.stonecuttingRecipeId).orElse(null);
            if (holder != null && holder.value() instanceof StonecutterRecipe stonecutter) {
                List<Ingredient> ingredients = stonecutter.getIngredients();
                if (!ingredients.isEmpty()) {
                    ResourceLocation tag = RecipeTags.firstTag(ingredients.get(0));
                    return tag == null ? null : new TagStack(tag, 1);
                }
            }
        } else if (appeng.menu.SlotSemantics.SMITHING_TABLE_TEMPLATE.equals(semantic)
                || appeng.menu.SlotSemantics.SMITHING_TABLE_BASE.equals(semantic)
                || appeng.menu.SlotSemantics.SMITHING_TABLE_ADDITION.equals(semantic)) {
            RecipeHolder<SmithingRecipe> holder = this.ae2tagcraft$findSmithingRecipe(level);
            if (holder == null || !(holder.value() instanceof SmithingRecipe recipe)) {
                return null;
            }
            List<Ingredient> ingredients = SmithingIngredients.of(recipe);
            int index = appeng.menu.SlotSemantics.SMITHING_TABLE_TEMPLATE.equals(semantic) ? 0
                    : appeng.menu.SlotSemantics.SMITHING_TABLE_BASE.equals(semantic) ? 1 : 2;
            if (index >= ingredients.size()) {
                return null;
            }
            ResourceLocation tag = RecipeTags.firstTag(ingredients.get(index));
            return tag == null ? null : new TagStack(tag, 1);
        }
        return null;
    }

    /**
     * 合成网格第 slotIndex 个槽位对应配方的哪个配料。
     * 有形状配方按物品包围盒对齐形状坐标；无序配方按槽位顺序贪心匹配配料。
     */
    @Unique
    @Nullable
    private Ingredient ae2tagcraft$ingredientForCraftingSlot(int slotIndex) {
        if (this.currentRecipe == null || slotIndex < 0 || slotIndex >= 9) {
            return null;
        }
        CraftingRecipe recipe = this.currentRecipe.value();
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < 9; i++) {
            GenericStack stack = this.encodedInputsInv.getStack(i);
            grid[i] = stack != null && stack.what() instanceof AEItemKey key ? key.toStack(1) : ItemStack.EMPTY;
        }
        if (grid[slotIndex].isEmpty()) {
            return null;
        }
        List<Ingredient> ingredients = recipe.getIngredients();
        if (recipe instanceof ShapedRecipe shaped) {
            int minX = 3;
            int minY = 3;
            for (int i = 0; i < 9; i++) {
                if (!grid[i].isEmpty()) {
                    int x = i % 3;
                    int y = i / 3;
                    if (x < minX) {
                        minX = x;
                    }
                    if (y < minY) {
                        minY = y;
                    }
                }
            }
            int rx = slotIndex % 3 - minX;
            int ry = slotIndex / 3 - minY;
            if (rx < 0 || rx >= shaped.getWidth() || ry < 0 || ry >= shaped.getHeight()) {
                return null;
            }
            int idx = ry * shaped.getWidth() + rx;
            return idx < ingredients.size() ? ingredients.get(idx) : null;
        }
        boolean[] used = new boolean[ingredients.size()];
        for (int i = 0; i < 9; i++) {
            if (grid[i].isEmpty()) {
                continue;
            }
            int match = -1;
            for (int j = 0; j < ingredients.size(); j++) {
                if (!used[j] && ingredients.get(j).test(grid[i])) {
                    match = j;
                    break;
                }
            }
            if (match >= 0) {
                used[match] = true;
            }
            if (i == slotIndex) {
                return match >= 0 ? ingredients.get(match) : null;
            }
        }
        return null;
    }
}
