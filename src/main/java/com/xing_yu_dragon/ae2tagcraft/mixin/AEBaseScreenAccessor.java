package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.WidgetContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读取 AEBaseScreen 的 widgets 容器，用来把自定义按钮注册进 AE2 的控件布局。
 */
@Mixin(AEBaseScreen.class)
public interface AEBaseScreenAccessor {

    @Accessor("widgets")
    WidgetContainer ae2tagcraft$getWidgets();
}
