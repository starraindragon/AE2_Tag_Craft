package com.xing_yu_dragon.ae2tagcraft.core;

import java.util.Set;

/**
 * 标签合成计算的通用规则（不依赖任何具体模组，键类型由调用方决定）。
 */
public final class TagRules {

    private TagRules() {
    }

    /**
     * 保守保证规则：随机产出标签 {@code producedMembers}（每次随机出一个成员）
     * 能保证满足需求集合 {@code demandMembers}，当且仅当产出标签的所有成员都在需求集合里
     * （即 T ⊆ S）。不依赖随机分布；部分重叠时不能保证下游拿到可用成员。
     */
    public static <K> boolean guaranteedCovers(Set<K> producedMembers, Set<K> demandMembers) {
        return demandMembers.containsAll(producedMembers);
    }
}
