package com.xing_yu_dragon.ae2tagcraft.mc;

import com.xing_yu_dragon.ae2tagcraft.mixin.SmithingTransformRecipeAccessor;
import com.xing_yu_dragon.ae2tagcraft.mixin.SmithingTrimRecipeAccessor;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;

import java.util.List;

/**
 * 锻造配方的三个配料（模板 / 基底 / 附加）。
 *
 * <p>1.21.1 的 {@link SmithingRecipe#getIngredients()} 默认返回空表，原版实现没有覆写它，
 * 所以直接从配方字段取。
 */
public final class SmithingIngredients {

    private SmithingIngredients() {
    }

    public static List<Ingredient> of(SmithingRecipe recipe) {
        if (recipe instanceof SmithingTransformRecipe transform) {
            SmithingTransformRecipeAccessor accessor = (SmithingTransformRecipeAccessor) transform;
            return List.of(accessor.ae2tagcraft$getTemplate(), accessor.ae2tagcraft$getBase(),
                    accessor.ae2tagcraft$getAddition());
        }
        if (recipe instanceof SmithingTrimRecipe trim) {
            SmithingTrimRecipeAccessor accessor = (SmithingTrimRecipeAccessor) trim;
            return List.of(accessor.ae2tagcraft$getTemplate(), accessor.ae2tagcraft$getBase(),
                    accessor.ae2tagcraft$getAddition());
        }
        return recipe.getIngredients();
    }
}
