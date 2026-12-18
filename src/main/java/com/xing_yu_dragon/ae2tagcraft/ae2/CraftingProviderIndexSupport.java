package com.xing_yu_dragon.ae2tagcraft.ae2;

import appeng.api.crafting.IPatternDetails;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

/**
 * 用反射访问 AE2 私有的 ProviderState 索引结构（PatternsForKey / PatternInfo），
 * 只用于把带标签输出的样板额外登记到标签各个成员键下。
 */
public final class CraftingProviderIndexSupport {

    private static Constructor<?> patternsForKeyCtor;
    private static Constructor<?> patternInfoCtor;
    private static Field patternsField;
    private static Field needsSortingField;

    private CraftingProviderIndexSupport() {
    }

    private static void init() {
        if (patternsForKeyCtor != null) {
            return;
        }
        try {
            Class<?> patternsForKeyClass = Class.forName(
                    "appeng.me.service.helpers.NetworkCraftingProviders$PatternsForKey");
            Class<?> patternInfoClass = Class.forName(
                    "appeng.me.service.helpers.NetworkCraftingProviders$PatternInfo");
            Class<?> providerStateClass = Class.forName(
                    "appeng.me.service.helpers.NetworkCraftingProviders$ProviderState");
            patternsForKeyCtor = patternsForKeyClass.getDeclaredConstructor();
            patternsForKeyCtor.setAccessible(true);
            patternInfoCtor = patternInfoClass.getDeclaredConstructor(IPatternDetails.class, providerStateClass);
            patternInfoCtor.setAccessible(true);
            patternsField = patternsForKeyClass.getDeclaredField("patterns");
            patternsField.setAccessible(true);
            needsSortingField = patternsForKeyClass.getDeclaredField("needsSorting");
            needsSortingField.setAccessible(true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unexpected AE2 NetworkCraftingProviders structure", e);
        }
    }

    public static Object newBucket() {
        init();
        try {
            return patternsForKeyCtor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create AE2 pattern bucket", e);
        }
    }

    public static Object newPatternInfo(IPatternDetails pattern, Object providerState) {
        init();
        try {
            return patternInfoCtor.newInstance(pattern, providerState);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create AE2 pattern info", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static void addPattern(Object bucket, Object patternInfo) {
        try {
            ((java.util.Set<Object>) patternsField.get(bucket)).add(patternInfo);
            needsSortingField.setBoolean(bucket, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to add AE2 pattern index entry", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static void removePattern(Object bucket, Object patternInfo) {
        try {
            ((java.util.Set<Object>) patternsField.get(bucket)).remove(patternInfo);
            needsSortingField.setBoolean(bucket, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to remove AE2 pattern index entry", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static boolean isEmptyBucket(Object bucket) {
        try {
            return ((java.util.Set<Object>) patternsField.get(bucket)).isEmpty();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to inspect AE2 pattern bucket", e);
        }
    }
}
