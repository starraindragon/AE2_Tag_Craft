package com.xing_yu_dragon.ae2tagcraft.mc;

import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Minecraft 物品标签解析：把 {@code namespace:path} 的标签解析成当前注册表里的成员物品。
 *
 * <p>不依赖 AE2，AE2 / ECO 适配层各自把结果转成自己的键类型。
 */
@EventBusSubscriber(modid = AE2TagCraft.MODID)
public final class ItemTagMembers {

    /** 反向索引：成员物品集合 → 标签。标签同步/重载时清空。 */
    private static volatile Map<Set<Item>, ResourceLocation> byMembers;
    /** 标签成员列表缓存，避免合成计算/渲染热路径反复查 registry。 */
    private static final Map<ResourceLocation, List<Item>> MEMBER_CACHE = new ConcurrentHashMap<>();

    private ItemTagMembers() {
    }

    public static List<Item> members(ResourceLocation tagId) {
        return MEMBER_CACHE.computeIfAbsent(tagId, id -> {
            TagKey<Item> key = TagKey.create(Registries.ITEM, id);
            return BuiltInRegistries.ITEM.getTag(key)
                    .map(named -> List.copyOf(named.stream().map(Holder::value).toList()))
                    .orElse(List.of());
        });
    }

    public static boolean exists(ResourceLocation tagId) {
        return BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tagId)).isPresent();
    }

    /** 该物品所属的全部物品标签（按 id 排序），用于让玩家给处理样板槽位选择标签。 */
    public static List<ResourceLocation> tagsContaining(Item item) {
        return BuiltInRegistries.ITEM.getTags()
                .filter(pair -> pair.getSecond().stream().anyMatch(holder -> holder.value() == item))
                .map(pair -> pair.getFirst().location())
                .sorted(ResourceLocation::compareTo)
                .toList();
    }

    /**
     * 反查标签：客户端同步后的配方会把标签展开成物品列表（TagValue 丢失），
     * 这里用成员物品集合找回对应的物品标签。
     *
     * <p>成员集合完全相同的多个标签会按 id 字典序取最小的那个（确定性 tie-break）。
     */
    public static synchronized ResourceLocation findTagByMembers(Set<Item> items) {
        if (items.isEmpty()) {
            return null;
        }
        ensureIndex();
        return byMembers.get(items);
    }

    /**
     * 把标签 id 归一成「成员集合相同的一组标签里字典序最小」的那个，
     * 这样服务端（直接用 TagValue）和客户端（按成员集合反查）得到同一个标签，避免显示/编码不一致。
     */
    public static synchronized ResourceLocation canonicalTag(ResourceLocation tagId) {
        Set<Item> items = new HashSet<>(members(tagId));
        if (items.isEmpty()) {
            return tagId;
        }
        ensureIndex();
        ResourceLocation canonical = byMembers.get(items);
        return canonical != null ? canonical : tagId;
    }

    private static void ensureIndex() {
        if (byMembers != null) {
            return;
        }
        Map<Set<Item>, ResourceLocation> map = new HashMap<>();
        BuiltInRegistries.ITEM.getTags().forEach(pair -> {
            Set<Item> members = new HashSet<>();
            pair.getSecond().stream().map(Holder::value).forEach(members::add);
            if (!members.isEmpty()) {
                map.merge(members, pair.getFirst().location(),
                        (a, b) -> a.toString().compareTo(b.toString()) <= 0 ? a : b);
            }
        });
        byMembers = map;
    }

    @SubscribeEvent
    public static synchronized void onTagsUpdated(TagsUpdatedEvent event) {
        byMembers = null;
        MEMBER_CACHE.clear();
    }
}
