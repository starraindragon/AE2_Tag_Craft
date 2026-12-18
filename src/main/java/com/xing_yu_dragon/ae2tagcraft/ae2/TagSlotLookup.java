package com.xing_yu_dragon.ae2tagcraft.ae2;

import com.xing_yu_dragon.ae2tagcraft.core.TagStack;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

/**
 * 由样板编码菜单实现：查询某个槽位当前对应的标签（用于界面按 JEI 风格循环显示标签成员）。
 */
public interface TagSlotLookup {
    @Nullable
    TagStack ae2tagcraft$tagAtSlot(Slot slot);
}
