package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.implementations.IOBusMenu;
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

/** Export Bus 配置槽的标签选择：中键点击槽位 -> 服务端返回可选标签 -> 客户端选择。 */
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
        if (!(self.getHost() instanceof appeng.parts.automation.ExportBusPart exportBus)) {
            return;
        }
        if (!(self.getPlayer() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        GenericStack stack = exportBus.getConfig().getStack(slot);
        if (stack == null || !(stack.what() instanceof AEItemKey itemKey)) {
            return;
        }
        ResourceLocation currentTag = TagConfigKeys.tagOf(itemKey);
        AEItemKey base = TagConfigKeys.withoutTag(itemKey);
        List<ResourceLocation> tags = List.of();
        var grid = TagRequestSupport.grid(self);
        if (grid != null) {
            tags = TagRequestSupport.producibleTags(grid.getCraftingService(), base.getItem());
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
        if (!(self.getHost() instanceof appeng.parts.automation.ExportBusPart exportBus)) {
            return;
        }
        GenericStack stack = exportBus.getConfig().getStack(slot);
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
        exportBus.getConfig().setStack(slot, new GenericStack(replacement, stack.amount()));
        self.broadcastChanges();
    }
}
