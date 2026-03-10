package com.baimo.cosmiStat;

import com.baimo.cosmiStat.command.CosmiStatCommand;
import com.baimo.cosmiStat.core.AttributeApplier;
import com.baimo.cosmiStat.core.MappingManager;
import com.baimo.cosmiStat.core.StatValue;
import com.baimo.cosmiStat.listener.CosmeticEventListener;
import com.baimo.cosmiStat.util.DebugUtil;
import com.baimo.cosmiStat.util.DebugUtil.LogLevel;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Map;
import java.util.UUID;
import com.baimo.cosmiStat.util.HMCReflectionUtil;
import com.baimo.cosmiStat.util.PlaceholderUtil;

public final class CosmiStat extends JavaPlugin {

    private static CosmiStat instance;

    private DebugUtil debug;
    private MappingManager mappingManager;
    private AttributeApplier attributeApplier;

    public static CosmiStat getInstance() {
        return instance;
    }

    public DebugUtil getDebug() {
        return debug;
    }

    public MappingManager getMappingManager() {
        return mappingManager;
    }

    public AttributeApplier getAttributeApplier() {
        return attributeApplier;
    }

    @Override
    public void onEnable() {
        instance = this;
        // 保存默认 config.yml
        saveDefaultConfig();
        FileConfiguration cfg = getConfig();
        LogLevel level = LogLevel.fromString(cfg.getString("debug-level", "INFO"), LogLevel.INFO);
        debug = new DebugUtil(this, level);

        // 初始化语言文件
        com.baimo.cosmiStat.util.MessageUtil.init(this);

        mappingManager = new MappingManager(this, debug);
        int files = mappingManager.reload();

        attributeApplier = new AttributeApplier(debug);

        // 事件监听器
        Bukkit.getPluginManager().registerEvents(new CosmeticEventListener(this), this);
        Bukkit.getPluginManager().registerEvents(new com.baimo.cosmiStat.listener.PlayerJoinListener(this), this);

        // 命令注册
        CosmiStatCommand cmd = new CosmiStatCommand(this);
        getCommand("cosmistat").setExecutor(cmd);
        getCommand("cosmistat").setTabCompleter(cmd);

        int refreshed = refreshOnlinePlayers();
        debug.info("CosmiStat 启动完成，加载映射文件 " + files + " 个，已刷新在线玩家 " + refreshed + " 人。");

        // PlaceholderAPI 扩展，使用 PlaceholderUtil
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            PlaceholderUtil.initialize(this);
            PlaceholderUtil.registerCosmiStatPlaceholders(this);
            debug.info("已注册 PlaceholderAPI 扩展 (PlaceholderUtil)");
        }
    }

    @Override
    public void onDisable() {
        // 移除所有属性
        Bukkit.getOnlinePlayers().forEach(p -> attributeApplier.removeAll(p.getUniqueId()));
        debug.info("插件已关闭，已移除所有玩家属性。");
    }

    /**
     * 根据当前在线玩家携带的时装刷新属性
     * @return 刷新玩家数量
     */
    public int refreshOnlinePlayers() {
        Bukkit.getOnlinePlayers().forEach(this::refreshPlayer);
        return Bukkit.getOnlinePlayers().size();
    }

    public void refreshPlayer(Player player) {
        if (player == null) return;
        // 移除旧属性
        attributeApplier.removeAll(player.getUniqueId());

        // 获取当前穿戴的所有时装
        Object user = HMCReflectionUtil.getUser(player.getUniqueId());
        if (user == null) return;

        java.util.Collection<?> cosmetics = HMCReflectionUtil.getCosmetics(user);
        for (Object cosmetic : cosmetics) {
            String cosId = HMCReflectionUtil.getCosmeticId(cosmetic);
            if (cosId != null) {
                applyCosmetic(player.getUniqueId(), cosId);
            }
        }
    }

    public void applyCosmetic(UUID uuid, String cosmeticId) {
        Map<String, StatValue> stats = mappingManager.getStats(cosmeticId);
        if (stats.isEmpty()) return;
        stats.forEach((stat, val) -> attributeApplier.apply(uuid, stat, cosmeticId, val.getValue(), val.isPercent()));
    }

    public void removeCosmetic(UUID uuid, String cosmeticId) {
        Map<String, StatValue> stats = mappingManager.getStats(cosmeticId);
        if (stats.isEmpty()) return;
        stats.keySet().forEach(stat -> attributeApplier.remove(uuid, stat, cosmeticId));
    }

    /**
     * 计算玩家所有由本插件映射得到的属性总值
     * 注意：此方法分别累加平值和百分比，返回的是最终计算结果
     */
    public Map<String, Double> calculatePlayerStats(Player player) {
        // 分别存储平值和百分比
        java.util.Map<String, Double> flatValues = new java.util.HashMap<>();
        java.util.Map<String, Double> percentValues = new java.util.HashMap<>();

        Object user = HMCReflectionUtil.getUser(player.getUniqueId());
        if (user == null) return flatValues; // 如果用户无效，返回空Map

        java.util.Collection<?> cosmetics = HMCReflectionUtil.getCosmetics(user);
        for (Object cosmetic : cosmetics) {
            String cosId = HMCReflectionUtil.getCosmeticId(cosmetic);
            mappingManager.getStats(cosId).forEach((stat, val) -> {
                if (val.isPercent()) {
                    percentValues.merge(stat, val.getValue(), Double::sum);
                } else {
                    flatValues.merge(stat, val.getValue(), Double::sum);
                }
            });
        }
        
        // 合并结果，百分比值添加%后缀
        java.util.Map<String, Double> result = new java.util.HashMap<>(flatValues);
        percentValues.forEach((stat, val) -> {
            String percentStat = stat + "_%";
            result.put(percentStat, val);
        });
        
        return result;
    }

    /**
     * 向 sender 发送目标玩家属性列表
     */
    public void sendStatList(Player target, org.bukkit.command.CommandSender sender) {
        // 根据时装分组统计

        Object user = com.baimo.cosmiStat.util.HMCReflectionUtil.getUser(target.getUniqueId());
        if (user == null) {
            com.baimo.cosmiStat.util.MessageUtil.send(sender, "error.invalid-user");
            return;
        }

        java.util.Collection<?> cosmetics = com.baimo.cosmiStat.util.HMCReflectionUtil.getCosmetics(user);
        java.text.DecimalFormat df = new java.text.DecimalFormat("#.##");

        int totalMods = 0;

        com.baimo.cosmiStat.util.MessageUtil.send(sender, "list.header", java.util.Map.of(
                "player", target.getName(),
                "total", String.valueOf(totalMods)));
        for (Object cosmetic : cosmetics) {
            String cosId = com.baimo.cosmiStat.util.HMCReflectionUtil.getCosmeticId(cosmetic);
            java.util.Map<String, StatValue> stats = mappingManager.getStats(cosId);
            if (stats.isEmpty()) continue;

            com.baimo.cosmiStat.util.MessageUtil.send(sender, "list.cosmetic", java.util.Map.of("cosmetic", cosId));
            for (var entry : stats.entrySet()) {
                double v = entry.getValue().getValue();
                boolean percent = entry.getValue().isPercent();
                String displayVal = percent ? df.format(v) + "%" : df.format(v);
                com.baimo.cosmiStat.util.MessageUtil.send(sender, "list.entry", java.util.Map.of(
                        "stat", entry.getKey(), "value", displayVal));
                totalMods++;
            }
        }

    }
}
