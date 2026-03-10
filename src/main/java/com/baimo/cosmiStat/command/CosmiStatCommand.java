package com.baimo.cosmiStat.command;

import com.baimo.cosmiStat.CosmiStat;
import com.baimo.cosmiStat.core.MappingManager;
import com.baimo.cosmiStat.util.DebugUtil;
import com.baimo.cosmiStat.util.PlaceholderUtil;
import com.baimo.cosmiStat.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * /cosmistat reload | list [player]
 */
public class CosmiStatCommand implements CommandExecutor, TabCompleter {

    private final CosmiStat plugin;
    private final MappingManager mapping;
    private final DebugUtil debug;

    public CosmiStatCommand(CosmiStat plugin) {
        this.plugin = plugin;
        this.mapping = plugin.getMappingManager();
        this.debug = plugin.getDebug();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "reload":
                if (!sender.hasPermission("cosmistat.reload")) {
                    MessageUtil.send(sender, "reload.no-permission");
                    return true;
                }
                final long startTime = System.currentTimeMillis();
                final CommandSender cs = sender;
                plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                    int files = mapping.reload();
                    long ioMs = System.currentTimeMillis() - startTime;

                    // 回到主线程刷新属性与占位符
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        PlaceholderUtil.registerCosmiStatPlaceholders(plugin);
                        MessageUtil.reload();
                        int refreshed = plugin.refreshOnlinePlayers();

                        java.util.Map<String,String> ph = java.util.Map.of(
                                "files", String.valueOf(files),
                                "players", String.valueOf(refreshed),
                                "time", String.valueOf(ioMs));
                        MessageUtil.send(cs, "reload.success", ph);
                    });
                });
                return true;
            case "list":
                Player target;
                if (args.length >= 2) {
                    if (!sender.hasPermission("cosmistat.list.others")) {
                        MessageUtil.send(sender, "list.no-perm-others");
                        return true;
                    }
                    target = Bukkit.getPlayer(args[1]);
                    if (target == null) {
                        java.util.Map<String,String> phOffline = java.util.Map.of("name", args[1]);
                        MessageUtil.send(sender, "list.player-offline", phOffline);
                        return true;
                    }
                } else {
                    if (!(sender instanceof Player)) {
                        MessageUtil.send(sender, "list.self-only-console");
                        return true;
                    }
                    target = (Player) sender;
                }
                plugin.sendStatList(target, sender);
                return true;
            default:
                sendUsage(sender);
                return true;
        }
    }

    private void sendUsage(CommandSender sender) {
        MessageUtil.send(sender, "list.usage");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            List<String> sub = new ArrayList<>();
            sub.add("reload");
            sub.add("list");
            return sub;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("list")) {
            List<String> names = new ArrayList<>();
            Bukkit.getOnlinePlayers().forEach(p -> names.add(p.getName()));
            return names;
        }
        return Collections.emptyList();
    }
} 