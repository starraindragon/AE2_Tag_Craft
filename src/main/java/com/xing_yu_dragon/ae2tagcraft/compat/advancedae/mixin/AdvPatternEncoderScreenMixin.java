package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.widgets.Scrollbar;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.pedroksl.advanced_ae.client.gui.AdvPatternEncoderScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;

@Mixin(value = AdvPatternEncoderScreen.class, remap = false)
public abstract class AdvPatternEncoderScreenMixin {

    @Shadow
    private LinkedHashMap<AEKey, Direction> inputList;

    @Shadow
    private ArrayList<AdvPatternEncoderScreen.InputRow> rows;

    @Shadow
    private Scrollbar scrollbar;

    @Inject(method = "drawFG", at = @At("RETURN"))
    private void ae2tagcraft$drawTagMarkers(GuiGraphics guiGraphics, int offsetX, int offsetY,
                                           int mouseX, int mouseY, CallbackInfo ci) {
        AEBaseScreen<?> screen = (AEBaseScreen<?>) (Object) this;
        AEBaseMenu menu = (AEBaseMenu) screen.getMenu();
        if (menu.getSlots(SlotSemantics.MACHINE_OUTPUT).isEmpty()) {
            return;
        }
        ItemStack output = menu.getSlots(SlotSemantics.MACHINE_OUTPUT).get(0).getItem();
        TagPatternData data = output.isEmpty() ? null : output.get(TagPatternComponents.TAG_PATTERN.get());
        if (data == null || data.inputs().isEmpty()) {
            return;
        }

        int scrollLevel = this.scrollbar.getCurrentScroll();
        int visibleRows = Math.min(3, this.inputList.size());
        Font font = Minecraft.getInstance().font;
        for (int i = 0; i < visibleRows; i++) {
            int rowIndex = scrollLevel + i;
            if (rowIndex >= this.rows.size()) {
                break;
            }
            AEKey key = this.rows.get(rowIndex).key();
            if (!(key instanceof AEItemKey itemKey) || !this.ae2tagcraft$hasTagInput(data, itemKey)) {
                continue;
            }
            String badge = "#";
            int x = 19 + 16 - font.width(badge) + 1;
            int y = 23 + i * 20 - 1;
            PoseStack pose = guiGraphics.pose();
            pose.pushPose();
            pose.translate(0.0F, 0.0F, 200.0F);
            guiGraphics.drawString(font, badge, x, y, 0xFFFFFFFF, true);
            pose.popPose();
        }
    }

    private boolean ae2tagcraft$hasTagInput(TagPatternData data, AEItemKey itemKey) {
        for (TagStack tag : data.inputs()) {
            if (ItemTagMembers.members(tag.tag()).contains(itemKey.getItem())) {
                return true;
            }
        }
        return false;
    }
}
