package com.xing_yu_dragon.ae2tagcraft.client;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.me.items.PatternEncodingTermScreen;
import appeng.client.gui.me.items.SetProcessingPatternAmountScreen;
import appeng.client.gui.widgets.AE2Button;
import appeng.client.gui.widgets.TabButton;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import com.xing_yu_dragon.ae2tagcraft.mixin.AESubScreenInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Consumer;

/**
 * 选择标签界面：从处理样板输入槽当前物品所属的标签里挑一个。
 * 选好后返回「设置数量」界面（数量界面会换成新的物品预览，可继续调数量再保存）。
 */
public class TagSelectionScreen extends AEBaseScreen<PatternEncodingTermMenu> {

    private static final int ROW_HEIGHT = 16;
    private static final int VISIBLE_ROWS = 6;
    private static final int LIST_TOP = 42;
    private static final int MARGIN = 8;
    private static final int PREVIEW_COLS = 9;
    private static final int PREVIEW_MAX_ROWS = 6;
    private static final int CELL = 18;

    private final SetProcessingPatternAmountScreen<?> amountScreen;
    private final GenericStack currentStack;
    private final Consumer<GenericStack> setter;
    private final List<ResourceLocation> tags;
    private final ItemStack preview;
    private final ResourceLocation currentTag;
    private int scroll;

    public TagSelectionScreen(SetProcessingPatternAmountScreen<?> amountScreen, GenericStack currentStack,
                              Consumer<GenericStack> setter) {
        super(amountScreen.getMenu(), amountScreen.getMenu().getPlayerInventory(),
                Component.translatable("ae2_tagcraft.screen.select_tag"), TagSelectionStyle.load());
        this.amountScreen = amountScreen;
        this.currentStack = currentStack;
        this.setter = setter;
        ItemStack stack = currentStack.what() instanceof AEItemKey itemKey ? itemKey.toStack(1) : ItemStack.EMPTY;
        this.preview = stack;
        this.tags = stack.isEmpty() ? List.of() : ItemTagMembers.tagsContaining(stack.getItem());
        this.currentTag = stack.get(TagPatternComponents.SLOT_TAG.get());
        this.imageWidth = this.ae2tagcraft$computeWidth();
    }

    /** 面板宽度按内容自适应：最长标签、物品名、标题+提示、按钮。 */
    private int ae2tagcraft$computeWidth() {
        Font font = Minecraft.getInstance().font;
        int rowWidth = 0;
        for (ResourceLocation tag : this.tags) {
            rowWidth = Math.max(rowWidth, 20 + font.width("#" + tag));
        }
        int scrollbar = this.tags.size() > VISIBLE_ROWS ? 10 : 0;
        int need = rowWidth + MARGIN * 2 + scrollbar;
        need = Math.max(need, 24 + font.width(this.preview.getHoverName()) + MARGIN * 2);
        String title = Component.translatable("ae2_tagcraft.screen.select_tag").getString();
        String hintText = Component.translatable("ae2_tagcraft.hint.click_scroll").getString();
        need = Math.max(need, MARGIN + font.width(title) + 12 + font.width(hintText) + MARGIN);
        need = Math.max(need, (this.currentTag != null ? 86 : 0) + MARGIN * 2);
        need = Math.max(need, font.width(Component.translatable("ae2_tagcraft.empty.no_tags_for_item").getString()) + MARGIN * 2);
        return Mth.clamp(need, 150, 380);
    }

    @Override
    protected boolean shouldAddToolbar() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        TabButton back = new TabButton(Icon.BACK,
                Component.translatable("ae2_tagcraft.button.back"), btn -> this.switchToScreen(this.amountScreen));
        back.setX(this.leftPos + this.imageWidth - 24);
        back.setY(this.topPos - 12);
        this.addRenderableWidget(back);
        if (this.currentTag != null) {
            AE2Button clear = new AE2Button(this.leftPos + MARGIN, this.topPos + this.imageHeight - 24, 86, 18,
                    Component.translatable("ae2_tagcraft.button.restore_normal"), btn -> this.ae2tagcraft$removeTag());
            this.addRenderableWidget(clear);
        }
    }

    @Override
    public void drawBG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY, float partialTicks) {
        int w = this.imageWidth;
        int h = this.imageHeight;
        guiGraphics.fill(offsetX - 2, offsetY - 2, offsetX + w + 2, offsetY + h + 2, 0xFF3F3F4F);
        guiGraphics.fill(offsetX, offsetY, offsetX + w, offsetY + h, 0xFFC6C6D0);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.ae2tagcraft$renderContent(guiGraphics, mouseX, mouseY);
    }

    private int ae2tagcraft$listLeft() {
        return this.leftPos + MARGIN;
    }

    private int ae2tagcraft$listTop() {
        return this.topPos + LIST_TOP;
    }

    private boolean ae2tagcraft$hasScrollbar() {
        return this.tags.size() > VISIBLE_ROWS;
    }

    private int ae2tagcraft$listWidth() {
        return this.imageWidth - MARGIN * 2 - (this.ae2tagcraft$hasScrollbar() ? 10 : 0);
    }

    private void ae2tagcraft$renderContent(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int listLeft = this.ae2tagcraft$listLeft();
        int listTop = this.ae2tagcraft$listTop();
        int listWidth = this.ae2tagcraft$listWidth();

        if (!this.preview.isEmpty()) {
            this.drawItem(guiGraphics, this.leftPos + MARGIN, this.topPos + 20, this.preview);
            guiGraphics.drawString(this.font, this.preview.getHoverName(),
                    this.leftPos + MARGIN + 20, this.topPos + 24, 0xFF404040, false);
        }

        int hoveredRow = -1;
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int index = this.scroll + i;
            if (index >= this.tags.size()) {
                break;
            }
            ResourceLocation tag = this.tags.get(index);
            int rowY = listTop + i * ROW_HEIGHT;
            boolean hovered = mouseX >= listLeft && mouseX < listLeft + listWidth
                    && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            if (hovered) {
                hoveredRow = index;
                guiGraphics.fill(listLeft, rowY, listLeft + listWidth, rowY + ROW_HEIGHT, 0x66FFFFFF);
            }
            ItemStack icon = ItemTagMembers.members(tag).stream().findFirst()
                    .map(ItemStack::new).orElse(ItemStack.EMPTY);
            if (!icon.isEmpty()) {
                guiGraphics.renderItem(icon, listLeft, rowY);
            }
            int color = tag.equals(this.currentTag) ? 0xFF006400 : 0xFF404040;
            guiGraphics.drawString(this.font, "#" + tag, listLeft + 20, rowY + 4, color, false);
        }

        if (this.tags.isEmpty()) {
            guiGraphics.drawString(this.font,
                    Component.translatable("ae2_tagcraft.empty.no_tags_for_item").getString(),
                    listLeft + 4, listTop + 20, 0xFF404040, false);
        }

        if (this.ae2tagcraft$hasScrollbar()) {
            int trackX = this.leftPos + this.imageWidth - MARGIN - 5;
            int trackTop = listTop;
            int trackHeight = VISIBLE_ROWS * ROW_HEIGHT;
            guiGraphics.fill(trackX, trackTop, trackX + 4, trackTop + trackHeight, 0xFF8B8B9A);
            int thumbHeight = Math.max(8, trackHeight * VISIBLE_ROWS / this.tags.size());
            int maxScroll = this.tags.size() - VISIBLE_ROWS;
            int thumbY = trackTop + (trackHeight - thumbHeight) * this.scroll / Math.max(1, maxScroll);
            guiGraphics.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xFF5A5A6A);
        }

        String hint = Component.translatable("ae2_tagcraft.hint.click_scroll").getString();
        guiGraphics.drawString(this.font, hint,
                this.leftPos + this.imageWidth - MARGIN - this.font.width(hint),
                this.topPos + 6, 0xFF6A6A78, false);

        if (hoveredRow >= 0) {
            this.ae2tagcraft$renderMembersPreview(guiGraphics, this.tags.get(hoveredRow), mouseX, mouseY);
        }
    }

    /** 悬停标签时浮出该标签的全部成员预览。 */
    private void ae2tagcraft$renderMembersPreview(GuiGraphics guiGraphics, ResourceLocation tag, int mouseX, int mouseY) {
        List<Item> members = ItemTagMembers.members(tag);
        if (members.isEmpty()) {
            return;
        }
        int cols = Math.min(PREVIEW_COLS, members.size());
        int maxItems = Math.min(members.size(), cols * PREVIEW_MAX_ROWS);
        int rows = (maxItems + cols - 1) / cols;
        boolean truncated = members.size() > maxItems;
        int boxW = cols * CELL + 6;
        int boxH = rows * CELL + 6 + (truncated ? 10 : 0);

        int x = mouseX + 14;
        if (x + boxW > this.width - 2) {
            x = mouseX - boxW - 14;
        }
        x = Mth.clamp(x, 2, Math.max(2, this.width - boxW - 2));
        int y = Mth.clamp(mouseY - 8, 2, Math.max(2, this.height - boxH - 2));

        guiGraphics.fill(x, y, x + boxW, y + boxH, 0xF0100010);
        guiGraphics.renderOutline(x, y, boxW, boxH, 0xFF5000FF);
        for (int i = 0; i < maxItems; i++) {
            ItemStack stack = new ItemStack(members.get(i));
            guiGraphics.renderItem(stack, x + 3 + (i % cols) * CELL, y + 3 + (i / cols) * CELL);
        }
        if (truncated) {
            guiGraphics.drawString(this.font,
                    Component.translatable("ae2_tagcraft.tooltip.more_members", members.size()).getString(),
                    x + 4, y + 3 + rows * CELL, 0xFFAAAAAA, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int row = this.ae2tagcraft$rowAt(mouseX, mouseY);
            if (row >= 0 && row < this.tags.size()) {
                this.ae2tagcraft$choose(this.tags.get(row));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        int maxScroll = Math.max(0, this.tags.size() - VISIBLE_ROWS);
        if (maxScroll > 0) {
            int next = Mth.clamp(this.scroll + (deltaY > 0 ? -1 : 1), 0, maxScroll);
            if (next != this.scroll) {
                this.scroll = next;
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
    }

    private int ae2tagcraft$rowAt(double mouseX, double mouseY) {
        int listLeft = this.ae2tagcraft$listLeft();
        int listTop = this.ae2tagcraft$listTop();
        if (mouseX < listLeft || mouseX >= listLeft + this.ae2tagcraft$listWidth()
                || mouseY < listTop || mouseY >= listTop + VISIBLE_ROWS * ROW_HEIGHT) {
            return -1;
        }
        int row = this.scroll + (int) ((mouseY - listTop) / ROW_HEIGHT);
        return row < this.tags.size() ? row : -1;
    }

    private void ae2tagcraft$choose(ResourceLocation tag) {
        this.ae2tagcraft$apply(tag);
    }

    private void ae2tagcraft$removeTag() {
        this.ae2tagcraft$apply(null);
    }

    private void ae2tagcraft$apply(ResourceLocation tag) {
        GenericStack newStack = this.currentStack;
        if (this.currentStack.what() instanceof AEItemKey itemKey) {
            ItemStack stack = itemKey.toStack(1);
            if (tag == null) {
                stack.remove(TagPatternComponents.SLOT_TAG.get());
            } else {
                stack.set(TagPatternComponents.SLOT_TAG.get(), tag);
            }
            AEItemKey newKey = AEItemKey.of(stack);
            if (newKey != null) {
                newStack = new GenericStack(newKey, this.currentStack.amount());
            }
        }
        this.ae2tagcraft$reopenAmountScreen(newStack);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.switchToScreen(this.amountScreen);
        }
    }

    /**
     * 返回「设置数量」界面：旧界面在切换时是隐藏状态，直接用新物品栈重新打开一个数量界面，
     * 这样预览槽显示的是刚选好的标签物品，数量也还是原来的数量，可以继续调。
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void ae2tagcraft$reopenAmountScreen(GenericStack newStack) {
        PatternEncodingTermScreen<?> parent = (PatternEncodingTermScreen<?>) this.amountScreen.getParent();
        // 关闭旧的数量界面（移除它的客户端预览槽），回到样板编码终端
        ((AESubScreenInvoker) this.amountScreen).ae2tagcraft$returnToParent();
        SetProcessingPatternAmountScreen newAmount =
                new SetProcessingPatternAmountScreen(parent, newStack, this.setter);
        parent.switchToScreen(newAmount);
    }
}
