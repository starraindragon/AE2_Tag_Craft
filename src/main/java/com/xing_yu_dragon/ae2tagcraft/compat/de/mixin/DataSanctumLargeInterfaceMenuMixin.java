package com.xing_yu_dragon.ae2tagcraft.compat.de.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import com.fish_dan_.data_energistics.ae2.sanctum.DataSanctumInterfaceInventory;
import com.fish_dan_.data_energistics.ae2.sanctum.DataSanctumLargeInterfaceHost;
import com.fish_dan_.data_energistics.ae2.sanctum.InterfaceStockLogic;
import com.fish_dan_.data_energistics.menu.sanctum.DataSanctumLargeInterfaceMenu;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagRequestSupport;
import com.xing_yu_dragon.ae2tagcraft.mixin.AEBaseMenuInvoker;
import com.xing_yu_dragon.ae2tagcraft.net.ConfigTagListPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Consumer;

/**
 * Data Sanctum Large Interface 的配置槽页不使用 AE2 的 SetStockAmountMenu，
 * 因此这里给它添加同样的标签选择客户端动作。选择标签后直接写回配置槽，
 * 并保留原有的数量、unlimited 与 connector policy。
 */
@Mixin(targets = "com.fish_dan_.data_energistics.menu.sanctum.DataSanctumLargeInterfaceMenu",
        remap = false)
public abstract class DataSanctumLargeInterfaceMenuMixin {

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void ae2tagcraft$registerTagActions(int id, Inventory playerInventory,
                                               DataSanctumLargeInterfaceHost host, CallbackInfo ci) {
        AEBaseMenuInvoker self = (AEBaseMenuInvoker) (Object) this;
        Consumer<Integer> listTags = this::ae2tagcraft$sendTagList;
        self.ae2tagcraft$registerClientAction("ae2tagcraftConfigListTags", Integer.class, listTags);
        Consumer<String> setTag = this::ae2tagcraft$setConfigTag;
        self.ae2tagcraft$registerClientAction("ae2tagcraftSetConfigTag", String.class, setTag);
    }

    private void ae2tagcraft$sendTagList(Integer slot) {
        DataSanctumLargeInterfaceMenu self = (DataSanctumLargeInterfaceMenu) (Object) this;
        if (!(self.getPlayer() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        DataSanctumLargeInterfaceHost host = (DataSanctumLargeInterfaceHost) self.getHost();
        DataSanctumInterfaceInventory config = (DataSanctumInterfaceInventory) host.getConfig();
        if (slot == null || slot < 0 || slot >= config.size() || !config.isSlotUnlocked(slot)) {
            return;
        }
        GenericStack stack = config.getStack(slot);
        if (stack == null || !(stack.what() instanceof AEItemKey itemKey)) {
            return;
        }
        ResourceLocation currentTag = TagConfigKeys.tagOf(itemKey);
        AEItemKey base = TagConfigKeys.withoutTag(itemKey);
        List<ResourceLocation> tags;
        if (host.getInterfaceLogic().getUpgrades().isInstalled(AEItems.CRAFTING_CARD)) {
            var grid = TagRequestSupport.grid(self);
            tags = grid == null ? List.of()
                    : TagRequestSupport.craftableTags(grid.getCraftingService(), base.getItem());
        } else {
            tags = TagRequestSupport.allTags(base.getItem());
        }
        PacketDistributor.sendToPlayer(serverPlayer, new ConfigTagListPayload(
                slot, currentTag == null ? "" : currentTag.toString(), tags));
    }

    private void ae2tagcraft$setConfigTag(String payload) {
        if (payload == null) {
            return;
        }
        int sep = payload.indexOf('|');
        if (sep <= 0) {
            return;
        }
        int slot;
        try {
            slot = Integer.parseInt(payload.substring(0, sep));
        } catch (NumberFormatException e) {
            return;
        }
        String tagPart = payload.substring(sep + 1);
        ResourceLocation tag = tagPart.isEmpty() ? null : ResourceLocation.tryParse(tagPart);
        if (!tagPart.isEmpty() && tag == null) {
            return;
        }
        DataSanctumLargeInterfaceMenu self = (DataSanctumLargeInterfaceMenu) (Object) this;
        DataSanctumLargeInterfaceHost host = (DataSanctumLargeInterfaceHost) self.getHost();
        DataSanctumInterfaceInventory config = (DataSanctumInterfaceInventory) host.getConfig();
        if (slot < 0 || slot >= config.size() || !config.isSlotUnlocked(slot)) {
            return;
        }
        GenericStack current = config.getStack(slot);
        if (current == null || !(current.what() instanceof AEItemKey itemKey)) {
            return;
        }
        AEItemKey replacement = TagConfigKeys.withTag(TagConfigKeys.withoutTag(itemKey), tag);
        boolean unlimited = config.isUnlimitedSlot(slot);
        var policy = config.getSlotPolicy(slot);
        config.beginBatch();
        try {
            config.setStack(slot, new GenericStack(replacement, current.amount()));
            config.setUnlimitedSlot(slot, unlimited);
            config.setSlotPolicy(slot, policy);
        } finally {
            config.endBatch();
        }
        ((InterfaceStockLogic) host.getInterfaceLogic()).updateStorage();
        self.broadcastChanges();
    }
}
