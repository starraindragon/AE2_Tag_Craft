package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 自动请求宿主（ME Interface / Export Bus）的“标签配置槽”辅助方法。
 *
 * <p>配置槽仍保存原版的物品键，标签 ID 存在该物品栈的 {@link TagPatternComponents#SLOT_TAG} 组件里，
 * 这样原版界面仍能正常显示/编辑物品，也能无损地恢复成具体物品。
 */
public final class TagConfigKeys {

    private TagConfigKeys() {
    }

    @Nullable
    public static ResourceLocation tagOf(@Nullable AEKey key) {
        if (key instanceof AEItemKey itemKey) {
            return tagOf(itemKey.toStack(1));
        }
        return null;
    }

    @Nullable
    public static ResourceLocation tagOf(@Nullable ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : stack.get(TagPatternComponents.SLOT_TAG.get());
    }

    /** 实际请求/匹配时使用的键：标签配置槽 -> 标签键，否则原键。 */
    public static AEKey requestKey(@Nullable AEKey configured) {
        ResourceLocation tag = tagOf(configured);
        return tag == null ? configured : TagKeys.of(tag);
    }

    public static AEItemKey withTag(AEItemKey itemKey, @Nullable ResourceLocation tag) {
        ItemStack stack = itemKey.toStack(1);
        if (tag == null) {
            stack.remove(TagPatternComponents.SLOT_TAG.get());
        } else {
            stack.set(TagPatternComponents.SLOT_TAG.get(), tag);
        }
        AEItemKey result = AEItemKey.of(stack);
        return result != null ? result : itemKey;
    }

    public static AEItemKey withoutTag(AEItemKey itemKey) {
        return withTag(itemKey, null);
    }

    public static boolean isTagMember(ResourceLocation tagId, @Nullable AEKey what) {
        return what instanceof AEItemKey itemKey
                && ItemTagMembers.members(tagId).contains(itemKey.getItem());
    }
}
