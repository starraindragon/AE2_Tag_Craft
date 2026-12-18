package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.crafting.CraftingCalculation;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 记录每次合成计算中「根节点直接请求的样板」（最终产出生产者），
 * 供 CPU 执行时把最终产出的等待量单独记账，避免把中间产物误算成最终交付。
 */
public final class PlanFinalProducers {

    private static final Map<CraftingCalculation, Set<IPatternDetails>> DURING_ATTEMPT =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ICraftingPlan, Set<IPatternDetails>> FINISHED =
            Collections.synchronizedMap(new WeakHashMap<>());

    private PlanFinalProducers() {
    }

    public static void beginAttempt(CraftingCalculation calculation) {
        synchronized (DURING_ATTEMPT) {
            DURING_ATTEMPT.remove(calculation);
        }
    }

    public static void addFinalProducer(CraftingCalculation calculation, IPatternDetails details) {
        if (calculation == null || details == null) {
            return;
        }
        synchronized (DURING_ATTEMPT) {
            DURING_ATTEMPT.computeIfAbsent(calculation, k -> new LinkedHashSet<>()).add(details);
        }
    }

    public static void finishPlan(CraftingCalculation calculation, ICraftingPlan plan) {
        if (calculation == null || plan == null) {
            return;
        }
        Set<IPatternDetails> producers;
        synchronized (DURING_ATTEMPT) {
            producers = DURING_ATTEMPT.remove(calculation);
        }
        if (producers != null && !producers.isEmpty()) {
            synchronized (FINISHED) {
                FINISHED.put(plan, Set.copyOf(producers));
            }
        }
    }

    public static Set<IPatternDetails> get(ICraftingPlan plan) {
        if (plan == null) {
            return null;
        }
        synchronized (FINISHED) {
            return FINISHED.get(plan);
        }
    }
}
