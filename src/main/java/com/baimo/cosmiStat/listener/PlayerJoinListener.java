package com.baimo.cosmiStat.listener;

import com.baimo.cosmiStat.CosmiStat;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * 玩家加入后延迟刷新其属性。
 */
public class PlayerJoinListener implements Listener {

    private final CosmiStat plugin;

    public PlayerJoinListener(CosmiStat plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.refreshPlayer(event.getPlayer()));
    }
} 