package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.behaviors.StackExportStrategy;
import appeng.api.behaviors.StackTransferContext;
import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.config.SchedulingMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.core.definitions.AEItems;
import appeng.parts.automation.ExportBusPart;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeys;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Export Bus 的标签配置槽：
 * <ul>
 *   <li>正常导出时从标签成员里任取可用成员；</li>
 *   <li>没有可用成员（或 CRAFT_ONLY）且装了合成卡时，向网络请求标签任意成员；</li>
 *   <li>标签成员作为合成产物回来时，继续走原版的 insertCraftedItems 推入目标。</li>
 * </ul>
 */
@Mixin(ExportBusPart.class)
public abstract class ExportBusPartMixin {

    @Shadow
    private boolean craftOnly() {
        throw new AssertionError();
    }

    @Shadow
    private boolean isCraftingEnabled() {
        throw new AssertionError();
    }

    @Shadow
    private StackExportStrategy getExportStrategy() {
        throw new AssertionError();
    }

    @Shadow
    private StackTransferContext createTransferContext(IStorageService storageService, IEnergyService energyService) {
        throw new AssertionError();
    }

    @Shadow
    private int getStartingSlot(SchedulingMode schedulingMode, int x) {
        throw new AssertionError();
    }

    @Shadow
    protected void updateSchedulingMode(SchedulingMode schedulingMode, int x) {
        throw new AssertionError();
    }

    @Shadow
    private void attemptCrafting(StackTransferContext context, ICraftingService cg, int slotToExport, AEKey what) {
        throw new AssertionError();
    }

    @Shadow
    protected boolean requestCrafting(ICraftingService cg, int configSlot, AEKey what, long amount) {
        throw new AssertionError();
    }

    @Inject(method = "doBusWork", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$doBusWorkWithTags(IGrid grid, CallbackInfoReturnable<Boolean> cir) {
        ExportBusPart self = (ExportBusPart) (Object) this;
        // AE2 Tag Craft 的标签导出只面向 AE2 原版 ExportBusPart；
        // AdvancedAE 的 ME输入输出总线 / ME高级IO总线 / ME库存输出总线明确不做兼容。
        if (self.getClass().getName().startsWith("net.pedroksl.advanced_ae.")) {
            return;
        }
        boolean hasTagConfig = false;
        int slots = ((IOBusPartInvoker) (Object) this).ae2tagcraft$availableSlots();
        for (int i = 0; i < slots; i++) {
            if (TagConfigKeys.tagOf(self.getConfig().getKey(i)) != null) {
                hasTagConfig = true;
                break;
            }
        }
        if (!hasTagConfig) {
            return;
        }

        IStorageService storageService = grid.getStorageService();
        ICraftingService cg = grid.getCraftingService();
        FuzzyMode fzMode = self.getConfigManager().getSetting(appeng.api.config.Settings.FUZZY_MODE);
        SchedulingMode schedulingMode = self.getConfigManager().getSetting(appeng.api.config.Settings.SCHEDULING_MODE);
        StackTransferContext context = this.createTransferContext(storageService, grid.getEnergyService());
        int x = 0;

        for (x = 0; x < slots && context.hasOperationsLeft(); x++) {
            int slotToExport = this.getStartingSlot(schedulingMode, x);
            AEKey what = self.getConfig().getKey(slotToExport);
            if (what == null) {
                continue;
            }
            ResourceLocation tagId = TagConfigKeys.tagOf(what);
            if (tagId != null) {
                this.ae2tagcraft$workTagSlot(context, cg, slotToExport, tagId);
                continue;
            }

            if (this.craftOnly()) {
                this.attemptCrafting(context, cg, slotToExport, what);
            } else {
                int before = context.getOperationsRemaining();
                if (self.isUpgradedWith(AEItems.FUZZY_CARD)) {
                    for (var entry : storageService.getCachedInventory().findFuzzy(what, fzMode)) {
                        AEKey fuzzyWhat = entry.getKey();
                        int transferFactor = fuzzyWhat.getAmountPerOperation();
                        long amount = (long) context.getOperationsRemaining() * (long) transferFactor;
                        amount = this.getExportStrategy().transfer(context, fuzzyWhat, amount);
                        context.reduceOperationsRemaining(Math.max(1L, amount / (long) transferFactor));
                        if (!context.hasOperationsLeft()) {
                            break;
                        }
                    }
                } else {
                    int transferFactor = what.getAmountPerOperation();
                    long amount = (long) context.getOperationsRemaining() * (long) transferFactor;
                    amount = this.getExportStrategy().transfer(context, what, amount);
                    if (amount > 0L) {
                        context.reduceOperationsRemaining(Math.max(1L, amount / (long) transferFactor));
                    }
                }
                if (before == context.getOperationsRemaining() && this.isCraftingEnabled()) {
                    this.attemptCrafting(context, cg, slotToExport, what);
                }
            }
        }

        if (context.hasDoneWork()) {
            this.updateSchedulingMode(schedulingMode, x);
        }
        cir.setReturnValue(context.hasDoneWork());
    }

    private void ae2tagcraft$workTagSlot(StackTransferContext context, ICraftingService cg,
                                        int slotToExport, ResourceLocation tagId) {
        if (this.craftOnly()) {
            if (this.ae2tagcraft$canPushAnyMember(context, tagId)) {
                this.requestCrafting(cg, slotToExport, TagKeys.of(tagId), 1L);
            }
            return;
        }
        boolean exported = false;
        for (Item item : ItemTagMembers.members(tagId)) {
            AEItemKey member = AEItemKey.of(item);
            if (member == null) {
                continue;
            }
            int transferFactor = member.getAmountPerOperation();
            long amount = (long) context.getOperationsRemaining() * (long) transferFactor;
            long moved = this.getExportStrategy().transfer(context, member, amount);
            if (moved > 0L) {
                context.reduceOperationsRemaining(Math.max(1L, moved / (long) transferFactor));
                exported = true;
                if (!context.hasOperationsLeft()) {
                    break;
                }
            }
        }
        if (!exported && this.isCraftingEnabled() && this.ae2tagcraft$canPushAnyMember(context, tagId)) {
            this.requestCrafting(cg, slotToExport, TagKeys.of(tagId), 1L);
        }
    }

    private boolean ae2tagcraft$canPushAnyMember(StackTransferContext context, ResourceLocation tagId) {
        long max = Math.max(1L, context.getOperationsRemaining());
        for (Item item : ItemTagMembers.members(tagId)) {
            AEItemKey member = AEItemKey.of(item);
            if (member != null && this.getExportStrategy().push(member, max, Actionable.SIMULATE) > 0L) {
                return true;
            }
        }
        return false;
    }
}
