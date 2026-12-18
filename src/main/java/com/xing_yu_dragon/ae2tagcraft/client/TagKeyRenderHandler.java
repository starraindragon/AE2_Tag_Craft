package com.xing_yu_dragon.ae2tagcraft.client;

import appeng.api.client.AEKeyRenderHandler;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.mojang.blaze3d.vertex.PoseStack;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * 标签键的客户端渲染：用标签第一个成员物品的图标 + 右上角「#」表示标签池。
 */
public final class TagKeyRenderHandler implements AEKeyRenderHandler<AETagKey> {

    @Override
    public void drawInGui(Minecraft minecraft, GuiGraphics guiGraphics, int x, int y, AETagKey key) {
        List<Item> members = ItemTagMembers.members(key.tagId());
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        if (!members.isEmpty()) {
            ItemStack display = new ItemStack(members.get(0));
            guiGraphics.renderItem(display, x, y);
            guiGraphics.renderItemDecorations(minecraft.font, display, x, y, "");
        }
        String badge = "#";
        int bx = x + 16 - minecraft.font.width(badge) + 1;
        pose.translate(0.0F, 0.0F, 200.0F);
        guiGraphics.drawString(minecraft.font, badge, bx, y - 1, 0xFFFFFFFF, true);
        pose.popPose();
    }

    @Override
    public void drawOnBlockFace(PoseStack poseStack, MultiBufferSource buffers, AETagKey what, float scale,
                                int combinedLight, Level level) {
        List<Item> members = ItemTagMembers.members(what.tagId());
        if (members.isEmpty()) {
            return;
        }
        ItemStack display = new ItemStack(members.get(0));
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, 0.01F);
        poseStack.mulPose(new Matrix4f().scale(scale, scale, 0.001F));
        poseStack.last().normal().rotateX((float) (-Math.PI / 4));
        Minecraft.getInstance().getItemRenderer().renderStatic(display, ItemDisplayContext.GUI, combinedLight,
                OverlayTexture.NO_OVERLAY, poseStack, buffers, level, 0);
        poseStack.popPose();
    }

    @Override
    public Component getDisplayName(AETagKey key) {
        return Component.literal("#" + key.tagId());
    }

    @Override
    public List<Component> getTooltip(AETagKey key) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("#" + key.tagId()));
        List<Item> members = ItemTagMembers.members(key.tagId());
        lines.add(Component.translatable("ae2_tagcraft.tooltip.tag_key.members", members.size())
                .withStyle(ChatFormatting.GRAY));
        return lines;
    }
}
