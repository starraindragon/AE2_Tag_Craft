package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.crafting.CraftAmountScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.me.crafting.CraftAmountMenu;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 AE2 的「合成数量」界面加一个按钮：转为请求标签。
 */
@Mixin(CraftAmountScreen.class)
public abstract class CraftAmountScreenMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2tagcraft$addConvertButton(CraftAmountMenu menu, Inventory playerInventory, Component title,
                                              ScreenStyle style, CallbackInfo ci) {
        var button = ((AEBaseScreenAccessor) (Object) this).ae2tagcraft$getWidgets().addButton(
                "ae2tagcraftConvertToTag", Component.translatable("ae2_tagcraft.button.convert_to_tag"),
                btn -> ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$sendClientActionNoArg("ae2tagcraftListTags"));
        button.setTooltip(Tooltip.create(Component.translatable("ae2_tagcraft.tooltip.convert_to_tag")));
    }
}
