package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.menu.implementations.IOBusMenu;
import appeng.parts.automation.IOBusPart;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagRequestSupport;
import com.xing_yu_dragon.ae2tagcraft.net.ConfigTagListPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Consumer;

/** Import/Export Bus 配置槽的标签选择：中键点击槽位 -> 服务端返回可选标签 -> 客户端选择。 */
@Mixin(IOBusMenu.class)
public abstract class IOBusMenuMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2tagcraft$registerTagActions(MenuType<?> menuType, int id, Inventory ip,
                                               appeng.parts.automation.IOBusPart host, CallbackInfo ci) {
        AEBaseMenuInvoker self = (AEBaseMenuInvoker) (Object) this;
        Consumer<Integer> listTags = this::sendTagList;
        Consumer<String> setTag = this::setConfigTag;
        self.ae2tagcraft$registerClientAction("ae2tagcraftConfigListTags", Integer.class, listTags);
        self.ae2tagcraft$registerClientAction("ae2tagcraftSetConfigTag", String.class, setTag);
    }

    private void sendTagList(Integer slot) {
        IOBusMenu self = (IOBusMenu) (Object) this;
        IOBusPart bus = self.getHost();
        if (!(self.getPlayer() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        GenericStack stack = bus.getConfig().getStack(slot);
        if (stack == null || !(stack.what() instanceof AEItemKey itemKey)) {
            return;
        }
        ResourceLocation currentTag = TagConfigKeys.tagOf(itemKey);
        AEItemKey base = TagConfigKeys.withoutTag(itemKey);
        List<ResourceLocation> tags;
        if (bus.isUpgradedWith(AEItems.CRAFTING_CARD)) {
            var grid = TagRequestSupport.grid(self);
            tags = grid == null ? List.of()
                    : TagRequestSupport.craftableTags(grid.getCraftingService(), base.getItem());
        } else {
            tags = TagRequestSupport.allTags(base.getItem());
        }
        PacketDistributor.sendToPlayer(serverPlayer, new ConfigTagListPayload(
                slot, currentTag == null ? "" : currentTag.toString(), tags));
    }

    private void setConfigTag(String payload) {
        if (payload == null) {
            return;
        }
        int sep = payload.indexOf('|');
        if (sep < 0) {
            return;
        }
        int slot;
        try {
            slot = Integer.parseInt(payload.substring(0, sep));
        } catch (NumberFormatException e) {
            return;
        }
        IOBusMenu self = (IOBusMenu) (Object) this;
        IOBusPart bus = self.getHost();
        GenericStack stack = bus.getConfig().getStack(slot);
        if (stack == null || !(stack.what() instanceof AEItemKey itemKey)) {
            return;
        }
        String tagPart = payload.substring(sep + 1);
        ResourceLocation tag = tagPart.isEmpty() ? null : ResourceLocation.tryParse(tagPart);
        if (!tagPart.isEmpty() && tag == null) {
            return;
        }
        AEItemKey base = TagConfigKeys.withoutTag(itemKey);
        AEItemKey replacement = TagConfigKeys.withTag(base, tag);
        bus.getConfig().setStack(slot, new GenericStack(replacement, stack.amount()));
        self.broadcastChanges();
    }
}
