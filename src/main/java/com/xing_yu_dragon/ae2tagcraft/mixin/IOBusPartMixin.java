package com.xing_yu_dragon.ae2tagcraft.mixin;

import appeng.api.stacks.AEKey;
import appeng.parts.automation.IOBusPart;
import appeng.util.prioritylist.IPartitionList;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagAwarePartitionList;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagConfigKeys;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** Import Bus 的标签配置槽：原版过滤器之外同时接受标签成员。 */
@Mixin(IOBusPart.class)
public abstract class IOBusPartMixin {

    @Inject(method = "getFilter", at = @At("RETURN"), cancellable = true)
    private void ae2tagcraft$includeTagConfigs(CallbackInfoReturnable<IPartitionList> cir) {
        IOBusPart self = (IOBusPart) (Object) this;
        // 只兼容 AE2 原版输入总线；AdvancedAE 的总线物品不接入标签过滤。
        if (self.getClass().getName().startsWith("net.pedroksl.advanced_ae.")) {
            return;
        }
        List<ResourceLocation> tags = new ArrayList<>();
        for (AEKey key : self.getConfig().keySet()) {
            ResourceLocation tag = TagConfigKeys.tagOf(key);
            if (tag != null && !tags.contains(tag)) {
                tags.add(tag);
            }
        }
        if (!tags.isEmpty()) {
            cir.setReturnValue(new TagAwarePartitionList(cir.getReturnValue(), tags));
        }
    }
}
