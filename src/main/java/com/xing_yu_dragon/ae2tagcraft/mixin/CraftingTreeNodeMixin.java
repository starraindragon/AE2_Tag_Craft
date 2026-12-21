package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.IPatternDetails.IInput;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.CraftBranchFailure;
import appeng.crafting.CraftingCalculation;
import appeng.crafting.CraftingTreeNode;
import appeng.crafting.CraftingTreeProcess;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.execution.InputTemplate;
import appeng.crafting.inv.ChildCraftingSimulationState;
import appeng.crafting.inv.CraftingSimulationState;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.CraftingTreeProcessTagExt;
import com.xing_yu_dragon.ae2tagcraft.ae2.PlanFinalProducers;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedPatternDetails;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * 合成计算对「标签输入」的支持：
 *
 * <p>AE2 原版里一个合成树节点只按 {@code possibleInputs[0]} 的物品去找上游样板，
 * 标签输入（可接受多个替代物品）因此只认第一个成员：缺料时只会找“第一个成员”的合成路径，
 * 合成产出也只会从第一个成员里扣。
 *
 * <p>这里把节点的可接受输入集合 S 当作一个整体：
 * <ul>
 *   <li>找上游样板时遍历 S 的全部成员（去重）；</li>
 *   <li>缺料合成时按 S 内所有成员统计图案产出、并从 S 内任意成员扣回产物；</li>
 *   <li>递归检测也按 S 判定。</li>
 * </ul>
 */
@Mixin(CraftingTreeNode.class)
public abstract class CraftingTreeNodeMixin {

    @Shadow
    @Nullable
    IInput parentInput;

    @Shadow
    private CraftingCalculation job;

    @Shadow
    private CraftingTreeProcess parent;

    @Shadow
    private Level level;

    @Shadow
    private AEKey what;

    @Shadow
    private long amount;

    @Shadow
    private ArrayList<CraftingTreeProcess> nodes;

    @Shadow
    private boolean canEmit;

    /** 该节点可接受的物品集合 S：根节点是具体物品（或标签=全部成员），标签输入是标签全部成员。 */
    @Unique
    private List<AEKey> ae2tagcraft$acceptableKeys() {
        if (this.parentInput == null) {
            if (this.what instanceof AETagKey tagKey) {
                List<AEKey> members = new ArrayList<>();
                for (Item item : ItemTagMembers.members(tagKey.tagId())) {
                    AEItemKey key = AEItemKey.of(item);
                    if (key != null && !members.contains(key)) {
                        members.add(key);
                    }
                }
                if (!members.isEmpty()) {
                    return members;
                }
            }
            return List.of(this.what);
        }
        List<AEKey> keys = new ArrayList<>();
        keys.add(this.what);
        for (GenericStack stack : this.parentInput.getPossibleInputs()) {
            if (!keys.contains(stack.what())) {
                keys.add(stack.what());
            }
        }
        return keys;
    }

    @Unique
    private void ae2tagcraft$buildChildren() {
        if (this.canEmit) {
            throw new IllegalStateException("Internal AE2 error: this node is emitable, it shouldn't use patterns!");
        }
        if (this.nodes != null) {
            return;
        }
        this.nodes = new ArrayList<>();
        IGridNode gridNode = ((CraftingCalculationAccessor) (Object) this.job)
                .ae2tagcraft$getSimRequester().getGridNode();
        if (gridNode == null) {
            return;
        }
        ICraftingService craftingService = gridNode.getGrid().getCraftingService();
        List<IPatternDetails> patterns = new ArrayList<>();
        Set<IPatternDetails> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (AEKey key : this.ae2tagcraft$acceptableKeys()) {
            for (IPatternDetails details : craftingService.getCraftingFor(key)) {
                if (seen.add(details)) {
                    patterns.add(details);
                }
            }
        }
        for (IPatternDetails details : patterns) {
            if (this.parent == null
                    || ((CraftingTreeProcessAccessor) this.parent).ae2tagcraft$notRecursive(details)) {
                this.nodes.add(new CraftingTreeProcess(craftingService, this.job, details,
                        (CraftingTreeNode) (Object) this));
            }
        }
    }

    @Inject(method = "buildChildPatterns", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$buildChildPatterns(CallbackInfo ci) {
        this.ae2tagcraft$buildChildren();
        ci.cancel();
    }

    @Inject(method = "notRecursive", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$notRecursive(IPatternDetails details, CallbackInfoReturnable<Boolean> cir) {
        List<AEKey> keys = this.ae2tagcraft$acceptableKeys();
        for (GenericStack output : details.getOutputs()) {
            if (output == null) {
                continue;
            }
            if (output.what() instanceof AETagKey tagKey) {
                List<Item> members = ItemTagMembers.members(tagKey.tagId());
                if (members.isEmpty()) {
                    continue;
                }
                boolean allMembersAccepted = true;
                for (Item item : members) {
                    AEItemKey memberKey = AEItemKey.of(item);
                    if (memberKey == null || !keys.contains(memberKey)) {
                        allMembersAccepted = false;
                        break;
                    }
                }
                if (allMembersAccepted) {
                    cir.setReturnValue(false);
                    return;
                }
            } else {
                for (AEKey key : keys) {
                    if (key.matches(output)) {
                        cir.setReturnValue(false);
                        return;
                    }
                }
            }
        }
        for (IInput input : details.getInputs()) {
            for (GenericStack possible : input.getPossibleInputs()) {
                for (AEKey key : keys) {
                    if (key.matches(possible)) {
                        cir.setReturnValue(false);
                        return;
                    }
                }
            }
        }
        if (this.parent == null) {
            cir.setReturnValue(true);
            return;
        }
        cir.setReturnValue(((CraftingTreeProcessAccessor) this.parent).ae2tagcraft$notRecursive(details));
    }

    /** 单个图案能给集合 S 贡献多少“有效产出”（标签输出只有全部成员属于 S 时才计入）。 */
    @Unique
    private static long ae2tagcraft$outputCount(CraftingTreeProcess process, List<AEKey> keys) {
        IPatternDetails details = ((CraftingTreeProcessAccessor) process).ae2tagcraft$getDetails();
        long total = 0L;
        for (GenericStack output : details.getOutputs()) {
            if (output == null) {
                continue;
            }
            if (output.what() instanceof AETagKey tagKey) {
                List<Item> members = ItemTagMembers.members(tagKey.tagId());
                if (members.isEmpty()) {
                    continue;
                }
                boolean allMembersAccepted = true;
                for (Item item : members) {
                    AEItemKey memberKey = AEItemKey.of(item);
                    if (memberKey == null || !keys.contains(memberKey)) {
                        allMembersAccepted = false;
                        break;
                    }
                }
                if (allMembersAccepted) {
                    total += output.amount();
                }
            } else {
                for (AEKey key : keys) {
                    if (key.matches(output)) {
                        total += output.amount();
                        break;
                    }
                }
            }
        }
        return total;
    }

    /** 图案是否存在保底产出（具体产出匹配需求，或标签输出全部成员都属于需求集合）。 */
    @Unique
    private static boolean ae2tagcraft$hasGuaranteedOutput(CraftingTreeProcess process, List<AEKey> keys) {
        IPatternDetails details = ((CraftingTreeProcessAccessor) process).ae2tagcraft$getDetails();
        for (GenericStack output : details.getOutputs()) {
            if (output == null) {
                continue;
            }
            if (output.what() instanceof AETagKey tagKey) {
                List<Item> members = ItemTagMembers.members(tagKey.tagId());
                if (members.isEmpty()) {
                    continue;
                }
                boolean all = true;
                for (Item item : members) {
                    AEItemKey memberKey = AEItemKey.of(item);
                    if (memberKey == null || !keys.contains(memberKey)) {
                        all = false;
                        break;
                    }
                }
                if (all) {
                    return true;
                }
            } else {
                for (AEKey key : keys) {
                    if (key.matches(output)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 从模拟库存里按集合 S 汇总提取，最多取 max 个。 */
    @Unique
    private static long ae2tagcraft$extractAny(CraftingSimulationState inv, List<AEKey> keys, long max) {
        long remaining = max;
        for (AEKey key : keys) {
            if (remaining <= 0L) {
                break;
            }
            long available = inv.extract(key, remaining, Actionable.SIMULATE);
            if (available > 0L) {
                long taken = inv.extract(key, Math.min(available, remaining), Actionable.MODULATE);
                remaining -= taken;
            }
        }
        return max - remaining;
    }

    @Unique
    private void ae2tagcraft$addContainer(AEKey template, long multiplier, @Nullable KeyCounter outputList) {
        if (outputList != null && this.parentInput != null) {
            AEKey containerItem = this.parentInput.getRemainingKey(template);
            if (containerItem != null) {
                outputList.add(containerItem, multiplier);
            }
        }
    }

    @Inject(method = "request", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$request(CraftingSimulationState inv, long requestedAmount,
                                     @Nullable KeyCounter containerItems, CallbackInfo ci)
            throws CraftBranchFailure, InterruptedException {
        try {
            CraftingCalculation calculation = this.job;
            CraftingCalculationInvoker calc = (CraftingCalculationInvoker) calculation;
            calc.ae2tagcraft$handlePausing();
            inv.addStackBytes(this.what, this.amount, requestedAmount);

            if (this.parentInput == null && this.what instanceof AETagKey rootTag) {
                // 和原版忽略请求产物本身一样：直接请求标签时也要忽略标签成员在库存中的现有数量，
                // 否则计划只会把“从库存拿一个成员”当作已满足（没有合成任务，最终产出也无人交付）。
                for (Item item : ItemTagMembers.members(rootTag.tagId())) {
                    AEItemKey memberKey = AEItemKey.of(item);
                    if (memberKey != null) {
                        inv.ignore(memberKey);
                    }
                }
            }

            List<InputTemplate> templates = new ArrayList<>();
            if (this.parentInput == null) {
                templates.add(new InputTemplate(this.what, 1L));
                if (this.what instanceof AETagKey tagKey) {
                    // 直接请求标签：可从库存任意成员里取
                    templates.clear();
                    for (Item item : ItemTagMembers.members(tagKey.tagId())) {
                        AEItemKey key = AEItemKey.of(item);
                        if (key != null) {
                            templates.add(new InputTemplate(key, 1L));
                        }
                    }
                }
            } else {
                for (InputTemplate template : CraftingCpuHelper.getValidItemTemplates(
                        inv, this.parentInput, this.level)) {
                    templates.add(template);
                }
            }

            for (InputTemplate template : templates) {
                long extracted = CraftingCpuHelper.extractTemplates(inv, template, requestedAmount);
                if (extracted > 0L) {
                    requestedAmount -= extracted;
                    this.ae2tagcraft$addContainer(template.key(), extracted, containerItems);
                    if (requestedAmount == 0L) {
                        return;
                    }
                }
            }

            this.ae2tagcraft$addContainer(this.what, requestedAmount, containerItems);
            if (this.canEmit) {
                inv.emitItems(this.what, this.amount * requestedAmount);
                return;
            }

            this.ae2tagcraft$buildChildren();
            long totalRequestedItems = requestedAmount * this.amount;
            List<AEKey> keys = this.ae2tagcraft$acceptableKeys();

            if (this.nodes.size() == 1) {
                CraftingTreeProcess pro = this.nodes.get(0);
                CraftingTreeProcessAccessor acc = (CraftingTreeProcessAccessor) pro;
                long craftedPerPattern = ae2tagcraft$outputCount(pro, keys);
                while (acc.ae2tagcraft$isPossible() && totalRequestedItems > 0L && craftedPerPattern > 0L) {
                    long times;
                    if (acc.ae2tagcraft$limitsQuantity()) {
                        times = 1L;
                    } else {
                        times = (totalRequestedItems + craftedPerPattern - 1L) / craftedPerPattern;
                    }
                    if (this.parentInput == null) {
                        PlanFinalProducers.addFinalProducer(calculation, acc.ae2tagcraft$getDetails());
                    }
                    ((CraftingTreeProcessTagExt) pro).ae2tagcraft$request(inv, times, keys);
                    long available = ae2tagcraft$extractAny(inv, keys, totalRequestedItems);
                    if (available == 0L) {
                        throw new UnsupportedOperationException(
                                "Unexpected error in the crafting calculation: can't find created items. "
                                        + "Remaining request: " + totalRequestedItems + " of " + requestedAmount
                                        + "*" + this.amount + ", tried crafting " + times + " times."
                                        + " Pattern outputs: " + acc.ae2tagcraft$getDetails().getOutputs());
                    }
                    totalRequestedItems -= available;
                    if (totalRequestedItems <= 0L) {
                        return;
                    }
                }
            } else if (this.nodes.size() > 1) {
                // 优先使用「保底」路径（具体产出 / 标签输出完全落在需求集合内），
                // 只有在保底路径不足时才用乐观（部分重叠）的标签输出图案，重规划时更容易收敛
                List<CraftingTreeProcess> ordered = new java.util.ArrayList<>(this.nodes);
                ordered.sort((a, b) -> Boolean.compare(
                        !ae2tagcraft$hasGuaranteedOutput(a, keys),
                        !ae2tagcraft$hasGuaranteedOutput(b, keys)));
                for (CraftingTreeProcess pro : ordered) {
                    CraftingTreeProcessAccessor acc = (CraftingTreeProcessAccessor) pro;
                    if (ae2tagcraft$outputCount(pro, keys) <= 0L) {
                        acc.ae2tagcraft$setPossible(false);
                        continue;
                    }
                    try {
                        while (acc.ae2tagcraft$isPossible() && totalRequestedItems > 0L) {
                            ChildCraftingSimulationState child = new ChildCraftingSimulationState(inv);
                            if (this.parentInput == null) {
                                PlanFinalProducers.addFinalProducer(calculation, acc.ae2tagcraft$getDetails());
                            }
                            ((CraftingTreeProcessTagExt) pro).ae2tagcraft$request(child, 1L, keys);
                            long available = ae2tagcraft$extractAny(child, keys, totalRequestedItems);
                            if (available != 0L) {
                                child.applyDiff(inv);
                                totalRequestedItems -= available;
                                if (totalRequestedItems <= 0L) {
                                    return;
                                }
                            } else {
                                acc.ae2tagcraft$setPossible(false);
                            }
                        }
                    } catch (CraftBranchFailure failure) {
                        // 保持该图案可用：第一次（非模拟）尝试失败后，模拟重试还要靠它继续向下展开，
                        // 才能把缺料追溯到更上游（例如原木），而不是停在当前中间产物上
                        acc.ae2tagcraft$setPossible(true);
                    }
                }
            }

            // 标签输入：缺料记到「标签键」名下，计划界面就能显示标签池的缺口
            ResourceLocation tagId = TaggedPatternDetails.tagOfInput(this.parentInput);
            AEKey missingKey = this.what;
            if (tagId != null) {
                missingKey = TagKeys.of(tagId);
            }

            if (calculation.isSimulation()) {
                calc.ae2tagcraft$addMissing(missingKey, totalRequestedItems);
            } else {
                throw new CraftBranchFailure(missingKey, totalRequestedItems);
            }
        } finally {
            ci.cancel();
        }
    }
}
