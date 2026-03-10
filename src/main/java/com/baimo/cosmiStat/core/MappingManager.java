package com.baimo.cosmiStat.core;

import com.baimo.cosmiStat.util.DebugUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.*;

/**
 * 负责加载、缓存 <时装ID, 属性映射> 关系。
 */
public class MappingManager {

    private final Plugin plugin;
    private final DebugUtil debug;

    // cosId -> (statName -> StatValue)
    private Map<String, Map<String, StatValue>> mappings = new HashMap<>();

    private final File mappingFolder;

    public MappingManager(Plugin plugin, DebugUtil debug) {
        this.plugin = plugin;
        this.debug = debug;
        this.mappingFolder = new File(plugin.getDataFolder(), "cosmetic-stats");
        ensureFolder();
    }

    /**
     * 检查/创建目录
     */
    private void ensureFolder() {
        if (!mappingFolder.exists()) {
            if (mappingFolder.mkdirs()) {
                debug.info("已创建映射目录: " + mappingFolder.getPath());

                // 复制 jar 内默认示例文件到新目录，方便用户参考
                String[] defaults = {"_example.yml"};
                for (String name : defaults) {
                    try {
                        plugin.saveResource("cosmetic-stats/" + name, false);
                        debug.info("已复制默认映射文件: " + name);
                    } catch (IllegalArgumentException ex) {
                        // 资源不存在时忽略
                        debug.warn("未找到默认映射资源 cosmetic-stats/" + name + "，跳过复制。");
                    }
                }
            }
        }
    }

    /**
     * 重新加载所有映射文件
     * @return 加载成功的文件数
     */
    public int reload() {
        mappings.clear();
        ensureFolder();

        File[] files = mappingFolder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) return 0;

        int loaded = 0;
        for (File file : files) {
            try {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                ConfigurationSection rootSec = yaml.getConfigurationSection("mappings");
                if (rootSec == null) {
                    debug.warn("文件 " + file.getName() + " 缺少 mappings 节点，已跳过。");
                    continue;
                }

                for (String cosId : rootSec.getKeys(false)) {
                    ConfigurationSection cosSec = rootSec.getConfigurationSection(cosId);
                    if (cosSec == null) continue;
                    Map<String, StatValue> statMap = mappings.computeIfAbsent(cosId, k -> new HashMap<>());
                    for (String statKey : cosSec.getKeys(false)) {
                        String rawVal = cosSec.getString(statKey);
                        if (rawVal == null) continue;
                        StatValue sv = parseRawValue(rawVal);
                        if (sv == null) {
                            debug.warn("文件 " + file.getName() + " 中 " + cosId + ":" + statKey + " 数值解析失败: " + rawVal);
                            continue;
                        }
                        statMap.put(statKey.toUpperCase(Locale.ROOT), sv);
                    }
                }
                loaded++;
            } catch (Exception ex) {
                debug.error("加载映射文件失败: " + file.getName(), ex);
            }
        }
        debug.info("映射加载完毕，共加载 " + loaded + " 个文件，包含 " + mappings.size() + " 个时装ID。");
        return loaded;
    }

    /**
     * 解析原始值字符串为 StatValue 对象
     * 格式：
     * - "10%" -> StatValue(10.0, true) 百分比值
     * - "10" -> StatValue(10.0, false) 平值
     */
    private StatValue parseRawValue(String raw) {
        raw = raw.trim();
        try {
            if (raw.endsWith("%")) {
                // 直接解析为百分数值，不再除以 100
                double percent = Double.parseDouble(raw.substring(0, raw.length() - 1));
                return new StatValue(percent, true);
            } else {
                double flat = Double.parseDouble(raw);
                return new StatValue(flat, false);
            }
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * 根据时装 ID 获取属性映射
     */
    public Map<String, StatValue> getStats(String cosmeticId) {
        return mappings.getOrDefault(cosmeticId, Collections.emptyMap());
    }

    public Map<String, Map<String, StatValue>> getAllMappings() {
        return Collections.unmodifiableMap(mappings);
    }

    /**
     * 异步线程中调用，与主线程隔离 IO
     */
    public int reloadSync() {
        return reload();
    }
}