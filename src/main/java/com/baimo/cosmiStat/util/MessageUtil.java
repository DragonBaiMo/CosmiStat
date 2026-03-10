package com.baimo.cosmiStat.util;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 语言文件读取 & 占位符替换工具
 */
public class MessageUtil {

    private static FileConfiguration lang;
    private static Plugin plugin;

    public static void init(Plugin pl) {
        plugin = pl;
        File langFile = new File(pl.getDataFolder(), "lang.yml");
        if (!langFile.exists()) {
            pl.saveResource("lang.yml", false);
        }
        lang = YamlConfiguration.loadConfiguration(langFile);
    }

    /** 热重载 */
    public static void reload() {
        init(plugin);
    }

    public static void send(CommandSender sender, String path, Map<String, String> placeholders) {
        if (lang == null) return;
        String msg = lang.getString(path);
        if (msg == null) return;
        if (placeholders != null) {
            for (Map.Entry<String, String> e : placeholders.entrySet()) {
                msg = msg.replace("{" + e.getKey() + "}", e.getValue());
            }
        }
        msg = ColorUtil.translateColors(msg);
        if (sender instanceof Player) {
            msg = PlaceholderAPI.setPlaceholders((Player) sender, msg);
        }
        sender.sendMessage(msg);
    }

    public static void send(CommandSender sender, String path) {
        send(sender, path, null);
    }

    /**
     * 直接发送一条不在 lang.yml 中的即时文本，支持颜色码和 PAPI。
     */
    public static void sendRaw(CommandSender sender, String raw) {
        String msg = ColorUtil.translateColors(raw);
        if (sender instanceof Player) {
            msg = PlaceholderAPI.setPlaceholders((Player) sender, msg);
        }
        sender.sendMessage(msg);
    }
} 