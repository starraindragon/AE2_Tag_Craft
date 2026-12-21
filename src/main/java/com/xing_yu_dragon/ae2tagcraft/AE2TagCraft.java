package com.xing_yu_dragon.ae2tagcraft;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import appeng.api.stacks.AEKeyType;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeyType;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagKeys;
import com.xing_yu_dragon.ae2tagcraft.ae2.TagPatternComponents;
import com.xing_yu_dragon.ae2tagcraft.net.ConfigTagListPayload;
import com.xing_yu_dragon.ae2tagcraft.net.TagListPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AE2 Tag Craft —— 让 AE2 样板支持标签（tag）输入与产物。
 *
 * <p>规划中的能力：
 * <ul>
 *   <li>样板输入槽写标签：发货时从标签成员里凑量，一种不够自动换另一种；</li>
 *   <li>样板输出槽写标签：机器随机产出的每个成员都计入该标签池；</li>
 *   <li>合成计算按「可接受物品集合」匹配，保守规则 {@code T ⊆ S} 保证计划不会算错。</li>
 * </ul>
 */
@Mod(AE2TagCraft.MODID)
public class AE2TagCraft {

    public static final String MODID = "ae2_tagcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public AE2TagCraft(IEventBus modEventBus, ModContainer container) {
        TagPatternComponents.REGISTRY.register(modEventBus);
        modEventBus.addListener(this::registerKeyTypes);
        modEventBus.addListener(this::registerPayloads);
        LOGGER.info("[ae2_tagcraft] 已加载");
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TagListPayload.TYPE, TagListPayload.STREAM_CODEC, TagListPayload::handle);
        event.registrar("1").playToClient(ConfigTagListPayload.TYPE, ConfigTagListPayload.STREAM_CODEC,
                ConfigTagListPayload::handle);
    }

    private void registerKeyTypes(RegisterEvent event) {
        if (AEKeyType.REGISTRY_KEY.equals(event.getRegistryKey())) {
            event.register(AEKeyType.REGISTRY_KEY, TagKeyType.ID, () -> TagKeys.INSTANCE);
        }
    }
}
