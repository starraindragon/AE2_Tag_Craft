package com.xing_yu_dragon.ae2tagcraft.client;

import appeng.client.gui.implementations.IOBusScreen;
import appeng.client.gui.me.crafting.SetStockAmountScreen;
import appeng.client.gui.AESubScreen;
import com.xing_yu_dragon.ae2tagcraft.mixin.CraftAmountScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** 只在客户端加载：把服务端返回的可转换标签列表显示为选择界面。 */
public final class ClientTagListHandler {

    private ClientTagListHandler() {
    }

    public static void handle(List<ResourceLocation> tags) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        if (screen instanceof CraftAmountScreenAccessor accessor && screen instanceof Screen parent) {
            int amount = accessor.ae2tagcraft$getAmountWidget().getIntValue().orElse(1);
            mc.setScreen(new TagRequestPickerScreen(parent, tags, amount));
        }
    }

    public static void handleConfig(int slot, String currentTag, List<ResourceLocation> tags) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        boolean deSlotSettings = screen != null && screen.getClass().getName()
                .equals("com.fish_dan_.data_energistics.client.screen.sanctum.InterfaceSlotSettingsScreen");
        if (screen instanceof SetStockAmountScreen || screen instanceof IOBusScreen || deSlotSettings) {
            Screen pickerParent = screen;
            if (deSlotSettings && screen instanceof AESubScreen<?, ?> subScreen) {
                // Data Sanctum 的设置子界面保存的是打开时的旧 key；选完标签后回到
                // 它的父界面，避免随后点 Save 把刚写入的标签配置覆盖回原物品。
                pickerParent = subScreen.getParent();
            }
            mc.setScreen(new TagRequestPickerScreen(pickerParent, tags, slot, currentTag));
        }
    }
}
