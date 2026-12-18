package com.xing_yu_dragon.ae2tagcraft.mixin;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 盔甲纹饰锻造配方的配料访问（同样不通过 getIngredients() 暴露）。
 */
@Mixin(SmithingTrimRecipe.class)
public interface SmithingTrimRecipeAccessor {

    @Accessor("template")
    Ingredient ae2tagcraft$getTemplate();

    @Accessor("base")
    Ingredient ae2tagcraft$getBase();

    @Accessor("addition")
    Ingredient ae2tagcraft$getAddition();
}
