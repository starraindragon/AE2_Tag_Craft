package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.client.gui.Icon;
import appeng.client.gui.me.items.PatternEncodingTermScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.ToggleButton;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.EncodingMode;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagSubstitutionToggle;
import com.xing_yu_dragon.ae2tagcraft.client.TagSlotMemory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 在样板编码终端界面加一个「标签替换」开关按钮（复用 AE2 原版替换按钮的图标样式）。
 */
@Mixin(PatternEncodingTermScreen.class)
public abstract class PatternEncodingTermScreenMixin {

    @Unique
    private ToggleButton ae2tagcraft$tagButton;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2tagcraft$addTagButton(PatternEncodingTermMenu menu, Inventory playerInventory,
                                          Component title, ScreenStyle style, CallbackInfo ci) {
        ToggleButton button = new ToggleButton(Icon.S_SUBSTITUTION_ENABLED, Icon.S_SUBSTITUTION_DISABLED, onChange -> {
            if (menu instanceof TagSubstitutionToggle toggle) {
                toggle.ae2tagcraft$setTagSubstitutionEnabled(onChange);
            }
        });
        button.setHalfSize(true);
        button.setDisableBackground(true);
        button.setTooltipOn(List.of(
                Component.translatable("ae2_tagcraft.tooltip.tag_substitution_on"),
                Component.translatable("ae2_tagcraft.tooltip.tag_substitution_on.desc")
                        .withStyle(net.minecraft.ChatFormatting.GRAY)));
        button.setTooltipOff(List.of(
                Component.translatable("ae2_tagcraft.tooltip.tag_substitution_off"),
                Component.translatable("ae2_tagcraft.tooltip.tag_substitution_off.desc")
                        .withStyle(net.minecraft.ChatFormatting.GRAY)));
        ((AEBaseScreenAccessor) (Object) this).ae2tagcraft$getWidgets()
                .add("ae2tagcraftTagSubstitution", button);
        this.ae2tagcraft$tagButton = button;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void ae2tagcraft$rememberAmountSlot(double mouseX, double mouseY, int button,
                                                CallbackInfoReturnable<Boolean> cir) {
        TagSlotMemory.lastAmountSlotSemantic = null;
        PatternEncodingTermScreen<?> self = (PatternEncodingTermScreen<?>) (Object) this;
        if (!self.getMinecraft().options.keyPickItem.matchesMouse(button)) {
            return;
        }
        Slot slot = ((AbstractContainerScreenAccessor) (Object) this).ae2tagcraft$getHoveredSlot();
        if (slot != null) {
            TagSlotMemory.lastAmountSlotSemantic = self.getMenu().getSlotSemantic(slot);
        }
    }

    @Inject(method = "updateBeforeRender", at = @At("TAIL"))
    private void ae2tagcraft$updateTagButton(CallbackInfo ci) {
        if (this.ae2tagcraft$tagButton == null) {
            return;
        }
        PatternEncodingTermMenu menu = ((PatternEncodingTermScreen<?>) (Object) this).getMenu();
        if (!(menu instanceof TagSubstitutionToggle toggle)) {
            return;
        }
        this.ae2tagcraft$tagButton.setState(toggle.ae2tagcraft$isTagSubstitutionEnabled());
        EncodingMode mode = menu.getMode();
        int left;
        int bottom;
        switch (mode) {
            case PROCESSING -> {
                left = 88;
                bottom = 159;
            }
            case SMITHING_TABLE -> {
                left = 34;
                bottom = 151;
            }
            case STONECUTTING -> {
                left = 15;
                bottom = 151;
            }
            default -> {
                left = 100;
                bottom = 159;
            }
        }
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
        this.ae2tagcraft$tagButton.setVisibility(true);
        this.ae2tagcraft$tagButton.setX(accessor.ae2tagcraft$getLeftPos() + left);
        this.ae2tagcraft$tagButton.setY(accessor.ae2tagcraft$getTopPos()
                + accessor.ae2tagcraft$getImageHeight() - bottom);
    }
}
