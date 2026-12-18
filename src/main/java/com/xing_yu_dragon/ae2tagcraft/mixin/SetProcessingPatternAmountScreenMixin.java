package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.me.items.PatternEncodingTermScreen;
import appeng.client.gui.me.items.SetProcessingPatternAmountScreen;
import appeng.menu.SlotSemantics;
import com.xing_yu_dragon.ae2tagcraft.client.TagSelectionScreen;
import com.xing_yu_dragon.ae2tagcraft.client.TagSlotMemory;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * 在「设置数量」界面加一个「替换为标签物品」按钮（只对处理样板的输入槽显示）。
 */
@Mixin(SetProcessingPatternAmountScreen.class)
public abstract class SetProcessingPatternAmountScreenMixin {

    @Shadow
    private GenericStack currentStack;

    @Shadow
    private Consumer<GenericStack> setter;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2tagcraft$addReplaceWithTagButton(PatternEncodingTermScreen<?> parentScreen,
                                                     GenericStack currentStack,
                                                     Consumer<GenericStack> setter,
                                                     CallbackInfo ci) {
        if (!(currentStack.what() instanceof AEItemKey)) {
            return;
        }
        if (!SlotSemantics.PROCESSING_INPUTS.equals(TagSlotMemory.lastAmountSlotSemantic)
                && !SlotSemantics.PROCESSING_OUTPUTS.equals(TagSlotMemory.lastAmountSlotSemantic)) {
            return;
        }
        SetProcessingPatternAmountScreen<?> self = (SetProcessingPatternAmountScreen<?>) (Object) this;
        ((AEBaseScreenAccessor) (Object) this).ae2tagcraft$getWidgets().addButton(
                "ae2tagcraftReplaceWithTag",
                Component.translatable("ae2_tagcraft.button.replace_with_tag"),
                btn -> self.switchToScreen(new TagSelectionScreen(self, this.currentStack, this.setter)));
    }
}
