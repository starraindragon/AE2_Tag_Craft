package com.xing_yu_dragon.ae2tagcraft.client;

import appeng.menu.SlotSemantic;

/**
 * 客户端临时记忆：最近一次用鼠标中键打开「设置数量」界面的槽位语义，
 * 用于判断该界面里是否显示「替换为标签物品」按钮（只有处理样板的输入槽才显示）。
 */
public final class TagSlotMemory {

    public static SlotSemantic lastAmountSlotSemantic;

    private TagSlotMemory() {
    }
}
