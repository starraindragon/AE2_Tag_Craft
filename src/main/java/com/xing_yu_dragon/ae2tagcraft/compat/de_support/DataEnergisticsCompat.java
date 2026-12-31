package com.xing_yu_dragon.ae2tagcraft.compat.de_support;

import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;

import java.lang.reflect.Method;

/**
 * Data Energistics 兼容层的反射适配入口。
 *
 * <p>本类刻意不引用任何 Data Energistics 类型，因此未安装该模组时也能正常加载。
 * 真正的可选 Mixin、界面和库存适配都放在 {@code compat.de} 包；这里只负责两类
 * 需要在通用 AE2 Mixin 中调用的最小判断。本类必须位于 Mixin 包之外，否则核心
 * Mixin 直接引用它会触发 Mixin 的 mixin-package 限制。</p>
 */
public final class DataEnergisticsCompat {

    private DataEnergisticsCompat() {
    }

    /**
     * 读取 Data Energistics 虚拟完成 Mixin 的私有状态：当前是否是在处理
     * 「完成但无输出」的虚拟完成，此时原版 insert 的 Requester 交付应被跳过。
     */
    public static boolean skipsRequesterInsertion(Object craftingCpuLogic) {
        try {
            for (var field : craftingCpuLogic.getClass().getDeclaredFields()) {
                if (field.getName().endsWith("skipRequesterInsertion")) {
                    field.setAccessible(true);
                    return field.getBoolean(craftingCpuLogic);
                }
            }
            return false;
        } catch (ReflectiveOperationException | SecurityException e) {
            return false;
        }
    }

    /**
     * Data Energistics 在 CraftAmountMenu.confirm 中通过包装 planJob 把数量模式复制到
     * 确认界面。标签的「仅合成缺少数量」由本模组接管时绕过了该包装，这里补上同样的状态复制。
     * 未安装 Data Energistics 时方法不存在，静默忽略。
     */
    public static void copyQuantityMode(CraftAmountMenu source, CraftConfirmMenu target) {
        try {
            Method getter = source.getClass().getMethod("data_energistics$quantityMode");
            Object mode = getter.invoke(source);
            if (mode == null) {
                return;
            }
            Method setter = target.getClass().getMethod("data_energistics$setQuantityMode", mode.getClass());
            setter.invoke(target, mode);
        } catch (ReflectiveOperationException | SecurityException ignored) {
            // Not installed, or the optional mod's internal API changed.
        }
    }
}
