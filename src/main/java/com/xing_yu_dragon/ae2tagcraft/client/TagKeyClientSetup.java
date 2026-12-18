package com.xing_yu_dragon.ae2tagcraft.client;

import appeng.api.client.AEKeyRendering;
import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeys;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 客户端初始化：给自定义标签键注册渲染器。
 */
@EventBusSubscriber(modid = AE2TagCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TagKeyClientSetup {

    private TagKeyClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> AEKeyRendering.register(TagKeys.INSTANCE, AETagKey.class, new TagKeyRenderHandler()));
    }
}
