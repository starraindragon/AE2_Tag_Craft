package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.AEBaseMenu;
import com.xing_yu_dragon.ae2tagcraft.mixin.AEBaseMenuInvoker;
import com.xing_yu_dragon.ae2tagcraft.mc.ItemTagMembers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** 非终端请求宿主（Interface / Export Bus）共用的标签候选列表计算与网络访问辅助。 */
public final class TagRequestSupport {

    private TagRequestSupport() {
    }

    /** 当前具体物品所属、且网络内能（按标签产出样板）直接产出的标签。 */
    public static List<ResourceLocation> producibleTags(ICraftingService craftingService, Item item) {
        List<ResourceLocation> result = new ArrayList<>();
        for (ResourceLocation tagId : ItemTagMembers.tagsContaining(item)) {
            if (isProducible(craftingService, tagId)) {
                result.add(tagId);
            }
        }
        return result;
    }

    /**
     * 自动请求宿主配置槽的候选标签：该物品所属的全部标签。
     * 配置标签不要求网络里已经有能合成它的样板——Export Bus 可以直接从存量导出，
     * Interface 也可以先配置好再按库存/后续样板工作。
     */
    public static List<ResourceLocation> allTags(Item item) {
        return ItemTagMembers.tagsContaining(item);
    }

    /**
     * 装了合成卡时，自动请求宿主只应列出“能合成”的标签。
     * 标签请求只要求任意一个成员被接受，所以只要该标签有任意一个成员存在合成样板即可。
     */
    public static List<ResourceLocation> craftableTags(ICraftingService craftingService, Item item) {
        List<ResourceLocation> result = new ArrayList<>();
        for (ResourceLocation tagId : ItemTagMembers.tagsContaining(item)) {
            if (isCraftable(craftingService, tagId)) {
                result.add(tagId);
            }
        }
        return result;
    }

    public static boolean isCraftable(ICraftingService craftingService, ResourceLocation tagId) {
        for (Item item : ItemTagMembers.members(tagId)) {
            AEItemKey key = AEItemKey.of(item);
            if (key != null && !craftingService.getCraftingFor(key).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static boolean isProducible(ICraftingService craftingService, ResourceLocation tagId) {
        Collection<Item> targetMembers = ItemTagMembers.members(tagId);
        if (targetMembers.isEmpty()) {
            return false;
        }
        for (Item item : targetMembers) {
            AEItemKey key = AEItemKey.of(item);
            if (key == null) {
                continue;
            }
            for (IPatternDetails details : craftingService.getCraftingFor(key)) {
                if (!(details instanceof TagAwarePatternDetails tagged) || !tagged.ae2tagcraft$hasTagOutputs()) {
                    continue;
                }
                for (GenericStack out : details.getOutputs()) {
                    if (out != null && out.what() instanceof AETagKey outTag) {
                        Collection<Item> outMembers = ItemTagMembers.members(outTag.tagId());
                        if (!outMembers.isEmpty() && targetMembers.containsAll(outMembers)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    @Nullable
    public static appeng.api.networking.IGrid grid(AEBaseMenu menu) {
        var host = ((AEBaseMenuInvoker) (Object) menu).ae2tagcraft$getActionHost();
        if (host != null && host.getActionableNode() != null) {
            return host.getActionableNode().getGrid();
        }
        return null;
    }

    @Nullable
    public static ResourceLocation tagOfKey(@Nullable AEKey key) {
        return TagConfigKeys.tagOf(key);
    }
}
