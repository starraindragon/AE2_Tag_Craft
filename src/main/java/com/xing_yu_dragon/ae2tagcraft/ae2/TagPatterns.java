package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.crafting.pattern.EncodedPatternItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * 把带标签组件的 AE2 样板包装成 {@link TaggedPatternDetails}。
 */
public final class TagPatterns {

    private TagPatterns() {
    }

    private static TaggedPatternDetails create(IPatternDetails base, TagPatternData data) {
        if (base instanceof IMolecularAssemblerSupportedPattern) {
            return new TaggedMolecularPatternDetails(base, data);
        }
        return new TaggedPatternDetails(base, data);
    }

    public static IPatternDetails wrap(AEItemKey what, Level level) {
        if (what == null || level == null) {
            return null;
        }
        TagPatternData data = what.get(TagPatternComponents.TAG_PATTERN.get());
        if (data == null || data.isEmpty()) {
            return null;
        }
        Item item = what.getItem();
        if (!(item instanceof EncodedPatternItem<?> encoded)) {
            return null;
        }
        IPatternDetails base = encoded.decode(what, level);
        if (base == null) {
            return null;
        }
        // encoded.decode 本身已被 EncodedPatternItemMixin 包装过，避免重复包装
        if (base instanceof TaggedPatternDetails) {
            return base;
        }
        return create(base, data);
    }

    /** 对已经解出来的原生样板再包一层（避免重复包装）。 */
    public static IPatternDetails wrapDecoded(AEItemKey what, IPatternDetails base) {
        if (what == null || base == null || base instanceof TaggedPatternDetails) {
            return null;
        }
        TagPatternData data = what.get(TagPatternComponents.TAG_PATTERN.get());
        if (data == null || data.isEmpty()) {
            return null;
        }
        return create(base, data);
    }
}
