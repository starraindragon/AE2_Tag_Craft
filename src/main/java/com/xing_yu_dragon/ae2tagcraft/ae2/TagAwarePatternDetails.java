package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Common tag capabilities exposed by tag-aware pattern wrappers. Optional-mod
 * compatibility wrappers can implement this without being a concrete
 * {@link TaggedPatternDetails} subclass.
 */
public interface TagAwarePatternDetails {

    boolean ae2tagcraft$hasTagOutputs();

    @Nullable
    GenericStack ae2tagcraft$resolveOutput(GenericStack out, List<AEKey> demandKeys);
}
