package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.execution.ExecutingCraftingJob;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;
import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagAwarePatternDetails;
import com.xing_yu_dragon.ae2tagcraft.compat.de_support.DataEnergisticsCompat;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

/**
 * 合成 CPU：
 * <ul>
 *   <li>等待中的「标签产出」接受该标签的任意成员，机器返回哪个成员都算完成等待；</li>
 *   <li>乐观计划在标签输出成员不满足后续需求时会卡住：检测停滞后，把 CPU 库存退回网络，
 *       对剩余目标重新计算计划并替换当前任务（补缺重规划）。</li>
 * </ul>
 */
@Mixin(CraftingCpuLogic.class)
public abstract class CraftingCpuLogicMixin {

    @Shadow
    @Final
    CraftingCPUCluster cluster;

    @Shadow
    private ExecutingCraftingJob job;

    @Shadow
    @Final
    private ListCraftingInventory inventory;

    @Unique
    private long ae2tagcraft$stallTicks;

    @Unique
    private int ae2tagcraft$replanAttempts;

    @Unique
    private boolean ae2tagcraft$tagOutputUsed;

    @Unique
    private Future<ICraftingPlan> ae2tagcraft$pendingPlan;

    @Unique
    private ExecutingCraftingJob ae2tagcraft$trackedJob;

    @Unique
    private ExecutingCraftingJob ae2tagcraft$jobBeforeSubmit;

    @Inject(method = "tickCraftingLogic", at = @At("HEAD"))
    private void ae2tagcraft$tickReplan(IEnergyService eg, CraftingService cc, CallbackInfo ci) {
        if (this.job == null) {
            this.ae2tagcraft$trackedJob = null;
            this.ae2tagcraft$stallTicks = 0L;
            this.ae2tagcraft$replanAttempts = 0;
            this.ae2tagcraft$tagOutputUsed = false;
            if (this.ae2tagcraft$pendingPlan != null) {
                this.ae2tagcraft$pendingPlan.cancel(false);
                this.ae2tagcraft$pendingPlan = null;
            }
            return;
        }
        this.ae2tagcraft$ensureTrackedJob();
        if (this.ae2tagcraft$pendingPlan != null) {
            this.ae2tagcraft$applyPendingPlan();
        }
    }

    @Inject(method = "trySubmitJob", at = @At("HEAD"))
    private void ae2tagcraft$rememberSubmitJob(IGrid grid, ICraftingPlan plan, IActionSource src,
                                               ICraftingRequester requester,
                                               CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        this.ae2tagcraft$jobBeforeSubmit = this.job;
    }

    @Inject(method = "trySubmitJob", at = @At("RETURN"))
    private void ae2tagcraft$initAfterSubmit(IGrid grid, ICraftingPlan plan, IActionSource src,
                                             ICraftingRequester requester,
                                             CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        if (this.job != null && this.job != this.ae2tagcraft$jobBeforeSubmit) {
            this.ae2tagcraft$trackedJob = this.job;
            this.ae2tagcraft$tagOutputUsed = false;
            this.ae2tagcraft$replanAttempts = 0;
            this.ae2tagcraft$stallTicks = 0L;
            if (this.ae2tagcraft$pendingPlan != null) {
                this.ae2tagcraft$pendingPlan.cancel(false);
                this.ae2tagcraft$pendingPlan = null;
            }
        }
        this.ae2tagcraft$jobBeforeSubmit = null;
    }

    /** 检测到新的 CPU 任务时重置标签任务状态（重规划替换任务时会手动同步，不重置）。 */
    @Unique
    private void ae2tagcraft$ensureTrackedJob() {
        if (this.job == this.ae2tagcraft$trackedJob) {
            return;
        }
        this.ae2tagcraft$trackedJob = this.job;
        if (this.job != null) {
            this.ae2tagcraft$tagOutputUsed = false;
            this.ae2tagcraft$replanAttempts = 0;
            this.ae2tagcraft$stallTicks = 0L;
        }
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"))
    private void ae2tagcraft$writeTagState(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        data.putBoolean("ae2_tagcraft:tag_output_used", this.ae2tagcraft$tagOutputUsed);
        data.putInt("ae2_tagcraft:replan_attempts", this.ae2tagcraft$replanAttempts);
        data.putLong("ae2_tagcraft:stall_ticks", this.ae2tagcraft$stallTicks);
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"))
    private void ae2tagcraft$readTagState(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        if (this.job == null) {
            this.ae2tagcraft$trackedJob = null;
            this.ae2tagcraft$tagOutputUsed = false;
            this.ae2tagcraft$replanAttempts = 0;
            this.ae2tagcraft$stallTicks = 0L;
            return;
        }
        this.ae2tagcraft$trackedJob = this.job;
        this.ae2tagcraft$tagOutputUsed = data.getBoolean("ae2_tagcraft:tag_output_used");
        this.ae2tagcraft$replanAttempts = data.getInt("ae2_tagcraft:replan_attempts");
        this.ae2tagcraft$stallTicks = data.getLong("ae2_tagcraft:stall_ticks");
    }

    @Inject(method = "executeCrafting", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$pauseWhileReplanning(int maxPatterns, CraftingService craftingService,
                                                 IEnergyService energyService, Level level,
                                                 CallbackInfoReturnable<Integer> cir) {
        if (this.ae2tagcraft$pendingPlan != null) {
            cir.setReturnValue(0);
        }
    }

    @Inject(method = "executeCrafting", at = @At("TAIL"))
    private void ae2tagcraft$detectStall(int maxPatterns, CraftingService craftingService,
                                         IEnergyService energyService, Level level,
                                         CallbackInfoReturnable<Integer> cir) {
        ExecutingCraftingJob job = this.job;
        if (job == null) {
            this.ae2tagcraft$stallTicks = 0L;
            return;
        }
        ExecutingCraftingJobAccessor acc = (ExecutingCraftingJobAccessor) job;
        if (acc.ae2tagcraft$isSuspended() || this.ae2tagcraft$pendingPlan != null) {
            this.ae2tagcraft$stallTicks = 0L;
            return;
        }
        if (this.ae2tagcraft$hasTagWaitingOrTask(job)) {
            this.ae2tagcraft$tagOutputUsed = true;
        }
        if (cir.getReturnValue() > 0 || !acc.ae2tagcraft$getWaitingFor().list.isEmpty()
                || !this.ae2tagcraft$tagOutputUsed) {
            this.ae2tagcraft$stallTicks = 0L;
            return;
        }
        if (energyService != null && energyService.getStoredPower() <= 0.0) {
            this.ae2tagcraft$stallTicks = 0L;
            return;
        }
        if (craftingService == null || !this.ae2tagcraft$providersReady(job, craftingService)) {
            this.ae2tagcraft$stallTicks = 0L;
            return;
        }
        this.ae2tagcraft$stallTicks++;
        if (this.ae2tagcraft$stallTicks >= 40L) {
            this.ae2tagcraft$stallTicks = 0L;
            this.ae2tagcraft$tryReplan();
        }
    }

    @Unique
    private boolean ae2tagcraft$hasTagWaitingOrTask(ExecutingCraftingJob job) {
        ExecutingCraftingJobAccessor acc = (ExecutingCraftingJobAccessor) job;
        for (Object2LongMap.Entry<AEKey> entry : acc.ae2tagcraft$getWaitingFor().list) {
            if (entry.getKey() instanceof AETagKey) {
                return true;
            }
        }
        for (IPatternDetails details : acc.ae2tagcraft$getTasks().keySet()) {
            if (details instanceof TagAwarePatternDetails tagged && tagged.ae2tagcraft$hasTagOutputs()) {
                return true;
            }
        }
        return false;
    }

    /** 所有还剩任务的图案都有在线且空闲的供应商（没连接/忙碌时说明是在正常等待，不能重规划）。 */
    @Unique
    private boolean ae2tagcraft$providersReady(ExecutingCraftingJob job, CraftingService craftingService) {
        for (Map.Entry<IPatternDetails, ?> entry : ((ExecutingCraftingJobAccessor) job).ae2tagcraft$getTasks().entrySet()) {
            if (entry.getValue() == null
                    || ((TaskProgressAccessor) (Object) entry.getValue()).ae2tagcraft$getValue() <= 0L) {
                continue;
            }
            boolean any = false;
            for (ICraftingProvider provider : craftingService.getProviders(entry.getKey())) {
                if (provider.isBusy()) {
                    return false;
                }
                any = true;
            }
            if (!any) {
                return false;
            }
        }
        return true;
    }

    @Unique
    private void ae2tagcraft$tryReplan() {
        ExecutingCraftingJob job = this.job;
        if (job == null || this.ae2tagcraft$pendingPlan != null) {
            return;
        }
        ExecutingCraftingJobAccessor jobAcc = (ExecutingCraftingJobAccessor) job;
        GenericStack finalOutput = jobAcc.ae2tagcraft$getFinalOutput();
        long remaining = jobAcc.ae2tagcraft$getRemainingAmount();
        if (finalOutput == null || remaining <= 0L) {
            return;
        }
        IGrid grid = this.cluster.getGrid();
        if (grid == null) {
            return;
        }
        if (this.ae2tagcraft$replanAttempts >= 6) {
            AE2TagCraft.LOGGER.debug("[ae2tagcraft] replan attempts exhausted, cancelling job");
            ((CraftingCpuLogic) (Object) this).cancel();
            return;
        }

        // 把 CPU 库存退回网络，让新的计算能看到这些实际产出的物品
        IStorageService storageService = grid.getStorageService();
        var storage = storageService.getInventory();
        for (Object2LongMap.Entry<AEKey> entry : this.inventory.list) {
            ((CraftingCpuLogicInvoker) (Object) this).ae2tagcraft$postChange(entry.getKey());
            long inserted = storage.insert(entry.getKey(), entry.getLongValue(), Actionable.MODULATE,
                    this.cluster.getSrc());
            entry.setValue(entry.getLongValue() - inserted);
        }
        this.inventory.list.removeZeros();
        this.cluster.markDirty();

        final IGridNode gridNode = this.cluster.getNode();
        final IActionSource src = this.cluster.getSrc();
        ICraftingSimulationRequester requester = new ICraftingSimulationRequester() {
            @Override
            public IActionSource getActionSource() {
                return src;
            }

            @Override
            public IGridNode getGridNode() {
                return gridNode;
            }
        };
        try {
            this.ae2tagcraft$pendingPlan = grid.getCraftingService().beginCraftingCalculation(
                    this.cluster.getLevel(), requester, finalOutput.what(), remaining,
                    CalculationStrategy.REPORT_MISSING_ITEMS);
            this.ae2tagcraft$replanAttempts++;
            AE2TagCraft.LOGGER.debug("[ae2tagcraft] CPU job stalled (tag output mismatch?), replanning {} x{} (attempt {})",
                    finalOutput.what(), remaining, this.ae2tagcraft$replanAttempts);
        } catch (Exception e) {
            AE2TagCraft.LOGGER.warn("[ae2tagcraft] replan calculation failed", e);
            ((CraftingCpuLogic) (Object) this).cancel();
        }
    }

    @Unique
    private void ae2tagcraft$applyPendingPlan() {
        Future<ICraftingPlan> future = this.ae2tagcraft$pendingPlan;
        if (future == null || !future.isDone()) {
            return;
        }
        this.ae2tagcraft$pendingPlan = null;
        ICraftingPlan plan;
        try {
            plan = future.get();
        } catch (Exception e) {
            AE2TagCraft.LOGGER.warn("[ae2tagcraft] replan calculation threw", e);
            plan = null;
        }
        if (this.job == null) {
            return;
        }
        if (plan == null || plan.simulation()) {
            AE2TagCraft.LOGGER.debug("[ae2tagcraft] replan found no complete path (missing={}), cancelling job",
                    plan == null ? "?" : plan.missingItems().size());
            ((CraftingCpuLogic) (Object) this).cancel();
            return;
        }
        IGrid grid = this.cluster.getGrid();
        if (grid == null) {
            ((CraftingCpuLogic) (Object) this).cancel();
            return;
        }
        GenericStack missing = CraftingCpuHelper.tryExtractInitialItems(plan, grid, this.inventory,
                this.cluster.getSrc());
        if (missing != null) {
            AE2TagCraft.LOGGER.debug("[ae2tagcraft] replan could not extract initial items {}; cancelling", missing);
            ((CraftingCpuLogic) (Object) this).cancel();
            return;
        }
        ExecutingCraftingJob old = this.job;
        ExecutingCraftingJobAccessor oldAcc = (ExecutingCraftingJobAccessor) old;
        CraftingLink link = oldAcc.ae2tagcraft$getLink();
        Integer playerId = oldAcc.ae2tagcraft$getPlayerId();
        ExecutingCraftingJob newJob = this.ae2tagcraft$createJob(plan, link, playerId);
        if (newJob == null) {
            ((CraftingCpuLogic) (Object) this).cancel();
            return;
        }
        this.job = newJob;
        this.ae2tagcraft$trackedJob = newJob;
        this.ae2tagcraft$tagOutputUsed = false;
        this.ae2tagcraft$stallTicks = 0L;
        this.cluster.updateOutput(plan.finalOutput());
        this.cluster.markDirty();
        ((CraftingCpuLogicInvoker) (Object) this).ae2tagcraft$postChange(plan.finalOutput().what());
        for (IPatternDetails details : plan.patternTimes().keySet()) {
            for (GenericStack out : details.getOutputs()) {
                if (out != null) {
                    ((CraftingCpuLogicInvoker) (Object) this).ae2tagcraft$postChange(out.what());
                }
            }
        }
        for (Object2LongMap.Entry<AEKey> entry : plan.emittedItems()) {
            ((CraftingCpuLogicInvoker) (Object) this).ae2tagcraft$postChange(entry.getKey());
        }
        AE2TagCraft.LOGGER.debug("[ae2tagcraft] replan applied: {} x{}", plan.finalOutput().what(),
                plan.finalOutput().amount());
    }

    /** 用新的计划和原来的 CraftingLink 重建任务（避免打断请求者链接）。 */
    @Unique
    private ExecutingCraftingJob ae2tagcraft$createJob(ICraftingPlan plan, CraftingLink link, Integer playerId) {
        try {
            Class<?> listenerClass = Class.forName(
                    "appeng.crafting.execution.ExecutingCraftingJob$CraftingDifferenceListener");
            if (!listenerClass.isInterface()) {
                AE2TagCraft.LOGGER.warn("[ae2tagcraft] CraftingDifferenceListener is no longer an interface; cannot replan");
                return null;
            }
            final CraftingCpuLogic self = (CraftingCpuLogic) (Object) this;
            Object listener = Proxy.newProxyInstance(listenerClass.getClassLoader(),
                    new Class<?>[]{listenerClass},
                    (proxy, method, args) -> {
                        if ("onCraftingDifference".equals(method.getName()) && args != null && args.length == 1
                                && args[0] instanceof AEKey key) {
                            ((CraftingCpuLogicInvoker) self).ae2tagcraft$postChange(key);
                        }
                        return null;
                    });
            // 只使用明确的目标版本构造器签名，避免模糊匹配到其它构造器
            Constructor<?> ctor;
            try {
                ctor = ExecutingCraftingJob.class.getDeclaredConstructor(
                        ICraftingPlan.class, listenerClass, CraftingLink.class, Integer.class);
            } catch (NoSuchMethodException e) {
                AE2TagCraft.LOGGER.warn(
                        "[ae2tagcraft] ExecutingCraftingJob constructor changed in this AE2 version; cannot replan");
                return null;
            }
            ctor.setAccessible(true);
            return (ExecutingCraftingJob) ctor.newInstance(plan, listener, link, playerId);
        } catch (Throwable t) {
            AE2TagCraft.LOGGER.warn("[ae2tagcraft] failed to rebuild crafting job for replan", t);
            return null;
        }
    }

    @Inject(method = "insert", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$insertWithTagWaiting(AEKey what, long amount, Actionable type,
                                                 CallbackInfoReturnable<Long> cir) {
        if (what == null || this.job == null) {
            return;
        }
        this.ae2tagcraft$ensureTrackedJob();
        // 只有确实涉及标签产出/标签最终产物的任务才接管 insert，
        // 其它普通任务继续走 AE2 原版 insert，保留其他模组在该方法上的注入（例如数据能源学的 @WrapOperation）。
        if (!this.ae2tagcraft$shouldHandleInsert(this.job)) {
            return;
        }
        this.ae2tagcraft$tagOutputUsed = true;
        ExecutingCraftingJobAccessor job = (ExecutingCraftingJobAccessor) this.job;
        ListCraftingInventory waitingFor = job.ae2tagcraft$getWaitingFor();
        long concreteWaiting = waitingFor.list.get(what);
        List<AEKey> matchingTagKeys = new ArrayList<>();
        List<Long> matchingTagAmounts = new ArrayList<>();
        if (what instanceof AEItemKey itemKey) {
            for (Object2LongMap.Entry<AEKey> entry : waitingFor.list) {
                if (entry.getKey() instanceof AETagKey tagKey && entry.getLongValue() > 0L
                        && ItemTagMembers.members(tagKey.tagId()).contains(itemKey.getItem())) {
                    matchingTagKeys.add(tagKey);
                    matchingTagAmounts.add(entry.getLongValue());
                }
            }
        }
        long totalWaiting = concreteWaiting;
        for (long value : matchingTagAmounts) {
            totalWaiting += value;
        }
        long available = Math.min(amount, totalWaiting);
        if (available <= 0L) {
            cir.setReturnValue(0L);
            return;
        }
        GenericStack finalOutput = job.ae2tagcraft$getFinalOutput();
        boolean matchesFinal = false;
        if (finalOutput != null) {
            if (finalOutput.what() instanceof AETagKey tagKey) {
                // 请求的是标签（任意成员）：任意成员都算最终产出
                matchesFinal = what instanceof AEItemKey itemKey
                        && ItemTagMembers.members(tagKey.tagId()).contains(itemKey.getItem());
            } else {
                matchesFinal = what.matches(finalOutput);
            }
        }
        long remainingAmount = job.ae2tagcraft$getRemainingAmount();

        if (type == Actionable.MODULATE) {
            ae2tagcraft$consumeMatchingWaiting(waitingFor, what, matchingTagKeys, available);
            ((ElapsedTimeTrackerInvoker) job.ae2tagcraft$getTimeTracker())
                    .ae2tagcraft$decrementItems(available, what.getType());
            this.cluster.markDirty();
        }

        // 与原生 CraftingCpuLogic.insert 完全相同的计数/交付顺序：
        // 实际返回多少就按多少推进；只有 remainingAmount 归零才结束任务；
        // 独立任务的交付由调用方（ME 存储网络）继续落库。
        long inserted = available;
            if (matchesFinal) {
                CraftingLink link = job.ae2tagcraft$getLink();
                // Data Energistics completes some virtual outputs without delivering an item.
                // Its mixin normally suppresses link.insert via @WrapOperation, but our HEAD
                // takeover bypasses that wrapper for tag jobs. Mirror the flag so the
                // requester does not receive a phantom final item.
                inserted = DataEnergisticsCompat.skipsRequesterInsertion(this)
                        ? available
                        : link.insert(what, available, type);
            if (type == Actionable.MODULATE) {
                ((CraftingCpuLogicInvoker) (Object) this).ae2tagcraft$postChange(what);
                long remaining = Math.max(0L, remainingAmount - available);
                job.ae2tagcraft$setRemainingAmount(remaining);
                if (remaining <= 0L) {
                    ((CraftingCpuLogicInvoker) (Object) this).ae2tagcraft$finishJob(true);
                    this.cluster.updateOutput(null);
                } else {
                    this.cluster.updateOutput(new GenericStack(finalOutput.what(), remaining));
                }
            }
        } else if (type == Actionable.MODULATE) {
            this.inventory.insert(what, available, Actionable.MODULATE);
        }
        cir.setReturnValue(inserted);
    }

    @Unique
    private static long ae2tagcraft$consumeMatchingWaiting(ListCraftingInventory waitingFor, AEKey what,
                                                           List<AEKey> tagKeys, long max) {
        long consumed = 0L;
        long left = max;
        long concrete = Math.min(left, waitingFor.list.get(what));
        if (concrete > 0L) {
            waitingFor.extract(what, concrete, Actionable.MODULATE);
            left -= concrete;
            consumed += concrete;
        }
        for (AEKey tagKey : tagKeys) {
            if (left <= 0L) {
                break;
            }
            long have = waitingFor.list.get(tagKey);
            if (have <= 0L) {
                continue;
            }
            long take = Math.min(left, have);
            waitingFor.extract(tagKey, take, Actionable.MODULATE);
            left -= take;
            consumed += take;
        }
        return consumed;
    }

    /** 该任务是否需要标签专用的 insert 语义（标签等待/标签最终产物/含标签输出的图案）。 */
    @Unique
    private boolean ae2tagcraft$shouldHandleInsert(ExecutingCraftingJob job) {
        ExecutingCraftingJobAccessor acc = (ExecutingCraftingJobAccessor) job;
        GenericStack finalOutput = acc.ae2tagcraft$getFinalOutput();
        if (finalOutput != null && finalOutput.what() instanceof AETagKey) {
            return true;
        }
        for (Object2LongMap.Entry<AEKey> entry : acc.ae2tagcraft$getWaitingFor().list) {
            if (entry.getKey() instanceof AETagKey) {
                return true;
            }
        }
        for (IPatternDetails details : acc.ae2tagcraft$getTasks().keySet()) {
            if (details instanceof TagAwarePatternDetails tagged && tagged.ae2tagcraft$hasTagOutputs()) {
                return true;
            }
        }
        return this.ae2tagcraft$tagOutputUsed;
    }

    private static long ae2tagcraft$availableWaiting(ListCraftingInventory waitingFor, AEKey what, long max) {
        long total = waitingFor.extract(what, max, Actionable.SIMULATE);
        if (total < max && what instanceof AEItemKey itemKey) {
            for (Object2LongMap.Entry<AEKey> entry : waitingFor.list) {
                if (total >= max) {
                    break;
                }
                if (entry.getKey() instanceof AETagKey tagKey && entry.getLongValue() > 0L
                        && ItemTagMembers.members(tagKey.tagId()).contains(itemKey.getItem())) {
                    total += Math.min(entry.getLongValue(), max - total);
                }
            }
        }
        return total;
    }
}
