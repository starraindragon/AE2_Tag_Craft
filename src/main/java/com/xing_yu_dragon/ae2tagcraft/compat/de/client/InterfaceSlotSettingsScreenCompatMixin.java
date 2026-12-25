package com.xing_yu_dragon.ae2tagcraft.compat.de.client;

import appeng.menu.AEBaseMenu;
import com.fish_dan_.data_energistics.ae2.sanctum.DataSanctumInterfaceConstants;
import com.fish_dan_.data_energistics.client.screen.machine.DataSanctumLargeInterfaceScreen;
import com.fish_dan_.data_energistics.client.screen.sanctum.InterfaceSlotSettingsScreen;
import com.xing_yu_dragon.ae2tagcraft.mixin.AbstractContainerScreenAccessor;
import com.xing_yu_dragon.ae2tagcraft.mixin.AEBaseMenuInvoker;
import com.xing_yu_dragon.ae2tagcraft.mixin.AEBaseScreenAccessor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Data Sanctum Large Interface / Part 的槽位设置子界面没有 AE2 的
 * SetStockAmountMenu，因此这里补一个同样的「转为请求标签」按钮。
 * 选完标签后由 ClientTagListHandler 返回到父界面，避免旧 key 覆盖标签配置。
 */
@Mixin(value = InterfaceSlotSettingsScreen.class, remap = false)
public abstract class InterfaceSlotSettingsScreenCompatMixin {

    @Shadow
    @Final
    private int page;

    @Shadow
    @Final
    private int slot;

    @Inject(method = "<init>(Lcom/fish_dan_/data_energistics/client/screen/machine/DataSanctumLargeInterfaceScreen;I)V",
            at = @At("RETURN"), remap = false)
    private void ae2tagcraft$addConvertButton(DataSanctumLargeInterfaceScreen parent, int slotOnPage,
                                             CallbackInfo ci) {
        var button = ((AEBaseScreenAccessor) (Object) this).ae2tagcraft$getWidgets().addButton(
                "ae2tagcraftConvertToTag", Component.translatable("ae2_tagcraft.button.convert_to_tag"),
                btn -> ae2tagcraft$requestTagList());
        button.setTooltip(Tooltip.create(Component.translatable("ae2_tagcraft.tooltip.convert_to_tag")));
    }

    private void ae2tagcraft$requestTagList() {
        AEBaseMenu menu = (AEBaseMenu) ((AbstractContainerScreenAccessor) (Object) this).ae2tagcraft$getMenu();
        int absoluteSlot = DataSanctumInterfaceConstants.stockSlotIndex(this.page, this.slot);
        ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$sendClientAction(
                "ae2tagcraftConfigListTags", absoluteSlot);
    }
}
