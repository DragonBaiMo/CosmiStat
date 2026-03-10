package com.baimo.cosmiStat.util;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.UUID;
import java.util.Collection;

/**
 * HMCCosmetics 反射辅助工具。
 * <p>
 * 仅在运行环境已安装 HMCCosmetics 插件时才会成功解析，
 * 否则所有方法均安全返回 null 或空集合，保证不抛异常。
 */
public final class HMCReflectionUtil {

    private static Class<?> apiClass;
    private static Method getUserMethod;
    private static Method userGetCosmeticsMethod;
    private static Method cosmeticGetIdMethod;
    private static boolean initialized = false;

    private HMCReflectionUtil() {
    }

    private static void init() {
        if (initialized) return;
        initialized = true;
        try {
            apiClass = Class.forName("com.hibiscusmc.hmccosmetics.api.HMCCosmeticsAPI");
            getUserMethod = apiClass.getMethod("getUser", UUID.class);

            // 尝试通过示例用户获取方法引用，若失败则在调用处兜底
            Class<?> userClass = Class.forName("com.hibiscusmc.hmccosmetics.user.CosmeticUser");
            userGetCosmeticsMethod = userClass.getMethod("getCosmetics");

            Class<?> cosmeticClass = Class.forName("com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic");
            cosmeticGetIdMethod = cosmeticClass.getMethod("getId");
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            // 环境中不存在 HMCCosmetics，保持成员为 null
        }
    }

    /**
     * 通过 UUID 获取用户对象。
     *
     * @param uuid 玩家 UUID
     * @return 用户对象或 null
     */
    public static Object getUser(UUID uuid) {
        init();
        if (getUserMethod == null) return null;
        try {
            return getUserMethod.invoke(null, uuid);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取用户当前穿戴的 Cosmetic 列表。
     *
     * @param user 用户对象
     * @return 时装集合，若失败返回空集合
     */
    @SuppressWarnings("unchecked")
    public static Collection<?> getCosmetics(Object user) {
        init();
        if (user == null || userGetCosmeticsMethod == null) return Collections.emptyList();
        try {
            return (Collection<?>) userGetCosmeticsMethod.invoke(user);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /**
     * 获取 Cosmetic 的唯一 ID。
     *
     * @param cosmetic Cosmetic 对象
     * @return ID 字符串，失败则返回 null
     */
    public static String getCosmeticId(Object cosmetic) {
        init();
        if (cosmetic == null || cosmeticGetIdMethod == null) return null;
        try {
            return (String) cosmeticGetIdMethod.invoke(cosmetic);
        } catch (Exception e) {
            return null;
        }
    }
} 