package com.baimo.cosmiStat.util;

import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * PlaceholderUtil —— 集中式占位符管理器
 *
 * <p>功能：</p>
 * <ul>
 *   <li>统一注册所有占位符处理器</li>
 *   <li>支持多重嵌套递归解析</li>
 *   <li>公开内置占位符工具方法，供其他插件直接调用</li>
 * </ul>
 */
public class PlaceholderUtil {

    private static Plugin plugin;
    private static final Map<String, BiFunction<Player, String, String>> handlers = new HashMap<>();

    private static final PlaceholderExpansion expansion = new PlaceholderExpansion() {
        @Override public boolean canRegister()            { return true; }
        @Override public String getIdentifier()            { return plugin.getName().toLowerCase(); }
        @Override public String getAuthor()                { return String.join(" | ", plugin.getDescription().getAuthors()); }
        @Override public String getVersion()               { return plugin.getDescription().getVersion(); }

        @Override
        public String onPlaceholderRequest(Player player, String params) {
            if (params == null) return "";
            String key = params.contains("_") ? params.substring(0, params.indexOf('_')) : params;
            String args = params.contains("_") ? params.substring(params.indexOf('_') + 1) : "";
            BiFunction<Player, String, String> fn = handlers.get(key.toLowerCase());
            String result = (fn != null ? fn.apply(player, args) : "");
            return parseRecursive(player, result);
        }
    };

    /** 
     * 初始化：在插件 onEnable() 中调用一次。 
     * 自动注册 PAPI 扩展，并加载内置占位符。 
     */
    public static void initialize(Plugin pl) {
        plugin = pl;
        expansion.register();
        registerBuiltins();
    }

    /**
     * 注册一个占位符处理器。
     * @param key      占位符主键（不含 % 和 参数），如 "top"
     * @param resolver 处理逻辑 (player, args) → 返回字符串
     */
    public static void register(String key, BiFunction<Player, String, String> resolver) {
        handlers.put(key.toLowerCase(), resolver);
    }

    /**
     * 立即解析文本中的所有 %plugin_<...>% 占位符，支持多重嵌套。
     * @param player 可为 null，表示控制台
     * @param text   待解析文本
     * @return 完全展开后的文本
     */
    public static String parse(Player player, String text) {
        return parseRecursive(player, text);
    }

    // ================== 公共工具方法，供外部插件调用 ==================

    /**
     * 示例方法获取所有玩家积分并排序后，返回第 n 名的积分。
     * @param n 名次，从 1 开始
     * @return 积分，名次越界则返回 0
    public static int getPointsByRank(int n) {
        return DataManager.getPointsByRank(n);
    }
    **/

    /**
     * 示例方法返回第 n 名玩家的名称，并对名称中的占位符做递归解析。
     * @param player 用于嵌套解析时的上下文，允许为 null
     * @param n      名次，从 1 开始
     * @return 玩家名称或空字符串
    public static String getNameByRank(Player player, int n) {
        String name = DataManager.getNameByRank(n);
        return parseRecursive(player, name);
    }
    **/

    /**
     * 递归解析占位符，直到文本不再变化。
     * @param player 玩家，可为 null 表示控制台
     * @param text   原始包含 %...% 的文本
     * @return 最终解析结果
     */
    private static String parseRecursive(Player player, String text) {
        if (text == null) return "";
        String last, cur = text;
        do {
            last = cur;
            cur = PlaceholderAPI.setPlaceholders(player, last);
        } while (!cur.equals(last) && (cur.contains("%") || cur.contains("{")));
        return cur;
    }

    /**
     * 注册项目内置占位符
     * <p>下面所有示例均已注释，仅作模板说明。</p>
     */
    private static void registerBuiltins() {
        // …此处保留内置示例模板…
    }

    /**
     * 示例方法：供各功能模块在自己的 onEnable() 中调用，
     * 一次性注册该模块所有占位符处理器。
     *
     * <p>内部代码均以注释说明每一步作用，避免误解。</p>
     */
    public static void registerModulePlaceholders() {
        // 以下示例展示如何注册本模块的占位符，真实逻辑请替换注释中的内容
        /*
        // 注册玩家击杀数占位符 "%<id>_kills_<mobType>%"
        register("kills", (player, mobType) -> {
            // 1. 从你的模块管理类中获取该玩家对指定 mobType 的击杀数量
            //    例如：int count = KillManager.getKills(player.getName(), mobType);
            // 2. 将数字转换为字符串返回给 PAPI
            //    return String.valueOf(count);
            return "0"; // 占位：实际请替换为上面两行实现
        });

        // 注册玩家余额占位符 "%<id>_balance%"
        register("balance", (player, args) -> {
            // 1. 调用你的经济系统 API 获取玩家余额
            //    例如：double bal = EconomyAPI.getBalance(player.getName());
            // 2. 格式化为保留两位小数的字符串
            //    return String.format("%.2f", bal);
            return "0.00"; // 占位：实际请替换为上面两行实现
        });
        */
        // 如果还有其他占位符，如 level、rank 等，可继续用 register("key", resolver) 添加
    }

    /**
     * CosmiStat 插件占位符注册：total、list、以及动态属性名。
     * 在 CosmiStat onEnable() 和每次 reload 后调用，确保映射变动后占位符保持最新。
     */
    public static void registerCosmiStatPlaceholders(com.baimo.cosmiStat.CosmiStat cosPlugin) {
        // 先移除旧键，避免重复注册
        handlers.keySet().removeIf(k -> k.startsWith("cosmistat_") || k.equals("total") || k.equals("list"));

        // %cosmistat_total%
        register("total", (player, args) -> {
            if (player == null) return "0";
            return String.valueOf(cosPlugin.calculatePlayerStats(player).size());
        });

        // %cosmistat_list%
        register("list", (player, args) -> {
            if (player == null) return "";
            StringBuilder sb = new StringBuilder();
            cosPlugin.calculatePlayerStats(player).forEach((stat, val) -> {
                // 检查是否为百分比属性（以 "_%" 结尾）
                if (stat.endsWith("_%")) {
                    String baseStat = stat.substring(0, stat.length() - 2);
                    sb.append(baseStat).append(": ").append(val).append("%").append(", ");
                } else {
                    sb.append(stat).append(": ").append(val).append(", ");
                }
            });
            if (sb.length() > 2) sb.setLength(sb.length() - 2);
            return sb.toString();
        });

        // 动态属性：根据当前映射键注册  %cosmistat_<stat>% 和 %cosmistat_<stat>_percent%
        java.util.Set<String> statKeys = new java.util.HashSet<>();
        cosPlugin.getMappingManager().getAllMappings().values().forEach(map -> statKeys.addAll(map.keySet()));
        
        // 为每个属性注册两个占位符：一个用于平值，一个用于百分比
        statKeys.forEach(stat -> {
            String upperStat = stat.toUpperCase();
            String lowerStat = stat.toLowerCase();
            
            // 基本属性占位符 %cosmistat_<stat>%
            register(lowerStat, (player, args) -> {
                if (player == null) return "0";
                return String.valueOf(cosPlugin.calculatePlayerStats(player).getOrDefault(upperStat, 0.0));
            });
            
            // 百分比属性占位符 %cosmistat_<stat>_percent%
            register(lowerStat + "_percent", (player, args) -> {
                if (player == null) return "0";
                return String.valueOf(cosPlugin.calculatePlayerStats(player).getOrDefault(upperStat + "_%", 0.0));
            });
        });
        
        // 格式化占位符 %cosmistat_<stat>_formatted%
        statKeys.forEach(stat -> {
            String upperStat = stat.toUpperCase();
            String lowerStat = stat.toLowerCase();
            
            register(lowerStat + "_formatted", (player, args) -> {
                if (player == null) return "0";
                java.util.Map<String, Double> stats = cosPlugin.calculatePlayerStats(player);
                double flatValue = stats.getOrDefault(upperStat, 0.0);
                double percentValue = stats.getOrDefault(upperStat + "_%", 0.0);
                
                java.text.DecimalFormat df = new java.text.DecimalFormat("#.##");
                StringBuilder result = new StringBuilder();
                
                if (flatValue != 0) {
                    result.append(df.format(flatValue));
                }
                
                if (percentValue != 0) {
                    if (result.length() > 0) result.append(" + ");
                    result.append(df.format(percentValue)).append("%");
                }
                
                return result.length() > 0 ? result.toString() : "0";
            });
        });
        
    }
}
