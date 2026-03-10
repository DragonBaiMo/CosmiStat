# CosmiStat 插件 开发总文档

---

## 1. 项目总览

### 1.1 开发背景

* 服务器已部署 HMCCosmetics 提供时装系统，和 MythicLib 提供动态属性加成。
* 两者无内建联动：玩家佩戴时装无法自动享受对应属性。

### 1.2 解决什么问题

* 实现“穿戴→属性加成，卸下/隐藏→属性移除”的自动化桥接，消除手动操作与脚本配置的繁琐。

### 1.3 功能简易概述

* 监听玩家佩戴、隐藏、卸下时装事件。
* 根据配置文件目录下所有映射文件，为玩家添加或移除 MythicLib 属性修饰符。
* 提供命令查看属性明细、热加载配置、以及占位符接口。

### 1.4 项目目的与核心目标

* **目标**：为时装系统赋能，加强玩法深度；令管理员轻松定义“时装→属性”映射，无需改代码。
* **核心目标**：高效、稳定、可扩展、零停机配置热更新。

### 1.5 适用场景与预期受众

* **RPG 服务器**：根据时装稀有度调整角色战力。
* **土豪/经济服**：时装作为经济激励。
* **竞技服**：平衡多样化外观与属性。
* **受众**：服务器管理员、运营团队，及对属性系统有定制需求的开发者。

---

## 2. 模块功能结构

CosmiStat 划分以下功能模块：

| 模块             | 功能描述                                                       | 输入                                                                                | 输出                                | 依赖／约束                                            |
| -------------- | ---------------------------------------------------------- | --------------------------------------------------------------------------------- | --------------------------------- | ------------------------------------------------ |
| **A. 配置加载模块**  | 读取 `plugins/CosmiStat/cosmetic-stats/*.yml` 全部映射，合并为内存映射表。 | 文件系统下所有 `.yml`                                                                    | `Map<cosId, Map<stat, rawValue>>` | 需要插件数据目录读写权限；每次重载或启动时执行；支持热更新。                   |
| **B. 事件监听模块**  | 监控 HMCCosmetics 相关事件并触发属性更新。                               | `CosmeticEquipEvent`<br>`CosmeticUnequipEvent`<br>`CosmeticVisibilityUpdateEvent` | 调用属性应用或移除逻辑                       | 事件优先级 MONITOR，需忽略预览；需 HMCCosmetics Remapped API。 |
| **C. 属性应用模块**  | 根据映射表和事件，调用 MythicLib API 注册/移除 StatModifier。              | 玩家 UUID、属性名、数值、是否百分比                                                              | 在 MMOPlayerData 中增删 Modifier      | 需引入 MythicLib 包；确保唯一 modifierId；线程在主线程执行。        |
| **D. 命令执行模块**  | 实现 `/cosmistat reload` 与 `/cosmistat list` 功能。             | 命令输入及可选玩家名                                                                        | 控制台/聊天返回结果                        | 需权限节点检查；支持 Tab 补全。                               |
| **E. 占位符支持模块** | 注册 PlaceholderExpansion，提供 `%cosmistat_*%` 接口。             | 玩家对象、占位符标识符                                                                       | 返回对应字符串                           | 仅在 PlaceholderAPI 存在时加载；扩展标识符须符合规则。              |

### 2.1 内部逻辑流程示例（伪代码）

**配置加载模块**

```
function loadMappings():
  dir = pluginDataFolder + "/cosmetic-stats"
  ensure dir exists
  result = empty map
  for each file in dir where file.endsWith(".yml"):
    cfg = loadYaml(file)
    for each cosId in cfg["mappings"]:
      for each statName, rawVal in cfg["mappings"][cosId]:
        result[cosId][statName.toUpperCase()] = rawVal
  return result
```

**事件监听→属性更新**

```
on CosmeticEquipEvent(e):
  if e.isPreview(): return
  applyAttributes(e.getUserUuid(), e.getCosmeticId())

on CosmeticUnequipEvent(e):
  removeAttributes(e.getUserUuid(), e.getCosmeticId())
```

---

## 3. 数据结构与状态管理

### 3.1 主要数据结构

* `mappings: Map<String, Map<String, String>>`

  * 键：时装 ID；值：属性名→原始值（如 `"15%"` 或 `"2"`）。
* `activeModifiers: Map<UUID, Set<String>>` （可选缓存）

  * 跟踪已注册的 modifierId 列表，用于批量移除。

### 3.2 状态生命周期

* **启动/重载时**：调用 `loadMappings()`，覆盖旧映射。
* **玩家上线／换世界**：延迟 1 tick 调用 `refreshAttributes(uuid)`。
* **佩戴/卸下/隐藏**：即时执行对应 apply/remove。
* **卸载插件**：执行 `removeAll(uuid)` 清理所有注册修饰。

---

## 4. 配置与扩展设计

### 4.1 外部配置支持

* **位置**：`plugins/CosmiStat/cosmetic-stats/*.yml`；`config.yml`；`lang.yml`。
* **格式**：YAML。

### 4.2 可扩展部分

* **新增映射规则**：管理员只需添加/修改 `.yml` 文件后 `/cosmistat reload` 即可。
* **热重载机制**：命令触发的重载流程自动重新扫描文件夹并刷新在线玩家。
* **扩展 API Hook**：预留接口 `CosmiStatHook`，可注册自定义事件或第三方时装支持。

---

## 5. 功能效果

### 5.1 已实现功能

* 自动监听 HMCCosmetics 时装操作并应用 MythicLib 属性。
* 支持多文件映射、点数与百分比。
* 提供查看与重载命令，支持权限与 Tab 补全。
* 占位符接口全面，支持总数、列表、单项读取。

### 5.2 使用方式

* 安装 - 配置 - 重载 - 玩家佩戴时装 - 查看属性列表/占位符展示。

### 5.3 注意事项

* 时装 ID 必须与 HMCCosmetics 中完全一致（大小写敏感）。
* 值后缀 `%` 会自动除以 100。

---

## 6. 关键流程图与交互逻辑

### 6.1 用户视角流程

| 步骤 | 用户操作                   | 系统响应                             |
| -- | ---------------------- | -------------------------------- |
| 1  | 上传 `.yml` 映射文件至目录      | 目录检测到新文件（无需反馈）                   |
| 2  | 执行 `/cosmistat reload` | 控制台/聊天提示加载完成、刷新玩家数量              |
| 3  | 使用 HMCC 菜单穿戴/隐藏时装      | 聊天提示为玩家添加/移除属性（根据 `lang.yml` 文本） |
| 4  | 输入 `/cosmistat list`   | 输出当前属性总数与详细列表                    |
| 5  | 在聊天/记分板中使用占位符          | 显示实时属性数据                         |

### 6.2 系统视角流程

1. **重载命令触发**

   * 清空旧 `mappings` → 调用 `loadMappings()` → 对在线玩家调用 `refreshAttributes()`。

2. **事件触发**

   * 事件监听器接收 HMCCosmetics 事件 → 判断是否预览或隐藏 → 调用 `apply` 或 `remove`。

3. **属性应用**

   * 从 `mappings` 中读取 `rawValue` → 解析百分比或整数 → 调用 `AttributeApplier.apply(uuid, stat, value, percent)`。

4. **属性移除**

   * 调用 `AttributeApplier.remove(uuid, stat)` 或 `removeAll(uuid)`。

---

## 7. 安全性 / 稳定性考量

* **单线程执行**：所有操作在主线程执行，避免并发冲突。
* **事件优先级 MONITOR**：不干扰他人插件逻辑，且保证在最终阶段应用属性。
* **权限校验**：命令执行前检查 `cosmistat.reload` / `cosmistat.list.others`，防止滥用。
* **异常捕获**：解析映射时捕获 `NumberFormatException`，跳过错误条目并在 DEBUG 日志中记录。
* **资源释放**：插件卸载时自动调用 `removeAll`，防止 Modifier 残留。

---

## 8. 性能与可维护性设计

* **避免循环刷新**：仅在事件或重载时触发属性更新，不使用周期性扫描。
* **映射缓存**：一次读取文件夹后存于内存，后续仅读取内存映射，减少 I/O。
* **模块解耦**：各模块职责单一，可替换或单独测试；新增第三方支持仅需实现监听钩子。
* **日志等级控制**：通过 `debug-level` 配置减少生产环境日志噪声。

---

## 9. 测试建议

* **场景测试**：

  * 佩戴、隐藏、卸下操作；
  * 玩家重连、切换世界后属性一致性；
  * 重载配置后，新增删除映射是否即时生效。
* **边界条件**：

  * 映射文件无 `mappings` 节点；
  * `rawValue` 格式错误（如 “abc%”）；
  * 时装 ID 大小写不匹配。
* **异常路径**：

  * 未安装依赖插件；
  * 权限不足执行命令。
* **自动化测试**：

  * 可编写脚本调用控制台命令并校验控制台输出日志；
  * 模拟 Bukkit 环境单元测试 `loadMappings()` 与 `apply`、`remove` 方法。

---

## 10. 代码实现建议

* **接口规范**：

  * `CosmiStatManager`：管理加载、查询、刷新接口；
  * `EventHandler`：只处理事件转发；
  * `AttributeApplier`：封装 MythicLib 调用。
* **伪代码示例**：

  ```text
  interface CosmiStatManager {
    void reloadAll();              // 目录扫描并刷新所有玩家
    void refresh(UUID uuid);       // 根据当前用户时装重建属性
    Map<String,String> getStats(String cosId);
  }
  ```
* **推荐用法**：

  * SnakeYAML 读取 `.yml`；
  * Bukkit Scheduler 延迟调度刷新；
  * 使用集合操作避免重复注册。

---

## 11. 调用的外部 API 方法

| 功能            | 包路径及类名                                            | 方法示例                                                      |
| ------------- | ------------------------------------------------- | --------------------------------------------------------- |
| 获取 User       | `com.hibiscusmc.hmccosmetics.api.HMCCosmeticsAPI` | `HMCCosmeticsAPI.getUser(UUID uuid)`                      |
| 监听 EquipEvent | `com.hibiscusmc.hmccosmetics.api.events`          | `@EventHandler public void onEquip(CosmeticEquipEvent e)` |
| 注册属性修饰        | `io.lumine.mythic.lib.api.player.MMOPlayerData`   | `new StatModifier(...).register(data)`                    |
| 移除属性修饰        | 同上                                                | `data.getStatMap().getInstance(stat).remove(modId)`       |

---

## 12. 注意事项

* **时装 ID 匹配**：务必与 HMCCosmetics 配置一致，大小写精确匹配。
* **Modifier 唯一性**：`modifierId` 前缀必须固定，防止与其他插件冲突。
* **性能监控**：注意大量同时触发事件时的 TPS 影响，可通过节流或缓存策略优化。
* **日志审计**：生产环境建议将 `debug-level` 调至 `NONE`，排查问题时切换到 `DEBUG`。
