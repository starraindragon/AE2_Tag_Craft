package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.helpers.InterfaceLogic;
import appeng.helpers.MultiCraftingTracker;
import appeng.util.ConfigInventory;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeys;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ME Interface 的标签配置槽：
 * <ul>
 *   <li>标签成员允许进入该配置槽对应的接口库存；</li>
 *   <li>库存按标签所有成员汇总，缺多少就请求标签任意成员；</li>
 *   <li>缺货时优先从网络补货，补不到再交给 MultiCraftingTracker 发起标签请求。</li>
 * </ul>
 */
@Mixin(InterfaceLogic.class)
public abstract class InterfaceLogicMixin {

    @Shadow
    @Final
    private MultiCraftingTracker craftingTracker;

    @Shadow
    @Final
    private GenericStack[] plannedWork;

    @Shadow
    @Final
    private ConfigInventory config;

    @Shadow
    @Final
    private ConfigInventory storage;

    @Shadow
    @Final
    protected IManagedGridNode mainNode;

    @Shadow
    @Final
    protected IActionSource interfaceRequestSource;

    @Shadow
    private boolean handleCrafting(int x, AEKey key, long amount) {
        throw new AssertionError();
    }

    @Inject(method = "isAllowedInStorageSlot", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$allowTagMembers(int slot, AEKey what, CallbackInfoReturnable<Boolean> cir) {
        if (slot < this.config.size()) {
            AEKey configured = this.config.getKey(slot);
            ResourceLocation tag = TagConfigKeys.tagOf(configured);
            if (tag != null && TagConfigKeys.isTagMember(tag, what)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "updatePlan", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$updateTagPlan(int slot, CallbackInfo ci) {
        GenericStack req = this.config.getStack(slot);
        if (req == null) {
            return;
        }
        ResourceLocation tagId = TagConfigKeys.tagOf(req.what());
        if (tagId == null) {
            return;
        }
        long stock = 0L;
        for (int i = 0; i < this.storage.size(); i++) {
            GenericStack stored = this.storage.getStack(i);
            if (stored != null && TagConfigKeys.isTagMember(tagId, stored.what())) {
                stock += stored.amount();
            }
        }
        long missing = req.amount() - stock;
        if (missing > 0L) {
            this.plannedWork[slot] = new GenericStack(TagKeys.of(tagId), missing);
        } else {
            this.plannedWork[slot] = null;
        }
        GenericStack own = this.storage.getStack(slot);
        if (own != null && !TagConfigKeys.isTagMember(tagId, own.what())) {
            this.plannedWork[slot] = new GenericStack(own.what(), -own.amount());
        }
        ci.cancel();
    }

    @Inject(method = "tryUsePlan", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$tryUseTagPlan(int slot, AEKey what, int amount,
                                          CallbackInfoReturnable<Boolean> cir) {
        if (!(what instanceof AETagKey tagKey)) {
            return;
        }
        IGrid grid = this.mainNode.getGrid();
        if (grid == null) {
            cir.setReturnValue(false);
            return;
        }
        if (((MultiCraftingTrackerInvoker) this.craftingTracker).ae2tagcraft$isBusy(slot)) {
            cir.setReturnValue(this.handleCrafting(slot, tagKey, amount));
            return;
        }
        if (amount <= 0) {
            cir.setReturnValue(false);
            return;
        }
        MEStorage networkInv = grid.getStorageService().getInventory();
        IEnergyService energySrc = grid.getEnergyService();
        for (Item item : ItemTagMembers.members(tagKey.tagId())) {
            AEItemKey member = AEItemKey.of(item);
            if (member == null) {
                continue;
            }
            long canInsert = this.storage.insert(slot, member, amount, Actionable.SIMULATE);
            if (canInsert <= 0L) {
                continue;
            }
            long acquired = StorageHelper.poweredExtraction(
                    energySrc, networkInv, member, canInsert, this.interfaceRequestSource);
            if (acquired > 0L) {
                long inserted = this.storage.insert(slot, member, acquired, Actionable.MODULATE);
                if (inserted < acquired) {
                    throw new IllegalStateException("bad attempt at managing inventory. Voided items: " + inserted);
                }
                cir.setReturnValue(true);
                return;
            }
        }
        cir.setReturnValue(this.handleCrafting(slot, tagKey, amount));
    }
}
