package com.xing_yu_dragon.ae2tagcraft.compat.de.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.GenericStack;
import com.xing_yu_dragon.ae2tagcraft.ae2.AETagKey;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedPatternDetails;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.Future;

/**
 * Data Energistics 自适应样板供应器（及挂有红石调谐的 AE2 样板供应器）会按
 * 样板的 primaryOutput 自动发起合成。标签产出样板的 primaryOutput 只是代表成员，
 * 这里改为按标签本身发起请求，让整个标签池语义保持一致。
 */
@Mixin(targets = "com.fish_dan_.data_energistics.ae2.patternprovider.RedstoneTuningAutoRequestHelper",
        remap = false)
public abstract class RedstoneTuningAutoRequestMixin {

    @Inject(method = "requestPrimaryOutputs", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ae2tagcraft$requestTagOutputs(ServerLevel level, IGrid grid, IActionSource actionSource,
                                                      List<IPatternDetails> patterns, CallbackInfo ci) {
        if (grid == null || actionSource == null || patterns == null || patterns.isEmpty()) {
            return;
        }
        boolean hasTagOutput = false;
        for (IPatternDetails pattern : patterns) {
            if (ae2tagcraft$tagOutput(pattern) != null) {
                hasTagOutput = true;
                break;
            }
        }
        if (!hasTagOutput) {
            return;
        }
        ci.cancel();

        ICraftingService craftingService = grid.getCraftingService();
        for (IPatternDetails pattern : patterns) {
            if (pattern == null) {
                continue;
            }
            GenericStack target = ae2tagcraft$tagOutput(pattern);
            if (target == null) {
                target = pattern.getPrimaryOutput();
            }
            if (target == null || target.what() == null || target.amount() <= 0L) {
                continue;
            }
            try {
                Future<ICraftingPlan> planFuture = craftingService.beginCraftingCalculation(
                        level, () -> actionSource, target.what(), Math.max(1L, target.amount()),
                        CalculationStrategy.CRAFT_LESS);
                MinecraftServer server = level.getServer();
                Thread.ofVirtual().name("data-energistics-redstone-auto-request").start(() -> {
                    try {
                        ICraftingPlan plan = planFuture.get();
                        if (plan == null || plan.simulation()) {
                            return;
                        }
                        server.execute(() -> craftingService.submitJob(plan, null, null, true, actionSource));
                    } catch (Exception ignored) {
                    }
                });
            } catch (Exception ignored) {
            }
        }
    }

    /**
     * 仅当标签产出是样板声明的第一个输出（即 DE 原逻辑使用的 primaryOutput 位置）时，
     * 才把请求目标从代表成员提升为标签。其它输出保持原样。
     */
    private static GenericStack ae2tagcraft$tagOutput(IPatternDetails pattern) {
        if (!(pattern instanceof TaggedPatternDetails tagged)) {
            return null;
        }
        List<GenericStack> outputs = tagged.getOutputs();
        if (outputs.isEmpty()) {
            return null;
        }
        GenericStack first = outputs.get(0);
        if (first == null || !(first.what() instanceof AETagKey) || first.amount() <= 0L) {
            return null;
        }
        return first;
    }
}
