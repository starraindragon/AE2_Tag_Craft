package com.xing_yu_dragon.ae2tagcraft.compat.advancedae_support;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.crafting.pattern.AECraftingPattern;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedMolecularPatternDetails;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class QuantumCrafterCompat {

    private QuantumCrafterCompat() {
    }

    public static IPatternDetails decodePattern(ItemStack stack, Level level) {
        IPatternDetails details = PatternDetailsHelper.decodePattern(stack, level);
        if (details instanceof TaggedMolecularPatternDetails tagged
                && tagged.base() instanceof AECraftingPattern base) {
            return new TaggedAECraftingPattern(base, tagged.data(), level);
        }
        return details;
    }
}
