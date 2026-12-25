package com.xing_yu_dragon.ae2tagcraft.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 读取当前鼠标悬停的槽位，用于记录「设置数量」界面打开时对应的是哪个语义的槽位。
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {

    @Accessor("hoveredSlot")
    Slot ae2tagcraft$getHoveredSlot();

    @Accessor("leftPos")
    int ae2tagcraft$getLeftPos();

    @Accessor("topPos")
    int ae2tagcraft$getTopPos();

    @Accessor("imageWidth")
    int ae2tagcraft$getImageWidth();

    @Accessor("imageHeight")
    int ae2tagcraft$getImageHeight();

    @Invoker("findSlot")
    Slot ae2tagcraft$findSlot(double mouseX, double mouseY);

    @Accessor("menu")
    AbstractContainerMenu ae2tagcraft$getMenu();
}
