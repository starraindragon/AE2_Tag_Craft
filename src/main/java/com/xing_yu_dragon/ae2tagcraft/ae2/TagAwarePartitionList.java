package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.util.prioritylist.IPartitionList;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * 导入总线过滤器：在原版精确物品过滤之外，让带 SLOT_TAG 的配置槽接受标签全部成员。
 */
public final class TagAwarePartitionList implements IPartitionList {

    private final IPartitionList base;
    private final List<ResourceLocation> tags;

    public TagAwarePartitionList(IPartitionList base, List<ResourceLocation> tags) {
        this.base = base;
        this.tags = List.copyOf(tags);
    }

    @Override
    public boolean isListed(AEKey what) {
        if (this.base.isListed(what)) {
            return true;
        }
        if (what instanceof AEItemKey itemKey) {
            for (ResourceLocation tagId : this.tags) {
                if (ItemTagMembers.members(tagId).contains(itemKey.getItem())) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean isEmpty() {
        return this.base.isEmpty() && this.tags.isEmpty();
    }

    @Override
    public Iterable<AEKey> getItems() {
        return this.base.getItems();
    }
}
