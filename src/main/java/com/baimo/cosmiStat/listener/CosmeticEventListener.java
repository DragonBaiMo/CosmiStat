package com.baimo.cosmiStat.listener;

import com.baimo.cosmiStat.CosmiStat;
import com.baimo.cosmiStat.util.DebugUtil;
import com.baimo.cosmiStat.util.HMCReflectionUtil;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.plugin.EventExecutor;

/**
 * 监听 HMCCosmetics 时装穿戴、卸下、隐藏事件。
 */
public class CosmeticEventListener implements Listener {

    private final CosmiStat plugin;
    private final DebugUtil debug;

    public CosmeticEventListener(CosmiStat plugin) {
        this.plugin = plugin;
        this.debug = plugin.getDebug();
        registerReflectionEvents();
    }

    /**
     * 通过反射注册 HMCCosmetics 相关事件，避免编译期依赖。
     */
    @SuppressWarnings("unchecked")
    private void registerReflectionEvents() {
        String[] eventClassNames = {
                "com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticEquipEvent",
                "com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticRemoveEvent",
                "com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticHideEvent"
        };

        for (String className : eventClassNames) {
            try {
                Class<? extends Event> clazz = (Class<? extends Event>) Class.forName(className);
                org.bukkit.Bukkit.getPluginManager().registerEvent(
                        clazz,
                        this,
                        EventPriority.MONITOR,
                        new ReflectionEventExecutor(),
                        plugin,
                        true);
                debug.debug("已注册 HMCCosmetics 事件监听: " + className);
            } catch (ClassNotFoundException e) {
                debug.warn("未检测到 HMCCosmetics 事件类 " + className + "，已跳过注册。");
            }
        }
    }

    /**
     * 统一的 EventExecutor，实现对 HMCCosmetics 事件的动态处理。
     */
    private class ReflectionEventExecutor implements EventExecutor {
        @Override
        public void execute(Listener listener, Event event) throws EventException {
            try {
                Object user = event.getClass().getMethod("getUser").invoke(event);
                java.util.UUID uuid = (java.util.UUID) user.getClass().getMethod("getUniqueId").invoke(user);
                org.bukkit.entity.Player player = org.bukkit.Bukkit.getPlayer(uuid);
                if (player == null) return;

                // 解析事件类型
                String simpleName = event.getClass().getSimpleName();
                boolean equip = simpleName.contains("Equip");
                boolean remove = simpleName.contains("Remove") || simpleName.contains("Hide");

                // 通过反射获取本次事件涉及的 Cosmetic ID
                String cosmeticId = null;
                try {
                    Object cosmetic = event.getClass().getMethod("getCosmetic").invoke(event);
                    cosmeticId = HMCReflectionUtil.getCosmeticId(cosmetic);
                } catch (NoSuchMethodException ignored) {
                    try {
                        cosmeticId = (String) event.getClass().getMethod("getCosmeticId").invoke(event);
                    } catch (NoSuchMethodException ignored2) {
                        // 若仍无法获取 ID，后续走完整刷新逻辑
                    }
                }

                if (cosmeticId != null) {
                    final String id = cosmeticId;
                    if (equip) {
                        // 延迟一 Tick，等待 HMCCosmetics 状态完全更新
                        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.applyCosmetic(uuid, id));
                    } else if (remove) {
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            // 再次确认该玩家目前是否仍携带此时装，避免重复 apply 导致误删
                            Object usr = HMCReflectionUtil.getUser(uuid);
                            boolean stillHas = false;
                            if (usr != null) {
                                var list = HMCReflectionUtil.getCosmetics(usr);
                                for (Object c : list) {
                                    String cid = HMCReflectionUtil.getCosmeticId(c);
                                    if (id.equals(cid)) { stillHas = true; break; }
                                }
                            }
                            if (!stillHas) {
                                plugin.removeCosmetic(uuid, id);
                            }
                        });
                    } else {
                        // 未识别类型，兜底刷新
                        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.refreshPlayer(player));
                    }
                } else {
                    // 无法定位具体时装，兜底刷新
                    plugin.getServer().getScheduler().runTask(plugin, () -> plugin.refreshPlayer(player));
                }
            } catch (Exception ex) {
                debug.error("处理 HMCCosmetics 事件失败: " + ex.getMessage());
            }
        }
    }
} 