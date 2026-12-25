package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.slot.AppEngSlot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagSlotLookup;
import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 标签槽位显示：
 * <ul>
 *   <li>样板槽位（标签槽）画的是标签成员的循环显示，数量角标按槽位数量还原；</li>
 *   <li>任何槽位里显示的是「带标签标记的物品」时（如设置数量界面的预览槽），同样循环显示标签成员；</li>
 *   <li>这些槽位右上角画一个和 JEI 一样的「#」标签标志。</li>
 * </ul>
 *
 * <p>做法是在 {@code renderSlot} 的 HEAD 直接接管绘制：用原版的
 * {@code renderSlotContents} 画物品，然后取消原版绘制，位置和阴影都正确。
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @Shadow
    @Final
    protected AbstractContainerMenu menu;

    @Shadow
    protected abstract void renderSlotContents(GuiGraphics guiGraphics, ItemStack stack, Slot slot, String amount);

    @Inject(method = "renderSlot", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$renderTagSlot(GuiGraphics guiGraphics, Slot slot, CallbackInfo ci) {
        ItemStack display = this.ae2tagcraft$tagDisplayStack(slot);
        if (display == null) {
            return;
        }
        // AE2 normally hides AppEngSlot amounts through a ModifyVariable at the
        // vanilla renderSlot STORE. Our HEAD cancellation never reaches that STORE.
        // Honor the slot's hideAmount here so screens that draw their own amount
        // (for example Data Sanctum Large Interface) do not get a second count
        // from the vanilla item decoration.
        boolean hideAmount = slot instanceof AppEngSlot appEngSlot && appEngSlot.isHideAmount();
        this.renderSlotContents(guiGraphics, display, slot, hideAmount ? "" : null);
        this.ae2tagcraft$drawTagBadge(guiGraphics, slot);
        ci.cancel();
    }

    @Redirect(
            method = "renderTooltip",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack ae2tagcraft$tooltipCycleItem(Slot slot) {
        ItemStack display = this.ae2tagcraft$tagDisplayStack(slot);
        return display != null ? display : slot.getItem();
    }

    /** 右上角的「#」标签标志（对齐 JEI 标签徽标的位置）。 */
    private void ae2tagcraft$drawTagBadge(GuiGraphics guiGraphics, Slot slot) {
        String badge = "#";
        Font font = Minecraft.getInstance().font;
        int x = slot.x + 16 - font.width(badge) + 1;
        int y = slot.y - 1;
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 200.0F);
        guiGraphics.drawString(font, badge, x, y, 0xFFFFFFFF, true);
        pose.popPose();
    }

    /**
     * 标签槽位当前要显示的物品：
     * 标签当前秒的成员 + 原数量（超过物品最大堆叠时用 AE2 的通用堆叠包装，数量角标才正确）。
     * 来源有两种：样板槽位（由菜单查询得到标签），或槽位物品本身带标签标记（设置数量界面预览槽等）。
     */
    private ItemStack ae2tagcraft$tagDisplayStack(Slot slot) {
        ResourceLocation tag = null;
        long amount = 1L;

        if (this.menu instanceof TagSlotLookup lookup) {
            TagStack tagStack = lookup.ae2tagcraft$tagAtSlot(slot);
            if (tagStack != null) {
                tag = tagStack.tag();
                amount = Math.max(1L, tagStack.amount());
            }
        }
        if (tag == null) {
            GenericStack generic = GenericStack.fromItemStack(slot.getItem());
            if (generic != null && generic.what() instanceof AEItemKey itemKey) {
                ResourceLocation marked = itemKey.getReadOnlyStack().get(TagPatternComponents.SLOT_TAG.get());
                if (marked != null) {
                    tag = marked;
                    amount = Math.max(1L, generic.amount());
                }
            }
        }
        if (tag == null) {
            return null;
        }

        List<Item> members = ItemTagMembers.members(tag);
        if (members.isEmpty()) {
            return null;
        }
        int index = (int) ((System.currentTimeMillis() / 1000L) % members.size());
        AEItemKey key = AEItemKey.of(members.get(index));
        if (key == null) {
            return null;
        }
        if (amount <= key.getMaxStackSize()) {
            return key.toStack((int) amount);
        }
        return GenericStack.wrapInItemStack(key, amount);
    }
}
