package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.crafting.pattern.AECraftingPattern;
import appeng.crafting.pattern.AESmithingTablePattern;
import appeng.crafting.pattern.AEStonecuttingPattern;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import com.xing_yu_dragon.ae2tagcraft.mixin.AECraftingPatternAccessor;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 给合成 / 切石 / 锻造样板用的标签包装器：
 * 这些样板在 AE2 里要通过分子装配机的 {@link IMolecularAssemblerSupportedPattern} 才能真正被压入并合成，
 * 所以包装器必须实现同一接口，并让它能接受标签的任意成员物品。
 *
 * <p>新编码的样板会记录「槽位→标签」绑定，填装配机网格时标签槽只从对应标签池取、具体槽只从具体池取；
 * 校验/合成时只把标签槽里的成员替换回编码物品。旧样板没有槽位信息时退回旧的按池顺序分配。
 */
public final class TaggedMolecularPatternDetails extends TaggedPatternDetails implements IMolecularAssemblerSupportedPattern {

    private final IMolecularAssemblerSupportedPattern assembler;

    public TaggedMolecularPatternDetails(IPatternDetails base, TagPatternData data) {
        super(base, data);
        this.assembler = (IMolecularAssemblerSupportedPattern) base;
    }

    @Override
    public ItemStack assemble(CraftingInput container, Level level) {
        IPatternDetails base = this.base();
        if (base instanceof AECraftingPattern crafting && !crafting.canSubstitute && this.ae2tagcraft$hasTagInputs()) {
            CraftingInput normalized = this.ae2tagcraft$normalize(container, crafting);
            if (normalized != null) {
                return this.assembler.assemble(normalized, level);
            }
        }
        return this.assembler.assemble(container, level);
    }

    /**
     * AE2 原生合成样板在未开启替代时按「编码时的具体物品」校验每个槽位；
     * 标签槽会放进同标签的任意成员，这里把标签槽里的成员临时换成编码时的原物品再做校验/合成。
     * 有槽位绑定信息时只替换标签槽，具体物品槽保持原样。
     */
    private CraftingInput ae2tagcraft$normalize(CraftingInput container, AECraftingPattern crafting) {
        AECraftingPatternAccessor accessor = (AECraftingPatternAccessor) crafting;
        List<GenericStack> sparse = accessor.ae2tagcraft$getSparseInputs();
        CraftingInput.Positioned positioned = accessor.ae2tagcraft$getPositionedPattern();
        if (sparse == null || positioned == null) {
            return null;
        }
        int width = container.width();
        int height = container.height();
        NonNullList<ItemStack> items = NonNullList.withSize(container.size(), ItemStack.EMPTY);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                items.set(x + y * width, container.getItem(x, y));
            }
        }
        boolean hasSlotTags = this.ae2tagcraft$hasSlotTags();
        boolean changed = false;
        for (int i = 0; i < 9 && i < sparse.size(); i++) {
            GenericStack entry = sparse.get(i);
            if (entry == null) {
                continue;
            }
            if (hasSlotTags && this.ae2tagcraft$tagAtSlot(i) == null) {
                // 具体物品槽：保持装配机放进去的物品（正常就是编码物品），不参与替换
                continue;
            }
            int x = i % 3 - positioned.left();
            int y = i / 3 - positioned.top();
            if (x < 0 || x >= width || y < 0 || y >= height) {
                continue;
            }
            ItemStack replacement = entry.what() instanceof AEItemKey itemKey
                    ? itemKey.toStack()
                    : GenericStack.wrapInItemStack(entry.what(), entry.amount());
            items.set(x + y * width, replacement);
            changed = true;
        }
        return changed ? CraftingInput.of(width, height, items) : null;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        IPatternDetails base = this.base();
        if (base instanceof AECraftingPattern crafting && !crafting.canSubstitute && this.ae2tagcraft$hasTagInputs()) {
            CraftingInput normalized = this.ae2tagcraft$normalize(input, crafting);
            if (normalized != null) {
                return this.assembler.getRemainingItems(normalized);
            }
        }
        return this.assembler.getRemainingItems(input);
    }

    /** 网格槽位（0..8）对应原版样板的第几个输入。 */
    private int ae2tagcraft$baseIndexForSlot(int slot) {
        IPatternDetails base = this.base();
        if (base instanceof AECraftingPattern) {
            int[] map = ((AECraftingPatternAccessor) base).ae2tagcraft$getSparseToCompressed();
            return slot >= 0 && slot < map.length ? map[slot] : -1;
        }
        if (base instanceof AESmithingTablePattern) {
            return switch (slot) {
                case 3 -> 0;
                case 4 -> 1;
                case 5 -> 2;
                default -> -1;
            };
        }
        if (base instanceof AEStonecuttingPattern) {
            return slot == 4 ? 0 : -1;
        }
        return -1;
    }

    @Override
    public boolean isItemValid(int slot, AEItemKey key, Level level) {
        if (key == null) {
            return false;
        }
        if (this.ae2tagcraft$hasSlotTags()) {
            ResourceLocation slotTag = this.ae2tagcraft$tagAtSlot(slot);
            if (slotTag != null) {
                if (key.getItem() != null && ItemTagMembers.members(slotTag).contains(key.getItem())) {
                    return true;
                }
            }
            // 标签槽接受标签任意成员；具体槽只按原版校验
            return this.assembler.isItemValid(slot, key, level);
        }
        // 旧样板没有槽位信息：按输入池兜底
        if (this.assembler.isItemValid(slot, key, level)) {
            return true;
        }
        int baseIndex = this.ae2tagcraft$baseIndexForSlot(slot);
        if (baseIndex < 0) {
            return false;
        }
        IInput[] wrapped = this.getInputs();
        for (int pool : this.ae2tagcraft$poolsForBaseInput(baseIndex)) {
            if (pool >= 0 && pool < wrapped.length
                    && wrapped[pool] instanceof TaggedPatternDetails.TagInput tag && tag.covers(key)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isSlotEnabled(int slot) {
        return this.assembler.isSlotEnabled(slot);
    }

    @Override
    public void fillCraftingGrid(KeyCounter[] table, CraftingGridAccessor gridAccessor) {
        IPatternDetails base = this.base();
        if (!(base instanceof AECraftingPattern || base instanceof AESmithingTablePattern
                || base instanceof AEStonecuttingPattern)) {
            this.assembler.fillCraftingGrid(table, gridAccessor);
            return;
        }
        IInput[] wrapped = this.getInputs();
        boolean hasSlotTags = this.ae2tagcraft$hasSlotTags();
        for (int slot = 0; slot < 9; slot++) {
            int baseIndex = this.ae2tagcraft$baseIndexForSlot(slot);
            if (baseIndex < 0) {
                continue;
            }
            if (hasSlotTags) {
                ResourceLocation slotTag = this.ae2tagcraft$tagAtSlot(slot);
                if (slotTag != null) {
                    int pool = this.ae2tagcraft$tagPoolForTag(slotTag);
                    this.ae2tagcraft$fillSlot(table, gridAccessor, slot, pool, wrapped);
                    continue;
                }
                // 具体物品槽：优先从具体池取；池为空时退回按顺序尝试
                int concretePool = this.ae2tagcraft$concretePoolForBaseInput(baseIndex);
                if (this.ae2tagcraft$fillSlot(table, gridAccessor, slot, concretePool, wrapped)) {
                    continue;
                }
            }
            for (int pool : this.ae2tagcraft$poolsForBaseInput(baseIndex)) {
                if (this.ae2tagcraft$fillSlot(table, gridAccessor, slot, pool, wrapped)) {
                    break;
                }
            }
        }
    }

    private boolean ae2tagcraft$fillSlot(KeyCounter[] table, CraftingGridAccessor gridAccessor, int slot, int pool,
                                         IInput[] wrapped) {
        if (pool < 0 || pool >= wrapped.length || pool >= table.length) {
            return false;
        }
        KeyCounter counter = table[pool];
        AEKey chosen = null;
        long chosenAmount = 0L;
        for (Object2LongMap.Entry<AEKey> entry : counter) {
            if (entry.getLongValue() > 0L) {
                chosen = entry.getKey();
                chosenAmount = entry.getLongValue();
                break;
            }
        }
        if (chosen == null) {
            return false;
        }
        if (chosen instanceof AEItemKey itemKey) {
            gridAccessor.set(slot, itemKey.toStack());
            counter.remove(chosen, 1L);
            return true;
        }
        long perUnit = wrapped[pool].getPossibleInputs()[0].amount();
        long needed = Math.max(1L, perUnit);
        if (chosenAmount >= needed) {
            gridAccessor.set(slot, GenericStack.wrapInItemStack(chosen, needed));
            counter.remove(chosen, needed);
            return true;
        }
        return false;
    }
}
