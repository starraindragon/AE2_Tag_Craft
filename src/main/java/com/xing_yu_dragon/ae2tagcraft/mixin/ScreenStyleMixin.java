package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.style.WidgetStyle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 给「标签替换」按钮补一个布局样式（在 AE2 原版的替换按钮右边，left=100 / bottom=159）。
 */
@Mixin(ScreenStyle.class)
public abstract class ScreenStyleMixin {

    private static final String AE2TAGCRAFT_TAG_BUTTON = "ae2tagcraftTagSubstitution";
    private static final String AE2TAGCRAFT_REPLACE_WITH_TAG = "ae2tagcraftReplaceWithTag";
    private static final String AE2TAGCRAFT_CONVERT_TO_TAG = "ae2tagcraftConvertToTag";

    private static WidgetStyle ae2tagcraft$tagButtonStyle() {
        WidgetStyle style = new WidgetStyle();
        style.setLeft(100);
        style.setBottom(159);
        return style;
    }

    private static WidgetStyle ae2tagcraft$replaceWithTagStyle() {
        WidgetStyle style = new WidgetStyle();
        style.setLeft(20);
        style.setTop(108);
        style.setWidth(80);
        style.setHeight(18);
        return style;
    }

    private static WidgetStyle ae2tagcraft$convertToTagStyle() {
        WidgetStyle style = new WidgetStyle();
        style.setLeft(20);
        style.setTop(108);
        style.setWidth(80);
        style.setHeight(18);
        return style;
    }

    @Inject(method = "getWidget", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$provideTagButtonStyle(String id, CallbackInfoReturnable<WidgetStyle> cir) {
        if (AE2TAGCRAFT_TAG_BUTTON.equals(id)) {
            cir.setReturnValue(ae2tagcraft$tagButtonStyle());
        } else if (AE2TAGCRAFT_REPLACE_WITH_TAG.equals(id)) {
            cir.setReturnValue(ae2tagcraft$replaceWithTagStyle());
        } else if (AE2TAGCRAFT_CONVERT_TO_TAG.equals(id)) {
            cir.setReturnValue(ae2tagcraft$convertToTagStyle());
        }
    }
}
