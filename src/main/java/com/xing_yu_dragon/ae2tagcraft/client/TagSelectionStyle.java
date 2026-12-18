package com.xing_yu_dragon.ae2tagcraft.client;

import appeng.client.gui.style.ScreenStyle;
import com.google.gson.JsonObject;
import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.Reader;

/**
 * 加载本模组自己的界面样式（AE2 的 StyleManager 只从 ae2 命名空间读取样式文件）。
 */
public final class TagSelectionStyle {

    private static final ResourceLocation STYLE_ID =
            ResourceLocation.fromNamespaceAndPath(AE2TagCraft.MODID, "screens/tag_picker.json");

    private static ScreenStyle cached;

    private TagSelectionStyle() {
    }

    public static synchronized ScreenStyle load() {
        if (cached != null) {
            return cached;
        }
        try {
            Resource resource = Minecraft.getInstance().getResourceManager().getResource(STYLE_ID)
                    .orElseThrow(() -> new IllegalStateException("缺少界面样式: " + STYLE_ID));
            JsonObject document;
            try (Reader reader = resource.openAsReader()) {
                document = ScreenStyle.GSON.fromJson(reader, JsonObject.class);
            }
            ScreenStyle style = ScreenStyle.GSON.fromJson(document, ScreenStyle.class);
            style.validate();
            cached = style;
            return style;
        } catch (Exception e) {
            throw new RuntimeException("加载界面样式失败: " + STYLE_ID, e);
        }
    }
}
