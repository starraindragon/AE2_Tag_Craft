package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.implementations.IOBusScreen;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.IOBusMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Import/Export Bus 配置槽：鼠标中键打开标签选择界面。 */
@Mixin(AEBaseScreen.class)
public abstract class AEBaseScreenMixin {

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$middleClickExportBusSlot(double mouseX, double mouseY, int button,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (button != 2) {
            return;
        }
        AEBaseScreen<?> self = (AEBaseScreen<?>) (Object) this;
        if (!(self instanceof IOBusScreen)) {
            return;
        }
        if (!(self.getMenu() instanceof IOBusMenu menu)) {
            return;
        }
        if (menu.getType() != IOBusMenu.EXPORT_TYPE && menu.getType() != IOBusMenu.IMPORT_TYPE) {
            return;
        }
        Slot hovered = self.getSlotUnderMouse();
        if (hovered == null) {
            return;
        }
        List<Slot> configSlots = menu.getSlots(SlotSemantics.CONFIG);
        int index = configSlots.indexOf(hovered);
        if (index < 0) {
            return;
        }
        ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$sendClientAction(
                "ae2tagcraftConfigListTags", index);
        cir.setReturnValue(true);
    }
}
