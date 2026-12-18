package com.xing_yu_dragon.ae2tagcraft.ae2;

import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 本模组注册的数据组件。
 */
public final class TagPatternComponents {

    public static final DeferredRegister<DataComponentType<?>> REGISTRY =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, AE2TagCraft.MODID);

    /** 挂在 AE2 样板物品上的标签输入 / 输出数据。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TagPatternData>> TAG_PATTERN =
            REGISTRY.register("tag_pattern", () -> DataComponentType.<TagPatternData>builder()
                    .persistent(TagPatternData.CODEC)
                    .networkSynchronized(TagPatternData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    /**
     * 挂在处理样板槽位里的物品上的标记：该槽位代表这个物品标签。
     * 编码处理样板时读出来转成 {@link TagPatternData} 输入。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.resources.ResourceLocation>> SLOT_TAG =
            REGISTRY.register("slot_tag", () -> DataComponentType.<net.minecraft.resources.ResourceLocation>builder()
                    .persistent(net.minecraft.resources.ResourceLocation.CODEC)
                    .networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    private TagPatternComponents() {
    }
}
