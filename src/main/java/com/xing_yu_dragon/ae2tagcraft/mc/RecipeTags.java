package com.xing_yu_dragon.ae2tagcraft.mc;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 从原版 {@link Ingredient} 里提取标签键。
 *
 * <p>服务端配方里标签以 {@code Ingredient.TagValue} 存在；
 * 客户端配方是经网络同步的，标签会被展开成物品列表，
 * 所以这里保留「按成员集合反查标签」的兜底。
 */
public final class RecipeTags {

    private RecipeTags() {
    }

    /** 该配料的标签；非标签配方返回空列表。 */
    public static List<ResourceLocation> tagIds(Ingredient ingredient) {
        if (ingredient == null || ingredient.isEmpty()) {
            return List.of();
        }
        List<ResourceLocation> out = new ArrayList<>();
        if (!ingredient.isCustom()) {
            for (Ingredient.Value value : ingredient.getValues()) {
                if (value instanceof Ingredient.TagValue tagValue) {
                    ResourceLocation canonical = ItemTagMembers.canonicalTag(tagValue.tag().location());
                    if (!out.contains(canonical)) {
                        out.add(canonical);
                    }
                }
            }
        }
        if (!out.isEmpty()) {
            return out;
        }
        ResourceLocation fallback = findTagByItems(ingredient);
        return fallback == null ? List.of() : List.of(fallback);
    }

    /** 首个标签，没有返回 null。 */
    public static ResourceLocation firstTag(Ingredient ingredient) {
        List<ResourceLocation> ids = tagIds(ingredient);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /**
     * 仅当整个 Ingredient 就是「单个标签」（没有和具体物品或其他标签并列作为备选）时返回该标签。
     *
     * <p>用于编码/槽位绑定：像 {@code [#tag, item]} 或 {@code [#tagA, #tagB]} 这类“或”的配料
     * 不能简单当成一个标签需求，否则会变成“同时都要”或丢掉备选物品。
     * 只应在服务端（配方里还保留 {@code TagValue}）使用。
     */
    public static ResourceLocation singleTag(Ingredient ingredient) {
        if (ingredient == null || ingredient.isEmpty() || ingredient.isCustom()) {
            return null;
        }
        ResourceLocation tag = null;
        for (Ingredient.Value value : ingredient.getValues()) {
            if (!(value instanceof Ingredient.TagValue tagValue)) {
                return null;
            }
            ResourceLocation canonical = ItemTagMembers.canonicalTag(tagValue.tag().location());
            if (tag == null) {
                tag = canonical;
            } else if (!tag.equals(canonical)) {
                return null;
            }
        }
        return tag;
    }

    private static ResourceLocation findTagByItems(Ingredient ingredient) {
        Set<Item> items = new HashSet<>();
        for (ItemStack stack : ingredient.getItems()) {
            if (!stack.isEmpty()) {
                items.add(stack.getItem());
            }
        }
        return items.isEmpty() ? null : ItemTagMembers.findTagByMembers(items);
    }
}
