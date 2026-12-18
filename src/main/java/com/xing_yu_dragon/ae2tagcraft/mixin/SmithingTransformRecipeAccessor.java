package com.xing_yu_dragon.ae2tagcraft.mixin;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 原版锻造升级配方不通过 getIngredients() 暴露配料（默认返回空表），
 * 这里直接读取它的模板/基底/附加三个配料。
 */
@Mixin(SmithingTransformRecipe.class)
public interface SmithingTransformRecipeAccessor {

    @Accessor("template")
    Ingredient ae2tagcraft$getTemplate();

    @Accessor("base")
    Ingredient ae2tagcraft$getBase();

    @Accessor("addition")
    Ingredient ae2tagcraft$getAddition();
}
