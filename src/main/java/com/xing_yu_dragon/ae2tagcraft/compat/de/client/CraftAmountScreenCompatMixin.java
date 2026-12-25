package com.xing_yu_dragon.ae2tagcraft.compat.de.client;

import appeng.api.stacks.GenericStack;
import appeng.client.gui.me.crafting.CraftAmountScreen;
import appeng.menu.me.crafting.CraftAmountMenu;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.mixin.AbstractContainerScreenAccessor;
import com.xing_yu_dragon.ae2tagcraft.mixin.CraftAmountScreenAccessor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Data Energistics 用自己的长数字确认路径覆盖了原版「仅合成缺少数量」的处理。
 * 对标签请求，走回 AE2 原生确认包，让服务端的标签库存汇总生效；非标签请求
 * 保持 Data Energistics 的原有行为。
 */
@Mixin(value = CraftAmountScreen.class, priority = 1500)
public abstract class CraftAmountScreenCompatMixin {

    @Inject(method = "confirm", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$confirmTagRequest(CallbackInfo ci) {
        CraftAmountScreenAccessor accessor = (CraftAmountScreenAccessor) (Object) this;
        CraftAmountMenu menu = (CraftAmountMenu) ((AbstractContainerScreenAccessor) (Object) this)
                .ae2tagcraft$getMenu();
        GenericStack what = menu.getWhatToCraft();
        if (what == null || !(what.what() instanceof AETagKey)) {
            return;
        }
        int amount = accessor.ae2tagcraft$getAmountWidget().getIntValue().orElse(0);
        if (amount > 0) {
            menu.confirm(amount, accessor.ae2tagcraft$getAmountWidget().startsWithEquals(), Screen.hasShiftDown());
            ci.cancel();
        }
    }
}
