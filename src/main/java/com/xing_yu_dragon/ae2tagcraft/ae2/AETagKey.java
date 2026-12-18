package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import com.xing_yu_dragon.ae2tagcraft.AE2TagCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;

/**
 * 物品标签的「虚拟键」：表示「任意一个属于该标签的物品」构成的池子。
 *
 * <p>目前用于合成计划的缺料条目 / 标签需求展示，让 UI 能显示 {@code #minecraft:planks}
 * 和标签池的可用量，而不是把缺口记在某个具体成员物品名下。
 */
public final class AETagKey extends AEKey {

    private final ResourceLocation tagId;

    public AETagKey(ResourceLocation tagId) {
        this.tagId = Objects.requireNonNull(tagId, "tagId");
    }

    public ResourceLocation tagId() {
        return this.tagId;
    }

    @Override
    public AEKeyType getType() {
        return TagKeys.INSTANCE;
    }

    @Override
    public AEKey dropSecondary() {
        return this;
    }

    @Override
    public CompoundTag toTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("tag", this.tagId.toString());
        return tag;
    }

    @Override
    public Object getPrimaryKey() {
        return this.tagId;
    }

    @Override
    public ResourceLocation getId() {
        return this.tagId;
    }

    @Override
    public String getModId() {
        return AE2TagCraft.MODID;
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf data) {
        ResourceLocation.STREAM_CODEC.encode(data, this.tagId);
    }

    @Override
    protected Component computeDisplayName() {
        return Component.literal("#" + this.tagId);
    }

    @Override
    public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
        // 标签键只是计算用的需求表示，不直接掉落
    }

    @Override
    public boolean hasComponents() {
        return false;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AETagKey other && other.tagId.equals(this.tagId);
    }

    @Override
    public int hashCode() {
        return this.tagId.hashCode();
    }

    @Override
    public String toString() {
        return "#" + this.tagId;
    }
}
