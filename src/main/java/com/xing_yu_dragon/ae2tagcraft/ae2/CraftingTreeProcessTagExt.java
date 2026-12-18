package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.stacks.AEKey;
import appeng.crafting.CraftBranchFailure;
import appeng.crafting.inv.CraftingSimulationState;

import java.util.List;

/**
 * 让合成树在请求某个图案时带上当前节点的「可接受物品集合 S」，
 * 这样标签输出只有在其全部成员都属于 S 时才按保底计入模拟。
 */
public interface CraftingTreeProcessTagExt {

    void ae2tagcraft$request(CraftingSimulationState inv, long times, List<AEKey> demandKeys)
            throws CraftBranchFailure, InterruptedException;
}
