package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.ISubMenuHost;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagAwarePatternDetails;
import com.xing_yu_dragon.ae2tagcraft.compat.de_support.DataEnergisticsCompat;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import com.xing_yu_dragon.ae2tagcraft.net.TagListPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * 「合成数量」界面：提供两个客户端动作
 * <ul>
 *   <li>ae2tagcraftListTags：计算当前请求物品可转换、且网络内有样板能直接产出该标签的标签列表并发回客户端；</li>
 *   <li>ae2tagcraftConvertToTag：把请求目标转换为标签并重新打开数量界面。</li>
 * </ul>
 */
@Mixin(CraftAmountMenu.class)
public abstract class CraftAmountMenuMixin {

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lappeng/api/storage/ISubMenuHost;)V",
            at = @At("RETURN"))
    private void ae2tagcraft$registerActions(int id, Inventory playerInventory, ISubMenuHost host, CallbackInfo ci) {
        ((AEBaseMenuInvoker) (Object) this).ae2tagcraft$registerClientActionNoArg(
                "ae2tagcraftListTags", this::ae2tagcraft$sendTagList);
        Consumer<String> convert = this::ae2tagcraft$convertToTag;
        ((AEBaseMenuInvoker) (Object) this).ae2tagcraft$registerClientAction(
                "ae2tagcraftConvertToTag", String.class, convert);
    }

    private void ae2tagcraft$sendTagList() {
        CraftAmountMenu self = (CraftAmountMenu) (Object) this;
        Player player = self.getPlayer();
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        List<ResourceLocation> result = new ArrayList<>();
        GenericStack what = self.getWhatToCraft();
        if (what != null) {
            List<ResourceLocation> candidates;
            if (what.what() instanceof AEItemKey itemKey) {
                candidates = ItemTagMembers.tagsContaining(itemKey.getItem());
            } else if (what.what() instanceof AETagKey tagKey) {
                candidates = List.of(tagKey.tagId());
            } else {
                candidates = List.of();
            }
            IGrid grid = ae2tagcraft$grid(self, serverPlayer);
            if (grid != null) {
                ICraftingService craftingService = grid.getCraftingService();
                for (ResourceLocation tagId : candidates) {
                    if (ae2tagcraft$isProducible(craftingService, tagId)) {
                        result.add(tagId);
                    }
                }
            }
        }
        PacketDistributor.sendToPlayer(serverPlayer, new TagListPayload(List.copyOf(result)));
    }

    /**
     * 「仅合成缺少数量」在标签请求下按标签成员池汇总库存再扣减
     * （原版只会按标签键本身查库存，结果永远是 0）。
     */
    @Inject(method = "confirm", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$confirmWithTagPool(int amount, boolean craftMissingAmount, boolean autoStart,
                                               CallbackInfo ci) {
        CraftAmountMenu self = (CraftAmountMenu) (Object) this;
        if (self.isClientSide()) {
            return;
        }
        GenericStack what = self.getWhatToCraft();
        if (!craftMissingAmount || what == null || !(what.what() instanceof AETagKey tagKey)) {
            return;
        }
        ci.cancel();
        Player player = self.getPlayer();
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        IGrid grid = ae2tagcraft$grid(self, serverPlayer);
        if (grid != null) {
            var cached = grid.getStorageService().getCachedInventory();
            long existing = 0L;
            for (Item item : ItemTagMembers.members(tagKey.tagId())) {
                AEItemKey key = AEItemKey.of(item);
                if (key != null) {
                    existing += cached.get(key);
                }
            }
            existing = Math.min(existing, Integer.MAX_VALUE);
            if (existing > (long) amount) {
                amount = 0;
            } else {
                amount = (int) ((long) amount - existing);
            }
        }
        MenuHostLocator locator = self.getLocator();
        if (locator == null) {
            return;
        }
        if (amount > 0) {
            MenuOpener.open(CraftConfirmMenu.TYPE, player, locator);
            if (player.containerMenu instanceof CraftConfirmMenu ccc) {
                ccc.setAutoStart(autoStart);
                DataEnergisticsCompat.copyQuantityMode(self, ccc);
                ccc.planJob(what.what(), amount, CalculationStrategy.REPORT_MISSING_ITEMS);
                self.broadcastChanges();
            }
        } else {
            self.getHost().returnToMainMenu(player, self);
        }
    }

    /** 网络内是否存在「直接产出标签」的样板，且其标签成员 ⊆ 目标标签成员（保守可满足）。 */
    private static boolean ae2tagcraft$isProducible(ICraftingService craftingService, ResourceLocation tagId) {
        Collection<Item> targetMembers = ItemTagMembers.members(tagId);
        if (targetMembers.isEmpty()) {
            return false;
        }
        for (Item item : targetMembers) {
            AEItemKey key = AEItemKey.of(item);
            if (key == null) {
                continue;
            }
            for (IPatternDetails details : craftingService.getCraftingFor(key)) {
                if (!(details instanceof TagAwarePatternDetails tagged) || !tagged.ae2tagcraft$hasTagOutputs()) {
                    continue;
                }
                for (GenericStack out : details.getOutputs()) {
                    if (out != null && out.what() instanceof AETagKey outTag) {
                        Collection<Item> outMembers = ItemTagMembers.members(outTag.tagId());
                        if (!outMembers.isEmpty() && targetMembers.containsAll(outMembers)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static IGrid ae2tagcraft$grid(CraftAmountMenu self, ServerPlayer player) {
        MenuHostLocator locator = self.getLocator();
        if (locator != null) {
            IActionHost host = locator.locate(player, IActionHost.class);
            if (host != null && host.getActionableNode() != null) {
                return host.getActionableNode().getGrid();
            }
        }
        IActionHost host = ((AEBaseMenuInvoker) (Object) self).ae2tagcraft$getActionHost();
        return host != null && host.getActionableNode() != null ? host.getActionableNode().getGrid() : null;
    }

    private void ae2tagcraft$convertToTag(String payload) {
        CraftAmountMenu self = (CraftAmountMenu) (Object) this;
        Player player = self.getPlayer();
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        int sep = payload == null ? -1 : payload.lastIndexOf('|');
        if (sep <= 0) {
            return;
        }
        ResourceLocation tagId = ResourceLocation.tryParse(payload.substring(0, sep));
        if (tagId == null) {
            return;
        }
        int amount;
        try {
            amount = Integer.parseInt(payload.substring(sep + 1));
        } catch (NumberFormatException e) {
            amount = 1;
        }
        if (amount <= 0) {
            amount = 1;
        }
        // 服务端再确认一次：该标签确实能被网络中的标签产出样板直接产出
        IGrid grid = ae2tagcraft$grid(self, serverPlayer);
        if (grid == null || !ae2tagcraft$isProducible(grid.getCraftingService(), tagId)) {
            serverPlayer.displayClientMessage(Component.translatable("ae2_tagcraft.message.no_producible_tag"), true);
            return;
        }
        MenuHostLocator locator = self.getLocator();
        if (locator == null) {
            return;
        }
        int initialAmount = amount;
        MenuOpener.open(CraftAmountMenu.TYPE, serverPlayer, locator);
        if (serverPlayer.containerMenu instanceof CraftAmountMenu opened) {
            ((CraftAmountMenuInvoker) opened).ae2tagcraft$setWhatToCraft(TagKeys.of(tagId), initialAmount);
            opened.broadcastChanges();
        }
    }
}
