package com.xing_yu_dragon.ae2tagcraft.compat.de.mixin;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.config.Settings;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import com.fish_dan_.data_energistics.ae2.sanctum.DataSanctumInterfaceInventory;
import com.fish_dan_.data_energistics.ae2.sanctum.InterfaceStockLogic;
import com.fish_dan_.data_energistics.ae2.sanctum.inventory.MappedInterfaceInventory;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeys;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import com.xing_yu_dragon.ae2tagcraft.mixin.InterfaceLogicInvoker;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Data Sanctum Interface（普通 / Large / Part）的标签库存适配。
 *
 * <p>Data Sanctum Interface 使用自己的 72 槽库存与「固定槽位 + 映射槽位」逻辑，
 * 不经过普通 Interface 的 updatePlan/tryUsePlan。因此这里在它的 updateStorage
 * 入口接管标签配置行：跨物理库存汇总标签成员、把空配置槽位作为溢出、缺货时
 * 先从网络拉取成员，实在没有可拉取的才按标签发起合成。</p>
 */
@Mixin(targets = "com.fish_dan_.data_energistics.ae2.sanctum.InterfaceStockLogic", remap = false)
public abstract class DataSanctumInterfaceStockMixin {

    @Inject(method = "updateStorage", at = @At("HEAD"), cancellable = true, remap = false)
    private void ae2tagcraft$updateTagStock(CallbackInfoReturnable<Boolean> cir) {
        InterfaceStockLogic self = (InterfaceStockLogic) (Object) this;
        DataSanctumInterfaceInventory config = self.slotConfig();
        MappedInterfaceInventory stock = self.mappedStock();

        Set<ResourceLocation> activeTagIds = new LinkedHashSet<>();
        for (int slot = 0; slot < stock.size(); slot++) {
            if (!config.isSlotUnlocked(slot)) {
                continue;
            }
            ResourceLocation tagId = TagConfigKeys.tagOf(config.getKey(slot));
            if (tagId != null) {
                activeTagIds.add(tagId);
            }
        }
        if (activeTagIds.isEmpty()) {
            return;
        }

        IGridNode node = self.getActionableNode();
        if (node == null || !node.isActive() || node.getGrid() == null) {
            cir.setReturnValue(false);
            return;
        }
        IGrid grid = node.getGrid();
        InterfaceLogicInvoker invoker = (InterfaceLogicInvoker) (Object) self;
        boolean changed = false;

        for (int slot = 0; slot < stock.size(); slot++) {
            if (!config.isSlotUnlocked(slot)) {
                continue;
            }
            GenericStack requested = config.getStack(slot);
            GenericStack stored = stock.physicalStack(slot);
            boolean mapped = stock.isMapped(slot);

            if (requested == null) {
                if (stored != null && ae2tagcraft$isMemberOfAny(activeTagIds, stored.what())) {
                    // 标签库存溢出槽：不能让原版逻辑把它当普通库存退回网络。
                    continue;
                }
                if (stored != null) {
                    long returned = stock.networkInsert(stored.what(), stored.amount(), Actionable.MODULATE);
                    if (returned > 0L) {
                        long remaining = stored.amount() - returned;
                        stock.setPhysicalStack(slot, remaining == 0L ? null : new GenericStack(stored.what(), remaining));
                        changed = true;
                    }
                }
                continue;
            }

            ResourceLocation tagId = TagConfigKeys.tagOf(requested.what());
            if (tagId != null) {
                // Data Sanctum 的 unlimited 映射槽会按配置键直接读取网络库存；
                // 标签键没有直接对应的网络库存，保持它的原语义（不做额外聚合）。
                if (mapped) {
                    continue;
                }
                if (stored != null && !TagConfigKeys.isTagMember(tagId, stored.what())) {
                    long returned = stock.networkInsert(stored.what(), stored.amount(), Actionable.MODULATE);
                    if (returned > 0L) {
                        long remaining = stored.amount() - returned;
                        stock.setPhysicalStack(slot, remaining == 0L ? null : new GenericStack(stored.what(), remaining));
                        changed = true;
                    }
                }

                long wanted = requested.amount();
                long present = ae2tagcraft$tagStock(stock, tagId);
                if (present >= wanted) {
                    continue;
                }
                long missing = wanted - present;
                if (ae2tagcraft$pullTagMember(self, stock, config, tagId, missing, slot)) {
                    changed = true;
                } else {
                    changed |= invoker.ae2tagcraft$handleCrafting(slot, TagKeys.of(tagId), missing);
                }
                continue;
            }

            changed |= ae2tagcraft$updateConcreteSlot(self, stock, grid, slot, requested, stored, mapped);
        }

        cir.setReturnValue(changed);
    }

    /**
     * 与 Data Energistics 原版 updateStorage 的普通配置行逻辑一致，只是这里逐 tick
     * 重放它，以便让标签溢出槽跳过「退回网络」的分支。
     */
    @Unique
    private static boolean ae2tagcraft$updateConcreteSlot(
            InterfaceStockLogic self,
            MappedInterfaceInventory stock,
            IGrid grid,
            int slot,
            GenericStack requested,
            GenericStack stored,
            boolean mapped) {
        long wanted = mapped ? 0L : requested.amount();
        boolean matches = stored != null && ae2tagcraft$matches(self, requested.what(), stored.what());
        long surplus = stored == null ? 0L : (matches ? Math.max(0L, stored.amount() - wanted) : stored.amount());
        boolean changed = false;
        if (surplus > 0L) {
            long returned = stock.networkInsert(stored.what(), surplus, Actionable.MODULATE);
            if (returned > 0L) {
                long remaining = stored.amount() - returned;
                stock.setPhysicalStack(slot, remaining == 0L ? null : new GenericStack(stored.what(), remaining));
                changed = true;
            }
        } else if (!mapped) {
            long present = stored == null ? 0L : stored.amount();
            long missing = wanted - present;
            if (missing > 0L) {
                AEKey key = stored == null ? requested.what() : stored.what();
                long acquired = stock.networkExtract(key, missing, Actionable.MODULATE);
                if (acquired == 0L && stored == null && self.getUpgrades().isInstalled(AEItems.FUZZY_CARD)) {
                    for (var candidate : grid.getStorageService().getCachedInventory().findFuzzy(
                            requested.what(), (FuzzyMode) self.getConfigManager().getSetting(Settings.FUZZY_MODE))) {
                        key = candidate.getKey();
                        acquired = stock.networkExtract(key, missing, Actionable.MODULATE);
                        if (acquired > 0L) {
                            break;
                        }
                    }
                }
                if (acquired > 0L) {
                    stock.setPhysicalStack(slot, new GenericStack(key, present + acquired));
                    changed = true;
                } else {
                    changed |= ((InterfaceLogicInvoker) (Object) self)
                            .ae2tagcraft$handleCrafting(slot, requested.what(), missing);
                }
            }
        }
        return changed;
    }

    @Unique
    private static boolean ae2tagcraft$matches(InterfaceStockLogic self, AEKey requested, AEKey stored) {
        return self.getUpgrades().isInstalled(AEItems.FUZZY_CARD) && requested.supportsFuzzyRangeSearch()
                ? requested.fuzzyEquals(stored, (FuzzyMode) self.getConfigManager().getSetting(Settings.FUZZY_MODE))
                : requested.equals(stored);
    }

    @Unique
    private static boolean ae2tagcraft$isMemberOfAny(Set<ResourceLocation> tagIds, AEKey what) {
        for (ResourceLocation tagId : tagIds) {
            if (TagConfigKeys.isTagMember(tagId, what)) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static long ae2tagcraft$tagStock(MappedInterfaceInventory stock, ResourceLocation tagId) {
        long total = 0L;
        for (int i = 0; i < stock.size(); i++) {
            GenericStack stored = stock.physicalStack(i);
            if (stored != null && TagConfigKeys.isTagMember(tagId, stored.what())) {
                total += stored.amount();
            }
        }
        return total;
    }

    /**
     * 优先把标签成员从网络拉进当前标签配置槽或未配置的解锁槽位；没有可插入位置时返回 false。
     * 每次最多拉取一个成员，交给下一 tick 继续处理，避免在单 tick 内阻塞。
     */
    @Unique
    private static boolean ae2tagcraft$pullTagMember(
            InterfaceStockLogic self,
            MappedInterfaceInventory stock,
            DataSanctumInterfaceInventory config,
            ResourceLocation tagId,
            long missing,
            int ownSlot) {
        List<Integer> candidates = new ArrayList<>();
        if (!stock.isMapped(ownSlot)) {
            candidates.add(ownSlot);
        }
        for (int i = 0; i < stock.size(); i++) {
            if (i != ownSlot && config.isSlotUnlocked(i) && config.getKey(i) == null && !stock.isMapped(i)) {
                candidates.add(i);
            }
        }
        for (Item item : ItemTagMembers.members(tagId)) {
            AEItemKey member = AEItemKey.of(item);
            if (member == null) {
                continue;
            }
            for (int target : candidates) {
                long canInsert = stock.insert(target, member, missing, Actionable.SIMULATE);
                if (canInsert <= 0L) {
                    continue;
                }
                long acquired = stock.networkExtract(member, canInsert, Actionable.MODULATE);
                if (acquired <= 0L) {
                    continue;
                }
                GenericStack current = stock.physicalStack(target);
                long existing = current != null && current.what().equals(member) ? current.amount() : 0L;
                stock.setPhysicalStack(target, new GenericStack(member, existing + acquired));
                return true;
            }
        }
        return false;
    }
}
