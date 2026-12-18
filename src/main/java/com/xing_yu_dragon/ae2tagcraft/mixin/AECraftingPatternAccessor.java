package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AECraftingPattern;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * 读取合成样板编码时的稀疏输入（具体物品）与定位信息，
 * 用于把标签成员网格还原成编码物品网格再交给 AE2 原生校验/合成。
 */
@Mixin(AECraftingPattern.class)
public interface AECraftingPatternAccessor {

    @Accessor("sparseInputs")
    List<GenericStack> ae2tagcraft$getSparseInputs();

    @Accessor("positionedPattern")
    CraftingInput.Positioned ae2tagcraft$getPositionedPattern();

    @Accessor("sparseToCompressed")
    int[] ae2tagcraft$getSparseToCompressed();
}
