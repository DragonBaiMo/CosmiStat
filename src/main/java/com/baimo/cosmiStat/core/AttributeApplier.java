package com.baimo.cosmiStat.core;

import com.baimo.cosmiStat.util.DebugUtil;
import io.lumine.mythic.lib.api.player.EquipmentSlot;
import io.lumine.mythic.lib.api.player.MMOPlayerData;
import io.lumine.mythic.lib.api.stat.modifier.StatModifier;
import io.lumine.mythic.lib.player.modifier.ModifierSource;
import io.lumine.mythic.lib.player.modifier.ModifierType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * 对 MythicLib 属性修饰符的封装操作。
 */
public class AttributeApplier {

    private static final String MOD_PREFIX = "CosmiStat_";
    private final DebugUtil debug;

    /** 百分比修饰符类型，仅使用 ADDITIVE_MULTIPLIER */
    private static final ModifierType PERCENT_TYPE = ModifierType.ADDITIVE_MULTIPLIER;

    /** 默认 keyId（向后兼容旧接口） */
    public static final String DEFAULT_KEY = "DEFAULT";

    public AttributeApplier(DebugUtil debug) {
        this.debug = debug;
    }

    private static String modifierId(String stat, String keyId) {
        return MOD_PREFIX + keyId + "_" + stat.toUpperCase();
    }

    /**
     * 为玩家应用属性修饰符（带 keyId，支持百分比/平值）
     * @param uuid 玩家 UUID
     * @param stat 属性名（如 HEALTH、STRENGTH 等）
     * @param keyId 唯一键，用于区分不同来源（如时装 ID）
     * @param value 数值，百分比时直接传入百分数值（如 10.0 表示 10%）
     * @param percent 是否为百分比
     */
    public void apply(UUID uuid, String stat, String keyId, double value, boolean percent) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return;

        MMOPlayerData data = MMOPlayerData.get(uuid);
        String statUpper = stat.toUpperCase();
        
        // 安全：先清理本插件在该 stat + keyId 下的同类型遗留，避免混合乘区
        cleanupSameChannel(data, statUpper, keyId, percent);

        StatModifier modifier = new StatModifier(
                modifierId(statUpper, keyId),
                statUpper,
                value,
                percent ? PERCENT_TYPE : ModifierType.FLAT,
                EquipmentSlot.OTHER,
                ModifierSource.OTHER
        );

        try {
            data.getStatMap().getInstance(statUpper).registerModifier(modifier);
            if (debug != null) {
                debug.debug("为玩家 " + player.getName() + " 应用属性[" + keyId + "] " + stat + "=" + (percent ? value + "%" : value));
            }
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().contains("Modifier is already applied")) {
                // 如果修饰符已存在，先强制清理然后重新添加
                if (debug != null) {
                    debug.debug("检测到重复修饰符，强制清理后重新添加: " + modifierId(statUpper, keyId));
                }
                data.getStatMap().getInstance(statUpper).removeIf(modifierId(statUpper, keyId)::equals);
                data.getStatMap().getInstance(statUpper).registerModifier(modifier);
            } else {
                throw e; // 重新抛出其他异常
            }
        }
    }
    
    /** 清理同一 stat+keyId 下本插件产生的同通道修饰符，防止遗留叠加 */
    private void cleanupSameChannel(MMOPlayerData data, String statUpper, String keyId, boolean percent) {
        String id = modifierId(statUpper, keyId);
        String prefix = MOD_PREFIX + keyId + "_";
        
        // 一次性清理所有相关的修饰符，包括相同ID和相同前缀的
        data.getStatMap().getInstance(statUpper).removeIf(key -> 
                key.equals(id) || (key.startsWith(prefix) && key.contains("_" + statUpper))
        );
    }

    /** 兼容旧接口：默认 keyId */
    public void apply(UUID uuid, String stat, double value) {
        apply(uuid, stat, DEFAULT_KEY, value, false);
    }

    public void apply(UUID uuid, String stat, double value, boolean percent) {
        apply(uuid, stat, DEFAULT_KEY, value, percent);
    }

    /**
     * 私有方法：根据给定的 key 过滤条件，删除所有匹配的修饰符，并统一更新属性
     * @param data      玩家数据对象
     * @param keyFilter 判断是否删除的 key 过滤器
     */
    private void removeModifiers(MMOPlayerData data, Predicate<String> keyFilter) {
        data.getStatMap().getInstances().forEach(instance -> {
            instance.removeIf(keyFilter);
        });
        
        // 异步延迟更新，避免与其他插件的属性更新逻辑冲突
        Bukkit.getScheduler().runTask(
            Bukkit.getPluginManager().getPlugin("CosmiStat"),
            () -> data.getStatMap().updateAll()
        );
    }
    
    /**
     * 移除单个属性修饰符（指定 keyId）
     */
    public void remove(UUID uuid, String stat, String keyId) {
        MMOPlayerData data = MMOPlayerData.get(uuid);
        String statUpper = stat.toUpperCase();
        String id = modifierId(statUpper, keyId);
        data.getStatMap().getInstance(statUpper).removeIf(id::equals);
        
        // 异步延迟更新，避免与其他插件的属性更新逻辑冲突
        Bukkit.getScheduler().runTask(
            Bukkit.getPluginManager().getPlugin("CosmiStat"),
            () -> data.getStatMap().updateAll()
        );
    }
    
    /**
     * 移除所有由本插件添加的属性（所有 keyId）
     */
    public void removeAll(UUID uuid) {
        MMOPlayerData data = MMOPlayerData.get(uuid);
        removeModifiers(data, key -> key.startsWith(MOD_PREFIX));
    }
    
    /**
     * 移除指定 keyId 对应的所有修饰符
     */
    public void removeKey(UUID uuid, String keyId) {
        MMOPlayerData data = MMOPlayerData.get(uuid);
        String prefix = MOD_PREFIX + keyId + "_";
        removeModifiers(data, key -> key.startsWith(prefix));
    }
    
    /**
     * 移除指定 stat 对应的所有修饰符
     */
    public void removeStat(UUID uuid, String stat) {
        MMOPlayerData data = MMOPlayerData.get(uuid);
        String statUpper = stat.toUpperCase();
        removeModifiers(data, key -> key.startsWith(MOD_PREFIX) && key.endsWith("_" + statUpper));
    }

}