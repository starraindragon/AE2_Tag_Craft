package com.xing_yu_dragon.ae2tagcraft.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * 标签栈：一个物品标签 + 数量。与具体模组无关，供 AE2 / ECO 等适配层复用。
 *
 * <p>语义：
 * <ul>
 *   <li>作为输入：从该标签的任意成员中凑够 {@link #amount()} 个；</li>
 *   <li>作为输出：产物是该标签的随机成员，所有成员都计入该标签池。</li>
 * </ul>
 */
public record TagStack(ResourceLocation tag, long amount) {

    public static final Codec<TagStack> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            ResourceLocation.CODEC.fieldOf("tag").forGetter(TagStack::tag),
            Codec.LONG.fieldOf("amount").forGetter(TagStack::amount)
    ).apply(builder, TagStack::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, TagStack> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, TagStack::tag,
            ByteBufCodecs.VAR_LONG, TagStack::amount,
            TagStack::new);

    public TagStack {
        if (tag == null) {
            throw new IllegalArgumentException("tag must not be null");
        }
        if (amount <= 0L) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
