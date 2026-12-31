package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.me.service.helpers.NetworkCraftingProviders;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagAwarePatternDetails;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 标签输出样板的索引：除了 AE2 按主产出登记的键之外，再把样板登记到标签输出的所有成员键下，
 * 这样具体请求任意成员、或者标签产出不是主产出时，合成服务仍能找到这个样板（走乐观匹配）。
 */
@Mixin(targets = "appeng.me.service.helpers.NetworkCraftingProviders$ProviderState")
public abstract class NetworkCraftingProvidersProviderStateMixin {

    @Shadow
    @Final
    private List<IPatternDetails> patterns;

    @Unique
    private Map<IPatternDetails, List<AEKey>> ae2tagcraft$extraKeys;

    @Unique
    private static boolean ae2tagcraft$indexWarned;

    @Inject(method = "mount", at = @At("TAIL"))
    private void ae2tagcraft$mountTagOutputMembers(NetworkCraftingProviders methods, CallbackInfo ci) {
        try {
            NetworkCraftingProvidersAccessor accessor = (NetworkCraftingProvidersAccessor) methods;
            Map<AEKey, Object> craftableItems = accessor.ae2tagcraft$getCraftableItems();
            KeyCounter craftableItemsList = accessor.ae2tagcraft$getCraftableItemsList();
            Map<IPatternDetails, List<AEKey>> extraByPattern = new HashMap<>();

            for (IPatternDetails pattern : this.patterns) {
                if (!(pattern instanceof TagAwarePatternDetails tagged) || !tagged.ae2tagcraft$hasTagOutputs()) {
                    continue;
                }
                GenericStack primary = pattern.getPrimaryOutput();
                AEKey primaryKey = primary != null ? primary.what() : null;
                List<AEKey> extraKeys = new ArrayList<>();
                for (GenericStack out : pattern.getOutputs()) {
                    if (out == null || !(out.what() instanceof AETagKey tagKey)) {
                        continue;
                    }
                    for (Item item : ItemTagMembers.members(tagKey.tagId())) {
                        AEItemKey key = AEItemKey.of(item);
                        if (key == null || key.equals(primaryKey) || extraKeys.contains(key)) {
                            continue;
                        }
                        extraKeys.add(key);
                    }
                }
                if (extraKeys.isEmpty()) {
                    continue;
                }
                extraByPattern.put(pattern, extraKeys);
                Object patternInfo = com.xing_yu_dragon.ae2tagcraft.ae2.CraftingProviderIndexSupport
                        .newPatternInfo(pattern, this);
                for (AEKey key : extraKeys) {
                    Object bucket = craftableItems.get(key);
                    if (bucket == null) {
                        bucket = com.xing_yu_dragon.ae2tagcraft.ae2.CraftingProviderIndexSupport.newBucket();
                    }
                    craftableItemsList.add(key, 1L);
                    com.xing_yu_dragon.ae2tagcraft.ae2.CraftingProviderIndexSupport.addPattern(bucket, patternInfo);
                    craftableItems.put(key, bucket);
                }
            }
            this.ae2tagcraft$extraKeys = extraByPattern;
        } catch (Throwable t) {
            this.ae2tagcraft$extraKeys = null;
            if (!ae2tagcraft$indexWarned) {
                ae2tagcraft$indexWarned = true;
                com.xing_yu_dragon.ae2tagcraft.AE2TagCraft.LOGGER.warn(
                        "[ae2tagcraft] failed to index tag-output patterns for all members; falling back to primary output only",
                        t);
            }
        }
    }

    @Inject(method = "unmount", at = @At("TAIL"))
    private void ae2tagcraft$unmountTagOutputMembers(NetworkCraftingProviders methods, CallbackInfo ci) {
        Map<IPatternDetails, List<AEKey>> extraByPattern = this.ae2tagcraft$extraKeys;
        if (extraByPattern == null || extraByPattern.isEmpty()) {
            this.ae2tagcraft$extraKeys = null;
            return;
        }
        NetworkCraftingProvidersAccessor accessor = (NetworkCraftingProvidersAccessor) methods;
        Map<AEKey, Object> craftableItems = accessor.ae2tagcraft$getCraftableItems();
        KeyCounter craftableItemsList = accessor.ae2tagcraft$getCraftableItemsList();
        for (Map.Entry<IPatternDetails, List<AEKey>> entry : extraByPattern.entrySet()) {
            IPatternDetails pattern = entry.getKey();
            for (AEKey key : entry.getValue()) {
                craftableItemsList.remove(key, 1L);
                craftableItems.computeIfPresent(key, (k, bucket) -> {
                    com.xing_yu_dragon.ae2tagcraft.ae2.CraftingProviderIndexSupport.removePattern(
                            bucket, com.xing_yu_dragon.ae2tagcraft.ae2.CraftingProviderIndexSupport.newPatternInfo(pattern, this));
                    return com.xing_yu_dragon.ae2tagcraft.ae2.CraftingProviderIndexSupport.isEmptyBucket(bucket)
                            ? null : bucket;
                });
            }
        }
        this.ae2tagcraft$extraKeys = null;
    }
}
