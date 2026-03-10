## CosmiStat 插件最终用户使用手册

> 本手册面向 Minecraft 服务器管理员与玩家，无需任何开发背景，即可完整掌握 CosmiStat 插件的使用方法。

---

### 一、📄 功能简介

CosmiStat 是一款将 HMCCosmetics 时装与 MythicLib 属性加成结合的插件：

* **自动属性加成**：玩家佩戴或隐藏时装时，自动获取或取消对应的属性增益。
* **属性明细查看**：通过 `/cosmistat list` 命令查看自己或他人的时装属性加成。
* **实时占位符**：支持 PlaceholderAPI，在聊天、记分板等多种场景展示属性总数与详情。
* **热更新配置**：修改映射文件后，使用一条命令即可立即刷新，无需重启服务器。

适合在 RPG、土豪、竞技等多种玩法中，为时装赋予可配置的数值加成。

---

### 二、🚀 功能入口说明

1. **依赖插件**

   * 必须已安装：

     * **HMCCosmetics**（时装功能）
     * **MythicLib**（属性加成）
   * 可选安装：

     * **PlaceholderAPI**（占位符功能）

2. **命令入口**

   * `/cosmistat reload`：重载所有配置文件。
   * `/cosmistat list [玩家名]`：查看自己或指定玩家的属性加成。
   * **Tab 补全支持**：输入命令后按 Tab，可补全子命令和在线玩家名称。

3. **文件入口**

   * 插件目录：`plugins/CosmiStat`

     * `config.yml` —— 全局配置，包括日志级别
     * `lang.yml` —— 可自定义的所有提示文本
     * `cosmetic-stats/` —— 存放每个时装与属性映射的多份 `.yml` 文件

---

### 三、🧮 操作流程详解

#### Step 1：准备与安装

1. 将 `CosmiStat.jar` 放入服务器 `plugins` 目录。
2. 启动服务器，自动生成 `plugins/CosmiStat` 目录及默认文件。

#### Step 2：配置全局选项

1. 打开 `plugins/CosmiStat/config.yml`，编辑 `debug-level`：

   ```yaml
   # 日志输出级别：DEBUG（详尽）、INFO（重要）、NONE（不输出）
   debug-level: INFO
   ```
2. 保存后，无需重启；执行第 4 步热更新即可生效。

#### Step 3：创建属性映射文件

1. 在 `plugins/CosmiStat/cosmetic-stats/` 文件夹内新建 `.yml` 文件（如 `dragon.yml`、`angel.yml`）。
2. 每个文件均使用以下结构：

   ```yaml
   mappings:
     时装ID1:
       STRENGTH: 2         # 点数加成 +2
       SPEED: 1            # 点数加成 +1
     时装ID2:
       REGENERATION: 15%   # 百分比加成 +15%
       LUCK: 5             # 点数加成 +5
   ```

   * **时装ID**：与 HMCCosmetics 的时装文件名（不含后缀）或其 `cosmetic:` 字段一致，大小写敏感。
   * **数值后缀“%”**：表示相对百分比加成，系统会自动转换为小数（如 `15%` → 0.15）。

#### Step 4：热更新映射与文本

1. 在游戏中输入：

   ```
   /cosmistat reload
   ```
2. 控制台与游戏内会显示加载进度与结果，如“已加载 3 个映射文件”、“刷新在线玩家 10 人”。
3. 所有映射与 `lang.yml` 文本立即生效，无需重启服务器。

#### Step 5：佩戴、隐藏与卸下时装

* 玩家通过 HMCCosmetics 菜单或命令佩戴、隐藏（`/cosmetic hide`）或卸下时装时，CosmiStat 会自动为其添加或移除对应属性。
* 属性变动即时生效，无需手动干预。

#### Step 6：查看属性明细

* **查看自己**

  ```
  /cosmistat list
  ```
* **查看他人**（需 `cosmistat.list.others` 权限）

  ```
  /cosmistat list 玩家名
  ```
* 系统会分行显示加成总数与各项属性明细。

#### Step 7：使用占位符

* 安装 PlaceholderAPI 后，可在任意支持占位符的插件中使用：

  * `%cosmistat_total%` → 属性修饰器总数
  * `%cosmistat_list%`  → “属性: 数值”逗号列表
  * `%cosmistat_<STAT>%` → 单项属性值（如 `%cosmistat_STRENGTH%`）

---

### 四、⚙ 配置与个性化

| 文件 / 节点                       | 作用           | 默认值 / 示例 |
| ----------------------------- | ------------ | -------- |
| `config.yml`<br>`debug-level` | 日志输出级别       | `INFO`   |
| `lang.yml`                    | 自定义所有命令与提示文本 |          |

```yaml
reload:
  success: "&a配置已重新加载，共 {files} 个文件，刷新 {players} 名玩家。"
list:
  header: "&a{player} 当前共叠加 {total} 个属性修饰器："
  entry: "&e - {stat}: {value}"
error:
  no-mapping-folder: "&c未检测到 cosmetic-stats 文件夹，已自动创建，请添加映射文件后重试。"
  invalid-cosmetic: "&c未找到对应的时装映射：{id}"
```

\| `cosmetic-stats/*.yml`           | 时装与属性映射                               | 见**操作流程** Step 3 示例                |

* **修改生效方式**：保存后执行 `/cosmistat reload`，立即更新。

---

### 五、❗ 错误提示与异常处理

| 场景                      | 系统提示                            | 解决方案                                                          |
| ----------------------- | ------------------------------- | ------------------------------------------------------------- |
| 未安装依赖插件                 | “找不到 HMCCosmetics 或 MythicLib”  | 请确认已安装 HMCCosmetics、MythicLib，并重启服务器。                         |
| `cosmetic-stats` 文件夹不存在 | “未检测到 cosmetic-stats 文件夹，已自动创建” | 在新创建的文件夹中添加映射 `.yml` 文件后，执行 `/cosmistat reload`。              |
| YML 语法错误                | “映射加载失败，请检查 YML 格式”             | 打开对应文件，检查冒号、缩进、数值后缀“%”等；保存后重载。                                |
| 时装ID 无效                 | “未找到对应的时装映射：<时装ID>”             | 核对 HMCCosmetics 中的时装名称，确保映射文件中 ID 完全一致（大小写敏感）。                |
| 命令无权限                   | “你没有权限使用该指令”                    | 为自己或目标玩家分配对应权限节点（`cosmistat.reload`、`cosmistat.list.others`）。 |
| 占位符无效                   | 占位符原文显示，如 `%cosmistat_total%`   | 确认已安装 PlaceholderAPI，并重载扩展：`/papi reload`。                    |
| 数值解析失败                  | 部分属性未生效或数值为 0                   | 检查映射文件中数值格式：点数写纯数字（如 `2`），百分比写 `15%`。                         |

---

### 六、📊 使用建议与最佳实践

* **统一命名映射文件**：每组时装放在独立文件，如 `dragon_wings.yml`，便于分类维护。
* **备份配置**：定期备份 `cosmetic-stats` 与 `lang.yml`，以防误操作。
* **合理分配权限**：普通玩家只需 `cosmistat.use`，管理员可额外分配 `cosmistat.list.others` 与 `cosmistat.reload`。
* **结合数据显示**：将占位符嵌入记分板、BossBar 等插件，提升可视化体验。
* **监控日志级别**：调试阶段可将 `debug-level` 设为 `DEBUG`，正式运行设为 `INFO` 或 `NONE`。

---

### 七、📖 快速参考表

| 功能        | 命令 / 占位符                                 | 权限节点                    | 说明                        |
| --------- | ---------------------------------------- | ----------------------- | ------------------------- |
| 重载配置      | `/cosmistat reload`                      | `cosmistat.reload`      | 重新加载所有映射与文本，支持 Tab 补全     |
| 查看自身属性    | `/cosmistat list`                        | `cosmistat.list`        | 列出自己当前属性，支持 Tab 补全        |
| 查看他人属性    | `/cosmistat list <玩家名>`                  | `cosmistat.list.others` | 列出指定玩家属性，支持 Tab 补全        |
| 占位符：总修饰器数 | `%cosmistat_total%`                      | —                       | 返回玩家当前属性修饰器总数             |
| 占位符：属性详情  | `%cosmistat_list%`                       | —                       | 返回逗号分隔的“属性: 数值”列表         |
| 占位符：单项属性  | `%cosmistat_<STAT>%`                     | —                       | 返回指定属性（如 STRENGTH）的当前总加成值 |
| 映射文件位置    | `plugins/CosmiStat/cosmetic-stats/*.yml` | —                       | 放置所有时装属性映射文件              |

---

### 八、❓ FAQ 常见问题

1. **Q：我修改映射文件后为何未看到新属性？**
   **A**：请执行 `/cosmistat reload`，系统会提示加载了哪些文件及刷新了哪些玩家。

2. **Q：为什么 `/cosmistat list` 显示 0 个属性？**
   **A**：可能原因：未佩戴映射文件中定义的时装；映射文件中 ID 与实际时装名称不一致；检查控制台是否有“未找到对应的时装映射”。

3. **Q：如何为命令开启 Tab 补全？**
   **A**：CosmiStat 插件已内置 Tab 补全，输入命令后按 Tab 键即可自动补全子命令或在线玩家名称。

4. **Q：能否在游戏中自定义提示文本？**
   **A**：可打开 `plugins/CosmiStat/lang.yml`，修改其中各键值对应的提示语，保存后 `/cosmistat reload` 即可生效。

5. **Q：插件是否会自动创建 `cosmetic-stats` 文件夹？**
   **A**：会的，首次启动或执行 `/cosmistat reload` 时，若该文件夹不存在，系统会自动创建并提示。

6. **Q：卸载插件后，玩家身上的属性会保留吗？**
   **A**：卸载时，CosmiStat 会自动移除所有由其添加的属性修饰器，无需额外操作。

7. **Q：如何查看当前日志级别并调整？**
   **A**：打开 `config.yml`，查看或修改 `debug-level` 字段，支持 `DEBUG`、`INFO`、`NONE`。修改后 `/cosmistat reload` 即可生效。

---

\*\*祝您使用顺利！\*\*如果有其他疑问或功能需求，请联系服务器技术团队。
