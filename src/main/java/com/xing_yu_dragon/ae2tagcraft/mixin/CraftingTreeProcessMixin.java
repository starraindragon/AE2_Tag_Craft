package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.IPatternDetails.IInput;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.CraftBranchFailure;
import appeng.crafting.CraftingCalculation;
import appeng.crafting.CraftingTreeNode;
import appeng.crafting.CraftingTreeProcess;
import appeng.crafting.inv.CraftingSimulationState;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.CraftingTreeProcessTagExt;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagAwarePatternDetails;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

/**
 * 合成树里的图案请求：
 * <ul>
 *   <li>标签输入（可接受多个替代输入）在“限量/容器物品”判定里也要把所有可能输入算进去；</li>
 *   <li>标签输出：只有当标签输出 T 的全部成员都属于本次需求集合 S 时才按保底计入模拟，产出记为 S 内的代表物品。</li>
 * </ul>
 */
@Mixin(CraftingTreeProcess.class)
public abstract class CraftingTreeProcessMixin implements CraftingTreeProcessTagExt {

    @Shadow
    @Final
    IPatternDetails details;

    @Shadow
    @Final
    private CraftingCalculation job;

    @Shadow
    @Final
    private Map<CraftingTreeNode, Long> nodes;

    @Shadow
    private boolean containerItems;

    @Shadow
    private boolean limitQty;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2tagcraft$updateLimitQtyForAlternatives(ICraftingService cc, CraftingCalculation job,
                                                           IPatternDetails details, CraftingTreeNode node,
                                                           CallbackInfo ci) {
        for (IInput input : details.getInputs()) {
            GenericStack primary = input.getPossibleInputs()[0];
            for (GenericStack possible : input.getPossibleInputs()) {
                for (GenericStack output : details.getOutputs()) {
                    if (output == null) {
                        continue;
                    }
                    if (output.what().matches(possible)
                            || (output.what() instanceof AETagKey tagKey
                            && possible.what() instanceof AEItemKey itemKey
                            && ItemTagMembers.members(tagKey.tagId()).contains(itemKey.getItem()))) {
                        this.limitQty = true;
                    }
                }
            }
            if (input.getRemainingKey(primary.what()) != null) {
                this.limitQty = true;
                this.containerItems = true;
            }
        }
    }

    @Override
    public void ae2tagcraft$request(CraftingSimulationState inv, long times, List<AEKey> demandKeys)
            throws CraftBranchFailure, InterruptedException {
        CraftingTreeProcess self = (CraftingTreeProcess) (Object) this;
        if (!(this.details instanceof TagAwarePatternDetails tagged) || !tagged.ae2tagcraft$hasTagOutputs()) {
            ((CraftingTreeProcessAccessor) self).ae2tagcraft$request(inv, times);
            return;
        }
        ((CraftingCalculationInvoker) this.job).ae2tagcraft$handlePausing();
        KeyCounter container = this.containerItems ? new KeyCounter() : null;
        for (Map.Entry<CraftingTreeNode, Long> entry : this.nodes.entrySet()) {
            ((CraftingTreeNodeInvoker) entry.getKey()).ae2tagcraft$request(inv, entry.getValue() * times, container);
        }
        if (container != null) {
            for (it.unimi.dsi.fastutil.objects.Object2LongMap.Entry<AEKey> stack : container) {
                inv.insert(stack.getKey(), stack.getLongValue(), Actionable.MODULATE);
                inv.addStackBytes(stack.getKey(), stack.getLongValue(), 1L);
            }
        }
        for (GenericStack out : this.details.getOutputs()) {
            if (out == null) {
                continue;
            }
            GenericStack resolved = tagged.ae2tagcraft$resolveOutput(out, demandKeys);
            if (resolved != null) {
                inv.insert(resolved.what(), resolved.amount() * times, Actionable.MODULATE);
            }
        }
        inv.addCrafting(this.details, times);
        inv.addBytes((double) times);
    }
}
