package com.xing_yu_dragon.ae2tagcraft.ae2;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 挂在 AE2 样板物品上的附加组件数据：标签输入 / 标签输出 / 槽位→标签绑定。
 *
 * <p>不改动 AE2 自身的样板组件（ENCODED*Pattern），旧样板没有本组件时行为完全不变。
 */
public record TagPatternData(List<TagStack> inputs, List<TagStack> outputs, List<SlotTag> slotTags) {

    private static final int MAX_INPUTS = 1024;
    private static final int MAX_OUTPUTS = 1024;
    private static final int MAX_SLOT_TAGS = 9;

    public static final TagPatternData EMPTY = new TagPatternData(List.of(), List.of(), List.of());

    public static final Codec<TagPatternData> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            TagStack.CODEC.listOf().optionalFieldOf("inputs", List.of()).forGetter(TagPatternData::inputs),
            TagStack.CODEC.listOf().optionalFieldOf("outputs", List.of()).forGetter(TagPatternData::outputs),
            SlotTag.CODEC.listOf().optionalFieldOf("slot_tags", List.of()).forGetter(TagPatternData::slotTags)
    ).apply(builder, TagPatternData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, TagPatternData> STREAM_CODEC = StreamCodec.composite(
            TagStack.STREAM_CODEC.apply(ByteBufCodecs.list()), TagPatternData::inputs,
            TagStack.STREAM_CODEC.apply(ByteBufCodecs.list()), TagPatternData::outputs,
            SlotTag.STREAM_CODEC.apply(ByteBufCodecs.list()), TagPatternData::slotTags,
            TagPatternData::new);

    public TagPatternData {
        inputs = Objects.requireNonNull(inputs, "inputs");
        outputs = Objects.requireNonNull(outputs, "outputs");
        slotTags = Objects.requireNonNull(slotTags, "slotTags");
        if (inputs.size() > MAX_INPUTS || outputs.size() > MAX_OUTPUTS || slotTags.size() > MAX_SLOT_TAGS * 4) {
            throw new IllegalArgumentException("tag pattern data exceeds size limits");
        }
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
        // 同一槽位重复绑定时保留最后一条
        Map<Integer, SlotTag> bySlot = new LinkedHashMap<>();
        for (SlotTag slotTag : slotTags) {
            if (slotTag == null) {
                throw new IllegalArgumentException("slotTag must not be null");
            }
            bySlot.put(slotTag.slot(), slotTag);
        }
        slotTags = List.copyOf(bySlot.values());
    }

    public TagPatternData withInput(TagStack stack) {
        List<TagStack> list = new ArrayList<>(inputs);
        list.add(stack);
        return new TagPatternData(list, outputs, slotTags);
    }

    public TagPatternData withOutput(TagStack stack) {
        List<TagStack> list = new ArrayList<>(outputs);
        list.add(stack);
        return new TagPatternData(inputs, list, slotTags);
    }

    public TagPatternData withSlotTag(SlotTag slotTag) {
        List<SlotTag> list = new ArrayList<>(slotTags);
        list.add(slotTag);
        return new TagPatternData(inputs, outputs, list);
    }

    public boolean isEmpty() {
        return inputs.isEmpty() && outputs.isEmpty() && slotTags.isEmpty();
    }
}
