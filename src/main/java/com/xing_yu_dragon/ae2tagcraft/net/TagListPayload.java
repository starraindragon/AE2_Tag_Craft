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

/** 服务端返回：当前请求物品可转换、且网络内有样板能直接产出的标签列表。 */
public record TagListPayload(List<ResourceLocation> tags) implements CustomPacketPayload {

    public static final Type<TagListPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(AE2TagCraft.MODID, "tag_list"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TagListPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), TagListPayload::tags,
                    TagListPayload::new);

    @Override
    public Type<TagListPayload> type() {
        return TYPE;
    }

    public static void handle(TagListPayload payload, IPayloadContext context) {
        // 客户端界面代码隔离在 client 包，避免专用服务器加载 TagListPayload 时解析到客户端类
        context.enqueueWork(() -> ClientTagListHandler.handle(payload.tags()));
    }
}
