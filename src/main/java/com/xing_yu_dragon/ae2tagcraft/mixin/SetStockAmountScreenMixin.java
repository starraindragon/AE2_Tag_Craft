package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.me.crafting.SetStockAmountScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.implementations.SetStockAmountMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ME Interface 的「设置库存数量」界面：在齿轮打开的这个界面里增加「转为请求标签」入口。
 */
@Mixin(SetStockAmountScreen.class)
public abstract class SetStockAmountScreenMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2tagcraft$addTagButton(SetStockAmountMenu menu, Inventory playerInventory, Component title,
                                          ScreenStyle style, CallbackInfo ci) {
        ((AEBaseScreenAccessor) (Object) this).ae2tagcraft$getWidgets().addButton(
                "ae2tagcraftConvertToTag",
                Component.translatable("ae2_tagcraft.button.convert_to_tag"),
                btn -> ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$sendClientActionNoArg(
                        "ae2tagcraftConfigListTags"));
    }
}
