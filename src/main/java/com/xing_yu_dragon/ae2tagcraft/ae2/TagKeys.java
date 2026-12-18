package com.xing_yu_dragon.ae2tagcraft.ae2;

import net.minecraft.resources.ResourceLocation;

/**
 * 标签键单例入口。
 */
public final class TagKeys {

    public static final TagKeyType INSTANCE = new TagKeyType();

    private TagKeys() {
    }

    public static AETagKey of(ResourceLocation tagId) {
        return new AETagKey(tagId);
    }
}
