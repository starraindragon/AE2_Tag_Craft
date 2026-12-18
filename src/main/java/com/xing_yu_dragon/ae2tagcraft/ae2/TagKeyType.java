package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * AE2 自定义键类型注册：让 {@link AETagKey} 能像物品/流体键一样在同步、NBT、GUI 里使用。
 */
public final class TagKeyType extends AEKeyType {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(AE2TagCraft.MODID, "tag");

    private static final MapCodec<AETagKey> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("tag").forGetter(AETagKey::tagId)
    ).apply(instance, AETagKey::new));

    public TagKeyType() {
        super(ID, AETagKey.class, Component.translatable("ae2_tagcraft.key_type"));
    }

    @Override
    public MapCodec<? extends AEKey> codec() {
        return CODEC;
    }

    @Override
    public AETagKey readFromPacket(RegistryFriendlyByteBuf input) {
        return new AETagKey(ResourceLocation.STREAM_CODEC.decode(input));
    }
}
