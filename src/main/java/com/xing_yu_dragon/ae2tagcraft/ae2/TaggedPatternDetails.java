package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.IPatternDetails.PatternInputSink;
import appeng.api.crafting.PatternDetailsTooltip;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 在 AE2 原生样板详情外再包一层标签输入。
 *
 * <p>标签输入被展开为「可能输入列表」= 标签的全部成员物品，
 * 这样 AE2 的样板供应商 / 合成 CPU 会按任意成员取料，一种不够自动换另一种。
 *
 * <p>标签部分从原生输入里「扣掉」对应数量的具体物品需求（标签与成员物品混合时，
 * 剩余的具体物品需求会保留），避免双重计数；同标签的多个槽位合并为一条需求。
 */
public class TaggedPatternDetails implements IPatternDetails, TagAwarePatternDetails {

    private final IPatternDetails base;
    private final TagPatternData data;
    private final IInput[] inputs;
    private final List<GenericStack> outputs;
    /** 原生输入下标 → 包装后输入池下标（先具体物品池，再标签池）。 */
    private final int[][] baseToWrapper;
    private final int baseInputCount;
    /** 槽位（分子装配机网格 0..8）→ 标签 id；仅分子样板（合成/切石/锻造）由编码时记录。 */
    private final Map<Integer, ResourceLocation> slotTags;
    private final int[] concretePoolByBase;
    private final Map<ResourceLocation, Integer> tagPoolByTag;
    private final List<GenericStack> tooltipInputs;

    public TaggedPatternDetails(IPatternDetails base, TagPatternData data) {
        this.base = base;
        this.data = data;

        IInput[] baseInputs = base.getInputs();
        this.baseInputCount = baseInputs.length;

        Map<ResourceLocation, Long> merged = new LinkedHashMap<>();
        for (TagStack tag : data.inputs()) {
            merged.merge(tag.tag(), tag.amount(), Long::sum);
        }

        List<TagInput> tagInputs = new ArrayList<>();
        List<Long> tagAmounts = new ArrayList<>();
        List<ResourceLocation> tagIds = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Long> entry : merged.entrySet()) {
            TagInput tagInput = TagInput.of(new TagStack(entry.getKey(), entry.getValue()));
            if (tagInput != null) {
                tagInputs.add(tagInput);
                tagAmounts.add(entry.getValue());
                tagIds.add(entry.getKey());
            }
        }
        long[] tagRemaining = new long[tagAmounts.size()];
        for (int i = 0; i < tagRemaining.length; i++) {
            tagRemaining[i] = tagAmounts.get(i);
        }

        List<IInput> concreteInputs = new ArrayList<>();
        int[] concreteIndex = new int[this.baseInputCount];
        java.util.Arrays.fill(concreteIndex, -1);
        List<List<Integer>> tagsUsedByBase = new ArrayList<>(this.baseInputCount);
        for (int b = 0; b < this.baseInputCount; b++) {
            tagsUsedByBase.add(new ArrayList<>());
        }

        for (int b = 0; b < this.baseInputCount; b++) {
            IInput input = baseInputs[b];
            if (input == null) {
                continue;
            }
            GenericStack[] possible = input.getPossibleInputs();
            if (possible.length == 0) {
                continue;
            }
            AEKey first = possible[0].what();
            long remainingUnits = input.getMultiplier();
            for (int t = 0; t < tagInputs.size() && remainingUnits > 0; t++) {
                if (tagRemaining[t] <= 0L || !tagInputs.get(t).covers(first)) {
                    continue;
                }
                long take = Math.min(remainingUnits, tagRemaining[t]);
                remainingUnits -= take;
                tagRemaining[t] -= take;
                tagsUsedByBase.get(b).add(t);
            }
            if (remainingUnits > 0L) {
                concreteIndex[b] = concreteInputs.size();
                concreteInputs.add(remainingUnits == input.getMultiplier()
                        ? input
                        : new ScaledInput(input, remainingUnits));
            } else if (tagsUsedByBase.get(b).isEmpty()) {
                concreteIndex[b] = concreteInputs.size();
                concreteInputs.add(input);
            }
        }

        int concreteCount = concreteInputs.size();
        List<IInput> all = new ArrayList<>(concreteInputs);
        all.addAll(tagInputs);
        this.inputs = all.toArray(IInput[]::new);

        this.concretePoolByBase = concreteIndex.clone();
        this.tagPoolByTag = new java.util.HashMap<>();
        for (int t = 0; t < tagIds.size(); t++) {
            this.tagPoolByTag.put(tagIds.get(t), concreteCount + t);
        }

        Map<Integer, ResourceLocation> slotTagMap = new LinkedHashMap<>();
        for (SlotTag slotTag : data.slotTags()) {
            slotTagMap.put(slotTag.slot(), slotTag.tag());
        }
        this.slotTags = Map.copyOf(slotTagMap);

        this.baseToWrapper = new int[this.baseInputCount][];
        for (int b = 0; b < this.baseInputCount; b++) {
            List<Integer> pools = new ArrayList<>();
            if (concreteIndex[b] >= 0) {
                pools.add(concreteIndex[b]);
            }
            for (int t : tagsUsedByBase.get(b)) {
                pools.add(concreteCount + t);
            }
            this.baseToWrapper[b] = pools.stream().mapToInt(Integer::intValue).toArray();
        }

        // Tooltip 输入列表：按原生输入顺序展示，被标签替换的部分直接显示标签键，
        // 不再保留对应具体物品（否则界面看起来像同时需要具体物品和标签）。
        List<GenericStack> displayInputs = new ArrayList<>();
        java.util.Set<Integer> shownTags = new java.util.HashSet<>();
        for (int b = 0; b < this.baseInputCount; b++) {
            for (int t : tagsUsedByBase.get(b)) {
                if (shownTags.add(t)) {
                    displayInputs.add(new GenericStack(TagKeys.of(tagIds.get(t)), tagAmounts.get(t)));
                }
            }
            int concrete = concreteIndex[b];
            if (concrete >= 0) {
                IInput concreteInput = concreteInputs.get(concrete);
                GenericStack[] possible = concreteInput.getPossibleInputs();
                if (possible.length > 0) {
                    displayInputs.add(new GenericStack(possible[0].what(),
                            possible[0].amount() * concreteInput.getMultiplier()));
                }
            }
        }
        for (int t = 0; t < tagIds.size(); t++) {
            if (shownTags.add(t)) {
                displayInputs.add(new GenericStack(TagKeys.of(tagIds.get(t)), tagAmounts.get(t)));
            }
        }
        this.tooltipInputs = List.copyOf(displayInputs);

        // 输出：标签输出替换成虚拟标签键（随机产出该标签的成员）
        Map<ResourceLocation, Long> mergedOutputs = new LinkedHashMap<>();
        for (TagStack tag : data.outputs()) {
            mergedOutputs.merge(tag.tag(), tag.amount(), Long::sum);
        }
        List<GenericStack> resolvedOutputs = new ArrayList<>();
        if (mergedOutputs.isEmpty()) {
            resolvedOutputs.addAll(base.getOutputs());
        } else {
            Map<ResourceLocation, Long> outputRemaining = new LinkedHashMap<>(mergedOutputs);
            for (GenericStack out : base.getOutputs()) {
                if (out == null) {
                    continue;
                }
                long units = out.amount();
                if (out.what() instanceof AEItemKey itemKey) {
                    java.util.Iterator<Map.Entry<ResourceLocation, Long>> it = outputRemaining.entrySet().iterator();
                    while (it.hasNext() && units > 0L) {
                        Map.Entry<ResourceLocation, Long> entry = it.next();
                        if (entry.getValue() <= 0L
                                || !ItemTagMembers.members(entry.getKey()).contains(itemKey.getItem())) {
                            continue;
                        }
                        long take = Math.min(units, entry.getValue());
                        units -= take;
                        entry.setValue(entry.getValue() - take);
                        ae2tagcraft$addTagOutput(resolvedOutputs, entry.getKey(), take);
                        if (entry.getValue() <= 0L) {
                            it.remove();
                        }
                    }
                }
                if (units > 0L) {
                    resolvedOutputs.add(new GenericStack(out.what(), units));
                }
            }
            for (Map.Entry<ResourceLocation, Long> entry : outputRemaining.entrySet()) {
                if (entry.getValue() > 0L) {
                    ae2tagcraft$addTagOutput(resolvedOutputs, entry.getKey(), entry.getValue());
                }
            }
        }
        this.outputs = List.copyOf(resolvedOutputs);
    }

    private static void ae2tagcraft$addTagOutput(List<GenericStack> list, ResourceLocation tagId, long amount) {
        if (amount <= 0L) {
            return;
        }
        AETagKey key = TagKeys.of(tagId);
        for (int i = 0; i < list.size(); i++) {
            GenericStack existing = list.get(i);
            if (existing.what() instanceof AETagKey existingTag && existingTag.tagId().equals(tagId)) {
                list.set(i, new GenericStack(key, existing.amount() + amount));
                return;
            }
        }
        list.add(new GenericStack(key, amount));
    }

    /** 是否包含标签输出。 */
    public boolean ae2tagcraft$hasTagOutputs() {
        for (GenericStack out : outputs) {
            if (out.what() instanceof AETagKey) {
                return true;
            }
        }
        return false;
    }

    /**
     * 把输出解析成合成计算里可用的具体产出。
     * 标签输出 T 必须完整落在需求集合 S 内（T ⊆ S）才能参与计划：
     * 取 T 的第一个成员作为产出代表；若 T 中有任何成员不在 S 内，则不能保证满足需求（返回 null）。
     * 因此请求具体物品时，标签内其他成员不会被当成该物品的产出；
     * 只有请求标签（或标签输入）时，才接受标签内的任意成员。
     */
    @Nullable
    public GenericStack ae2tagcraft$resolveOutput(GenericStack out, List<AEKey> demandKeys) {
        if (!(out.what() instanceof AETagKey tagKey)) {
            return out;
        }
        List<Item> members = ItemTagMembers.members(tagKey.tagId());
        if (members.isEmpty()) {
            return null;
        }
        AEItemKey representative = null;
        for (Item item : members) {
            AEItemKey key = AEItemKey.of(item);
            if (key == null || !demandKeys.contains(key)) {
                return null;
            }
            if (representative == null) {
                representative = key;
            }
        }
        return representative == null ? null : new GenericStack(representative, out.amount());
    }

    /** 原生第 baseInputIndex 个输入在包装后对应哪些输入池（先具体、后标签）。 */
    int[] ae2tagcraft$poolsForBaseInput(int baseInputIndex) {
        if (baseInputIndex < 0 || baseInputIndex >= this.baseToWrapper.length) {
            return new int[0];
        }
        return this.baseToWrapper[baseInputIndex];
    }

    int ae2tagcraft$concretePoolForBaseInput(int baseInputIndex) {
        if (baseInputIndex < 0 || baseInputIndex >= this.concretePoolByBase.length) {
            return -1;
        }
        return this.concretePoolByBase[baseInputIndex];
    }

    int ae2tagcraft$tagPoolForTag(ResourceLocation tag) {
        return this.tagPoolByTag.getOrDefault(tag, -1);
    }

    public boolean ae2tagcraft$hasSlotTags() {
        return !this.slotTags.isEmpty();
    }

    @Nullable
    public ResourceLocation ae2tagcraft$tagAtSlot(int slot) {
        return this.slotTags.get(slot);
    }

    int ae2tagcraft$baseInputCount() {
        return this.baseInputCount;
    }

    @Override
    public AEItemKey getDefinition() {
        return base.getDefinition();
    }

    @Override
    public IInput[] getInputs() {
        return inputs;
    }

    @Override
    public List<GenericStack> getOutputs() {
        return outputs;
    }

    @Override
    public GenericStack getPrimaryOutput() {
        // 标签输出的样板按「代表成员」登记到合成服务的可合成表里（后续按需求集合再判定是否可用）
        if (!outputs.isEmpty() && outputs.get(0).what() instanceof AETagKey tagKey) {
            List<Item> members = ItemTagMembers.members(tagKey.tagId());
            if (!members.isEmpty()) {
                AEItemKey key = AEItemKey.of(members.get(0));
                if (key != null) {
                    return new GenericStack(key, outputs.get(0).amount());
                }
            }
        }
        return outputs.isEmpty() ? base.getPrimaryOutput() : outputs.get(0);
    }

    /**
     * 样板 tooltip：标签输入显示成「#namespace:path × 数量」，
     * 而不是被展开后的第一个成员物品。
     */
    @Override
    public PatternDetailsTooltip getTooltip(Level level, TooltipFlag flags) {
        PatternDetailsTooltip baseTooltip = base.getTooltip(level, flags);
        PatternDetailsTooltip tooltip = new PatternDetailsTooltip(baseTooltip.getOutputMethod());
        for (IInput input : inputs) {
            if (input instanceof TagInput tagInput) {
                tooltip.addProperty(Component.translatable("ae2_tagcraft.tooltip.tag_requirement"),
                        Component.literal("#" + tagInput.tag() + " × " + tagInput.amount()));
            } else {
                GenericStack[] possible = input.getPossibleInputs();
                if (possible.length > 0) {
                    tooltip.addInput(possible[0].what(), possible[0].amount() * input.getMultiplier());
                }
            }
        }
        for (GenericStack output : getOutputs()) {
            if (output == null) {
                continue;
            }
            if (output.what() instanceof AETagKey tagKey) {
                tooltip.addProperty(Component.translatable("ae2_tagcraft.tooltip.tag_output"),
                        Component.literal("#" + tagKey.tagId() + " × " + output.amount()));
            } else {
                tooltip.addOutput(output.what(), output.amount());
            }
        }
        for (PatternDetailsTooltip.Property property : baseTooltip.getProperties()) {
            tooltip.addProperty(property.name(), property.value());
        }
        return tooltip;
    }

    @Override
    public boolean supportsPushInputsToExternalInventory() {
        return base.supportsPushInputsToExternalInventory();
    }

    @Override
    public void pushInputsToExternalInventory(KeyCounter[] inputHolder, PatternInputSink inputSink) {
        // 输入与原生样板一一对应时（例如只有标签输出），委托给原生样板，
        // 保留其它模组（如数据能源学）对处理样板输入推送/匹配规则的定制。
        if (!this.ae2tagcraft$hasTagInputs() && this.inputs.length == this.baseInputCount) {
            this.base.pushInputsToExternalInventory(inputHolder, inputSink);
            return;
        }
        IPatternDetails.super.pushInputsToExternalInventory(inputHolder, inputSink);
    }

    public TagPatternData data() {
        return data;
    }

    /**
     * 用于样板 tooltip 的输入列表：标签输入显示为标签键，且已从具体输入中扣除。
     */
    public List<GenericStack> ae2tagcraft$getTooltipInputs() {
        return this.tooltipInputs;
    }

    public IPatternDetails base() {
        return base;
    }

    /** 是否包含标签输入（非标签样板的包装器是纯透传）。 */
    boolean ae2tagcraft$hasTagInputs() {
        for (IInput input : inputs) {
            if (input instanceof TagInput) {
                return true;
            }
        }
        return false;
    }

    /** 与原生样板一致：按样板定义 / 标签数据判定相等，供 AE2 按样板查找供应商与任务表使用。 */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TaggedPatternDetails other)) {
            return false;
        }
        return this.base.equals(other.base) && this.data.equals(other.data);
    }

    @Override
    public int hashCode() {
        return 31 * this.base.hashCode() + this.data.hashCode();
    }

    /** 如果该输入是标签输入，返回它的标签 id；否则返回 null。 */
    @Nullable
    public static ResourceLocation tagOfInput(IPatternDetails.IInput input) {
        return input instanceof TaggedPatternDetails.TagInput tagInput ? tagInput.tag() : null;
    }

    /** 数量被缩减的原生输入（标签从该输入里扣掉一部分后，剩余的具体物品需求）。 */
    static final class ScaledInput implements IInput {
        private final IInput delegate;
        private final long multiplier;

        ScaledInput(IInput delegate, long multiplier) {
            this.delegate = delegate;
            this.multiplier = multiplier;
        }

        @Override
        public GenericStack[] getPossibleInputs() {
            return delegate.getPossibleInputs();
        }

        @Override
        public long getMultiplier() {
            return multiplier;
        }

        @Override
        public boolean isValid(AEKey input, Level level) {
            return delegate.isValid(input, level);
        }

        @Nullable
        @Override
        public AEKey getRemainingKey(AEKey template) {
            return delegate.getRemainingKey(template);
        }
    }

    /** 标签输入：可能输入 = 标签全部成员。 */
    static final class TagInput implements IInput {
        private final ResourceLocation tag;
        private final long amount;
        private final GenericStack[] possibleInputs;
        private final long multiplier;

        private TagInput(ResourceLocation tag, long amount, GenericStack[] possibleInputs, long multiplier) {
            this.tag = tag;
            this.amount = amount;
            this.possibleInputs = possibleInputs;
            this.multiplier = multiplier;
        }

        static TagInput of(TagStack tag) {
            List<Item> members = ItemTagMembers.members(tag.tag());
            if (members.isEmpty()) {
                return null;
            }
            List<GenericStack> possible = new ArrayList<>(members.size());
            for (Item item : members) {
                AEItemKey key = AEItemKey.of(item);
                if (key != null) {
                    possible.add(new GenericStack(key, 1L));
                }
            }
            if (possible.isEmpty()) {
                return null;
            }
            return new TagInput(tag.tag(), tag.amount(), possible.toArray(GenericStack[]::new), tag.amount());
        }

        ResourceLocation tag() {
            return tag;
        }

        long amount() {
            return amount;
        }

        boolean covers(AEKey key) {
            for (GenericStack possible : possibleInputs) {
                if (key.matches(possible)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public GenericStack[] getPossibleInputs() {
            return possibleInputs;
        }

        @Override
        public long getMultiplier() {
            return multiplier;
        }

        @Override
        public boolean isValid(AEKey input, Level level) {
            return covers(input);
        }

        @Override
        public AEKey getRemainingKey(AEKey template) {
            return null;
        }
    }
}
