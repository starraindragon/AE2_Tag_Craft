package com.xing_yu_dragon.ae2tagcraft.client;

import appeng.menu.AEBaseMenu;
import com.xing_yu_dragon.ae2tagcraft.mixin.AEBaseMenuInvoker;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 从「合成数量」界面点「转为请求标签」后弹出：只列出网络内存在标签产出样板、能直接产出的标签。
 * 选中后把请求目标转换为标签，并回到数量界面（原数量保留）。
 */
public class TagRequestPickerScreen extends Screen {

    private static final int ROW_HEIGHT = 16;
    private static final int MAX_ROWS = 8;
    private static final int PREVIEW_COLS = 9;
    private static final int PREVIEW_ROWS = 6;
    private static final int PREVIEW_CELL = 18;

    private final Screen parent;
    private final List<ResourceLocation> tags;
    private final int amount;
    private final boolean configMode;
    private final int configSlot;
    private final String currentTag;
    private int scroll;

    public TagRequestPickerScreen(Screen parent, List<ResourceLocation> tags, int amount) {
        super(Component.translatable("ae2_tagcraft.screen.select_tag"));
        this.parent = parent;
        this.tags = List.copyOf(tags);
        this.amount = Math.max(1, amount);
        this.configMode = false;
        this.configSlot = -1;
        this.currentTag = "";
    }

    /** 自动请求宿主的配置槽：选择标签或恢复普通物品，操作通过父界面的客户端动作提交。 */
    public TagRequestPickerScreen(Screen parent, List<ResourceLocation> tags, int configSlot, String currentTag) {
        super(Component.translatable("ae2_tagcraft.screen.select_tag"));
        this.parent = parent;
        this.tags = List.copyOf(tags);
        this.amount = 1;
        this.configMode = true;
        this.configSlot = configSlot;
        this.currentTag = currentTag == null ? "" : currentTag;
    }

    private int panelWidth() {
        int headerWidth = this.font.width(
                this.headerText().getString());
        int hintWidth = this.font.width(
                Component.translatable("ae2_tagcraft.hint.click_scroll").getString());
        int w = Math.max(150, Math.max(headerWidth, hintWidth) + 16);
        for (ResourceLocation tag : this.tags) {
            w = Math.max(w, 48 + Minecraft.getInstance().font.width("#" + tag));
        }
        return Math.min(Math.max(w, 150), 380);
    }

    private Component headerText() {
        return Component.translatable(this.configMode
                ? "ae2_tagcraft.config_tag_picker_header"
                : "ae2_tagcraft.tooltip.tag_request_header");
    }

    private int panelHeight() {
        int restoreExtra = this.hasCurrentTag() ? 24 : 0;
        if (this.tags.isEmpty()) {
            return 54 + restoreExtra;
        }
        return 34 + Math.min(this.tags.size(), MAX_ROWS) * ROW_HEIGHT + 6 + restoreExtra;
    }

    private int panelLeft() {
        return (this.width - this.panelWidth()) / 2;
    }

    private int panelTop() {
        return (this.height - this.panelHeight()) / 2;
    }

    private int listTop() {
        return this.panelTop() + 34;
    }

    private boolean hasCurrentTag() {
        return this.configMode && !this.currentTag.isEmpty();
    }

    private int restoreTop() {
        int rows = Math.min(this.tags.size(), MAX_ROWS);
        return this.listTop() + rows * ROW_HEIGHT + (this.tags.isEmpty() ? 20 : 4);
    }

    private int hoveredRow(double mouseY) {
        int row = (int) ((mouseY - this.listTop()) / ROW_HEIGHT);
        if (mouseY < this.listTop() || row < 0 || row >= MAX_ROWS) {
            return -1;
        }
        int index = row + this.scroll;
        return index < this.tags.size() ? index : -1;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(0, 0, this.width, this.height, 0x90000000);
        int left = this.panelLeft();
        int top = this.panelTop();
        int right = left + this.panelWidth();
        int bottom = top + this.panelHeight();
        guiGraphics.fill(left, top, right, bottom, 0xFFC6C6D0);
        guiGraphics.fill(left, top, right, top + 1, 0xFF413F54);
        guiGraphics.fill(left, bottom - 1, right, bottom, 0xFF413F54);
        guiGraphics.fill(left, top, left + 1, bottom, 0xFF413F54);
        guiGraphics.fill(right - 1, top, right, bottom, 0xFF413F54);
        guiGraphics.drawString(this.font,
                this.headerText().getString(),
                left + 8, top + 6, 0xFF413F54, false);
        String hint = Component.translatable("ae2_tagcraft.hint.click_scroll").getString();
        guiGraphics.drawString(this.font, hint, left + 8, top + 20,
                0xFF6B6B7B, false);

        if (this.tags.isEmpty()) {
            guiGraphics.drawString(this.font,
                    Component.translatable(this.configMode
                            ? "ae2_tagcraft.empty.no_tags_for_item"
                            : "ae2_tagcraft.empty.no_producible_tag").getString(),
                    left + 10, top + 36, 0xFF6B3B3B, false);
        } else {
            int hovered = this.hoveredRow(mouseY);
            int visible = Math.min(this.tags.size(), MAX_ROWS);
            for (int row = 0; row < visible; row++) {
                int index = row + this.scroll;
                if (index >= this.tags.size()) {
                    break;
                }
                int y = this.listTop() + row * ROW_HEIGHT;
                boolean highlight = index == hovered;
                if (highlight) {
                    guiGraphics.fill(left + 4, y, right - 4, y + ROW_HEIGHT - 1, 0xFF9FA4B8);
                }
                ResourceLocation tag = this.tags.get(index);
                List<Item> members = ItemTagMembers.members(tag);
                if (!members.isEmpty()) {
                    ItemStack icon = new ItemStack(members.get(0));
                    guiGraphics.renderItem(icon, left + 8, y);
                    guiGraphics.renderItemDecorations(this.font, icon, left + 8, y);
                }
                int color = tag.toString().equals(this.currentTag) ? 0xFF1F5F9F : 0xFF202020;
                guiGraphics.drawString(this.font, "#" + tag, left + 28, y + 4, color, false);
            }

            if (hovered >= 0) {
                this.renderMemberPreview(guiGraphics, right + 4, top, this.tags.get(hovered));
            }
        }

        if (this.hasCurrentTag()) {
            int restoreY = this.restoreTop();
            boolean restoreHovered = mouseX >= left + 4 && mouseX < right - 4
                    && mouseY >= restoreY && mouseY < restoreY + ROW_HEIGHT;
            if (restoreHovered) {
                guiGraphics.fill(left + 4, restoreY, right - 4, restoreY + ROW_HEIGHT - 1, 0xFF9FA4B8);
            }
            guiGraphics.drawString(this.font,
                    Component.translatable("ae2_tagcraft.button.restore_normal").getString(),
                    left + 10, restoreY + 4, 0xFF202020, false);
        }
    }

    private void renderMemberPreview(GuiGraphics guiGraphics, int x, int y, ResourceLocation tag) {
        List<Item> members = ItemTagMembers.members(tag);
        int cols = Math.min(members.size(), PREVIEW_COLS);
        int rows = Math.min((members.size() + PREVIEW_COLS - 1) / PREVIEW_COLS, PREVIEW_ROWS);
        int width = Math.max(1, cols) * PREVIEW_CELL + 6;
        int height = Math.max(1, rows) * PREVIEW_CELL + 6;
        int left = Math.min(x, this.width - width - 2);
        int top = Math.min(y, this.height - height - 2);
        guiGraphics.fill(left, top, left + width, top + height, 0xE0000000);
        guiGraphics.renderOutline(left, top, width, height, 0xFF8B8BA0);
        int shown = Math.min(members.size(), PREVIEW_COLS * PREVIEW_ROWS);
        for (int i = 0; i < shown; i++) {
            int col = i % PREVIEW_COLS;
            int row = i / PREVIEW_COLS;
            ItemStack stack = new ItemStack(members.get(i));
            guiGraphics.renderItem(stack, left + 3 + col * PREVIEW_CELL, top + 3 + row * PREVIEW_CELL);
            guiGraphics.renderItemDecorations(this.font, stack, left + 3 + col * PREVIEW_CELL, top + 3 + row * PREVIEW_CELL);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= this.panelLeft() && mouseX < this.panelLeft() + this.panelWidth()) {
            if (this.hasCurrentTag()) {
                int restoreY = this.restoreTop();
                if (mouseY >= restoreY && mouseY < restoreY + ROW_HEIGHT) {
                    this.restore();
                    return true;
                }
            }
            int index = this.hoveredRow(mouseY);
            if (index >= 0) {
                this.request(this.tags.get(index));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void request(ResourceLocation tag) {
        if (this.parent instanceof AbstractContainerScreen<?> container
                && container.getMenu() instanceof AEBaseMenu menu) {
            if (this.configMode) {
                ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$sendClientAction(
                        "ae2tagcraftSetConfigTag", this.configSlot + "|" + tag);
            } else {
                ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$sendClientAction(
                        "ae2tagcraftConvertToTag", tag.toString() + "|" + this.amount);
            }
        }
        this.minecraft.setScreen(this.parent);
    }

    private void restore() {
        if (this.parent instanceof AbstractContainerScreen<?> container
                && container.getMenu() instanceof AEBaseMenu menu) {
            ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$sendClientAction(
                    "ae2tagcraftSetConfigTag", this.configSlot + "|");
        }
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0) {
            this.scroll = Math.max(0, this.scroll - 1);
        } else if (scrollY < 0) {
            int maxScroll = Math.max(0, this.tags.size() - MAX_ROWS);
            this.scroll = Math.min(maxScroll, this.scroll + 1);
        }
        return true;
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
