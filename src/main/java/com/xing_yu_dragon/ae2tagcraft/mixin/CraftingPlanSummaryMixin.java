package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.menu.me.crafting.CraftingPlanSummary;
import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * 合成计划界面里的「标签键」条目：
 * 可用数量按标签全部成员的库存池汇总（Σ 成员库存），缺失数量保持计划算出来的缺口。
 */
@Mixin(CraftingPlanSummary.class)
public abstract class CraftingPlanSummaryMixin {

    @Inject(method = "fromJob", at = @At("RETURN"), cancellable = true)
    private static void ae2tagcraft$poolAvailableForTagEntries(IGrid grid, IActionSource actionSource,
                                                               ICraftingPlan job,
                                                               CallbackInfoReturnable<CraftingPlanSummary> cir) {
        CraftingPlanSummary summary = cir.getReturnValue();
        boolean hasTag = false;
        for (CraftingPlanSummaryEntry entry : summary.getEntries()) {
            if (entry.getWhat() instanceof AETagKey) {
                hasTag = true;
                break;
            }
        }
        if (!hasTag) {
            return;
        }
        MEStorage storage = grid.getStorageService().getInventory();
        List<CraftingPlanSummaryEntry> entries = new ArrayList<>(summary.getEntries().size());
        for (CraftingPlanSummaryEntry entry : summary.getEntries()) {
            if (entry.getWhat() instanceof AETagKey tagKey && entry.getMissingAmount() > 0L) {
                long available = 0L;
                for (Item item : ItemTagMembers.members(tagKey.tagId())) {
                    AEItemKey key = AEItemKey.of(item);
                    if (key == null) {
                        continue;
                    }
                    long got = storage.extract(key, Long.MAX_VALUE / 4, Actionable.SIMULATE, actionSource);
                    if (got > 0L && available <= Long.MAX_VALUE - got) {
                        available += got;
                    }
                }
                entries.add(new CraftingPlanSummaryEntry(tagKey, entry.getMissingAmount(), available,
                        entry.getCraftAmount()));
            } else {
                entries.add(entry);
            }
        }
        cir.setReturnValue(new CraftingPlanSummary(summary.getUsedBytes(), summary.isSimulation(), entries));
    }
}
