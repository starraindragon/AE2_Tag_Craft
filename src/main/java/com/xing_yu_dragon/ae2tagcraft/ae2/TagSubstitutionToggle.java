package com.xing_yu_dragon.ae2tagcraft.ae2;

/**
 * 标签替换开关：由样板编码终端菜单实现，界面按钮通过它读取/切换状态。
 */
public interface TagSubstitutionToggle {

    boolean ae2tagcraft$isTagSubstitutionEnabled();

    void ae2tagcraft$setTagSubstitutionEnabled(boolean enabled);
}
