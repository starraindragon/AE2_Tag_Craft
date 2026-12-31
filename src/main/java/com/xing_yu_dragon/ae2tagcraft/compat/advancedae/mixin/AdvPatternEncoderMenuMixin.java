package com.xing_yu_dragon.ae2tagcraft.compat.advancedae.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.menu.AEBaseMenu;
import appeng.menu.slot.OutputSlot;
import appeng.menu.slot.RestrictedInputSlot;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternData;
import com.xing_yu_dragon.ae2tagcraft.ae2.TaggedPatternDetails;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.pedroksl.advanced_ae.common.patterns.AdvPatternDetailsEncoder;
import net.pedroksl.advanced_ae.gui.AdvPatternEncoderMenu;
import net.pedroksl.advanced_ae.network.packet.AdvPatternEncoderPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashMap;

@Mixin(value = AdvPatternEncoderMenu.class, remap = false)
public abstract class AdvPatternEncoderMenuMixin {

    @Shadow
    @Final
    private RestrictedInputSlot inputSlot;

    @Shadow
    @Final
    private OutputSlot outputSlot;

    @org.spongepowered.asm.mixin.Unique
    private TagPatternData ae2tagcraft$pendingPatternData;

    @Inject(method = "decodeInputPattern", at = @At("HEAD"), cancellable = true)
    private void ae2tagcraft$decodeTaggedProcessingPattern(CallbackInfo ci) {
        ItemStack stack = this.inputSlot.getItem();
        if (stack.isEmpty()) {
            return;
        }
        AEBaseMenu self = (AEBaseMenu) (Object) this;
        IPatternDetails details = PatternDetailsHelper.decodePattern(stack, self.getPlayer().level());
        if (!(details instanceof TaggedPatternDetails tagged)
                || !(tagged.base() instanceof AEProcessingPattern processing)) {
            return;
        }

        LinkedHashMap<AEKey, Direction> dirMap = new LinkedHashMap<>();
        for (GenericStack input : processing.getSparseInputs()) {
            if (input != null && !dirMap.containsKey(input.what())) {
                dirMap.put(input.what(), null);
            }
        }

        ItemStack advanced = AdvPatternDetailsEncoder.encodeProcessingPattern(
                processing.getSparseInputs(), processing.getSparseOutputs(), dirMap);
        TagPatternData data = stack.get(TagPatternComponents.TAG_PATTERN.get());
        if (data != null) {
            advanced.set(TagPatternComponents.TAG_PATTERN.get(), data);
        }
        this.outputSlot.set(advanced);
        if (self.getPlayer() instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new AdvPatternEncoderPacket(dirMap));
        }
        ci.cancel();
    }

    @Inject(method = "update", at = @At("HEAD"))
    private void ae2tagcraft$captureTagData(AEKey key, Direction direction, CallbackInfo ci) {
        ItemStack output = this.outputSlot.getItem();
        this.ae2tagcraft$pendingPatternData = output.isEmpty()
                ? null
                : output.get(TagPatternComponents.TAG_PATTERN.get());
    }

    @Inject(method = "update", at = @At("RETURN"))
    private void ae2tagcraft$restoreTagData(AEKey key, Direction direction, CallbackInfo ci) {
        TagPatternData data = this.ae2tagcraft$pendingPatternData;
        this.ae2tagcraft$pendingPatternData = null;
        if (data == null) {
            return;
        }
        ItemStack output = this.outputSlot.getItem();
        if (!output.isEmpty()) {
            output.set(TagPatternComponents.TAG_PATTERN.get(), data);
        }
    }
}
