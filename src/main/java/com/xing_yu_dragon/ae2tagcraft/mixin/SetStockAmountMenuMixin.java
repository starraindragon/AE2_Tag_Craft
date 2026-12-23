package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.menu.implementations.SetStockAmountMenu;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagRequestSupport;
import com.xing_yu_dragon.ae2tagcraft.net.ConfigTagListPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Consumer;

/**
 * ME Interface 的配置槽齿轮菜单（SetStockAmountMenu）支持标签配置。
 *
 * <p>这里只修改菜单里的「待保存物品 whatToStock」；真正写回接口配置仍由原界面的
 * Save 按钮完成，因此数量输入、取消/返回逻辑都保持原版行为。
 */
@Mixin(SetStockAmountMenu.class)
public abstract class SetStockAmountMenuMixin {

    @Shadow
    private int slot;

    @Shadow
    private AEKey whatToStock;

    @Shadow
    private int maxAmount;

    @Shadow
    @Final
    private Slot stockedItem;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2tagcraft$registerTagActions(int id, Inventory ip, appeng.helpers.InterfaceLogicHost host,
                                               CallbackInfo ci) {
        AEBaseMenuInvoker self = (AEBaseMenuInvoker) (Object) this;
        self.ae2tagcraft$registerClientActionNoArg("ae2tagcraftConfigListTags", this::sendTagList);
        Consumer<String> setTag = this::setConfigTag;
        self.ae2tagcraft$registerClientAction("ae2tagcraftSetConfigTag", String.class, setTag);
    }

    private void sendTagList() {
        SetStockAmountMenu self = (SetStockAmountMenu) (Object) this;
        if (!(self.getPlayer() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        ResourceLocation currentTag = TagConfigKeys.tagOf(this.whatToStock);
        @Nullable AEItemKey itemKey = this.whatToStock instanceof AEItemKey key ? key : null;
        List<ResourceLocation> tags = List.of();
        if (itemKey != null) {
            AEItemKey base = TagConfigKeys.withoutTag(itemKey);
            if (self.getHost().getUpgrades().isInstalled(AEItems.CRAFTING_CARD)) {
                var grid = TagRequestSupport.grid(self);
                tags = grid == null ? List.of()
                        : TagRequestSupport.craftableTags(grid.getCraftingService(), base.getItem());
            } else {
                tags = TagRequestSupport.allTags(base.getItem());
            }
        }
        PacketDistributor.sendToPlayer(serverPlayer, new ConfigTagListPayload(
                this.slot, currentTag == null ? "" : currentTag.toString(), tags));
    }

    private void setConfigTag(String payload) {
        if (payload == null) {
            return;
        }
        int sep = payload.indexOf('|');
        String tagPart = sep >= 0 ? payload.substring(sep + 1) : "";
        ResourceLocation tag = tagPart.isEmpty() ? null : ResourceLocation.tryParse(tagPart);
        if (!tagPart.isEmpty() && tag == null) {
            return;
        }
        if (!(this.whatToStock instanceof AEItemKey itemKey)) {
            return;
        }
        AEItemKey base = TagConfigKeys.withoutTag(itemKey);
        AEItemKey replacement = TagConfigKeys.withTag(base, tag);
        SetStockAmountMenu self = (SetStockAmountMenu) (Object) this;
        GenericStack current = self.getHost().getConfig().getStack(this.slot);
        long amount = current != null ? current.amount() : 1L;
        // 立即把键写回配置槽，否则原版 Save 的「配置键 == whatToStock」校验会因为标签转换而失败。
        self.getHost().getConfig().setStack(this.slot, new GenericStack(replacement, amount));
        this.whatToStock = replacement;
        ItemStack display = replacement.wrapForDisplayOrFilter();
        this.stockedItem.set(display);
        this.maxAmount = (int) Math.min(Integer.MAX_VALUE,
                self.getHost().getConfig().getMaxAmount(replacement));
        self.broadcastChanges();
    }
}
