package com.xing_yu_dragon.ae2tagcraft.net;

import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import com.xing_yu_dragon.ae2tagcraft.client.ClientTagListHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** 服务端返回：某个配置槽可选择的产标签列表；currentTag 为空表示当前是具体物品。 */
public record ConfigTagListPayload(int slot, String currentTag, List<ResourceLocation> tags)
        implements CustomPacketPayload {

    public static final Type<ConfigTagListPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(AE2TagCraft.MODID, "config_tag_list"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigTagListPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ConfigTagListPayload::slot,
                    ByteBufCodecs.STRING_UTF8, ConfigTagListPayload::currentTag,
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), ConfigTagListPayload::tags,
                    ConfigTagListPayload::new);

    @Override
    public Type<ConfigTagListPayload> type() {
        return TYPE;
    }

    public static void handle(ConfigTagListPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientTagListHandler.handleConfig(
                payload.slot(), payload.currentTag(), payload.tags()));
    }
}
