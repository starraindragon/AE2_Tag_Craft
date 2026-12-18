package com.xing_yu_dragon.ae2tagcraft.ae2;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** 记录某个样板槽位绑定到哪个标签（槽位编号为分子装配机 3x3 网格下标 0..8）。 */
public record SlotTag(int slot, ResourceLocation tag) {

    public static final Codec<SlotTag> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            Codec.intRange(0, 8).fieldOf("slot").forGetter(SlotTag::slot),
            ResourceLocation.CODEC.fieldOf("tag").forGetter(SlotTag::tag)
    ).apply(builder, SlotTag::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SlotTag> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SlotTag::slot,
            ResourceLocation.STREAM_CODEC, SlotTag::tag,
            SlotTag::new);

    public SlotTag {
        if (slot < 0 || slot > 8) {
            throw new IllegalArgumentException("slot must be in [0, 8], got " + slot);
        }
        if (tag == null) {
            throw new IllegalArgumentException("tag must not be null");
        }
    }
}
