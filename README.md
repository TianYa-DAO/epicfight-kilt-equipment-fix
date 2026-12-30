# Epic Fight Kilt Equipment Fix

面向 Fabric 1.20.1 + Kilt 20.1.23 + Forge 版 Epic Fight 20.15.5 的小型兼容补丁。**v1.1.0** 保留 v1.0.0 的装备事件修复，并修复生存模式怪物击杀不掉技能书的问题。

> 本模组只发布自己的兼容代码，不修改或替换 Kilt、Epic Fight、现有启动修复或任何官方 jar，也不包含它们的类。它与 [`epicfight-kilt-compat-fix`](https://github.com/Bay4lly/epic-fight-kilt-fabric-compat-fix) 叠加使用。

当前产物：[`dist/epicfight-kilt-equipment-fix-1.1.0.jar`](dist/epicfight-kilt-equipment-fix-1.1.0.jar)，6,758 字节，SHA-256 `e15e763cd135a1461710cb15be47b8112ba50c8c4074c90b0fadc30b7aa6bb81`。v1.0.0 jar 已从 `dist/` 归档，Git 历史与既有 Release 保留。

## 兼容环境

| 项目 | 版本 |
|---|---|
| Minecraft / Java | 1.20.1 Fabric / Java 17 |
| Fabric Loader | `>= 0.15.0`（本机测试 0.20.1） |
| Kilt | 20.1.23（已验证；要求 `>= 20.1.23`） |
| Epic Fight | 20.15.5 Forge 版（经 Kilt 加载） |
| 现有启动补丁 | `epicfight-kilt-compat-fix-1.0.0.jar`，继续保留 |

客户端与服务端都需要安装本模组；Kilt、Epic Fight、Fabric API、fabric-language-kotlin 等原有前置保持不变。

## 安装与升级

1. 关闭游戏/服务端并备份世界与整合包。
2. **升级**：删除旧的 `epicfight-kilt-equipment-fix-1.0.0.jar`，放入 `dist/epicfight-kilt-equipment-fix-1.1.0.jar`。不要同时保留两个版本（同一个 mod id 无法同时加载）。
3. **保留** `epicfight-kilt-compat-fix-1.0.0.jar`、Kilt、Epic Fight 原 jar、Fabric API、fabric-language-kotlin 等全部现有文件，不要用本模组替代它们。
4. 启动后在日志中应出现 `Initialized epicfight_kilt_equipment_fix equipment change bridge`；若 `latest.log` 无该行或出现本模组相关 Mixin 错误，请回传日志。

卸载只需删除本模组 jar，不留下存档数据。

## v1.1.0 修复：怪物技能书不掉落

### 现象与根因

Epic Fight 只有一个技能书物品 `epicfight:skillbook`（不同技能通过 NBT `skill` 区分，不是多个物品 ID）。原版 Forge 下，怪物掉落由 `data/epicfight/loot_modifiers/skillbook_modifier.json` 声明的 Forge Global Loot Modifier（类型 `epicfight:skillbook_loot_table_modifier`）在击杀时追加。

Kilt 20.1.23 下静态与动态排查结论：

- **不是 Epic Fight 没注册**：运行时 `forge:global_loot_modifier_serializers` 中存在 `epicfight:skillbook_loot_table_modifier`，Kilt 自己的 Forge `LootModifierManager` 成功解码出 `yesman.epicfight.data.loot.SkillBookLootModifier`；EF 的 `SKILL_LOOT_TABLE` 含 19 种怪物，`epicfight:set_skill` 也已注册。
- **日志里的 decode 报错来自另一套管理器**：Kilt 内嵌的 PortingLib 自己也实例化了一个 `LootModifierManager`，读取 `porting_lib:global_loot_modifier_serializers`；EF 按 Forge API 注册在 Kilt 的 `forge:` 注册表，因此该 PortingLib 列表为空并打印 `Could not decode GlobalLootModifier ... porting_lib:global_loot_modifier_serializers`。它不是本次零掉落的直接原因，修复后仍会作为已知日志噪音出现（见“已知限制”）。
- **真正的断点在原版掉落重载**：Kilt 仅给返回 `ObjectArrayList` 的 `LootTable.getRandomItems(LootContext)`（以及经它返回 List 的箱子/API 路径）挂了 `ForgeHooks.modifyLoot`；原版生物死亡走 `LootTable.getRandomItems(LootParams, long, Consumer)`，直接调用 `getRandomItemsRaw`，从不经过 Forge 全局掉落修正。因此 Forge 管理器虽已解码、EF 掉落表也非空，怪物尸体永远不会执行 EF 的 `SkillBookLootModifier.doApply`。

### 修复方式

新增通用 common Mixin `LootTableMobDropsMixin`（仅此一处新注入）：

- 只重定向 `LootTable.getRandomItems(LootParams, long, Consumer)` 内对 `getRandomItemsRaw(LootContext, Consumer)` 的调用；生成物品先收集，再调用三参数 `ForgeHooks.modifyLoot(lootTableId, generated, context)`，最后按原顺序交给原版 consumer（含原版堆叠拆分逻辑）。
- 表 ID 通过 Kilt 运行时已提供的 PortingLib `LootTableExtensions.getLootTableId()` 取得，保留 Forge 的 table-id 查询语义。
- 每次实际掉落只经过一次 GLM。未改动返回 List / 箱子的 Kilt 既有路径，它们不会经过这个 Consumer 重载；未改 `getRandomItemsRaw` 本身，因此不会重复处理。
- 不针对 Epic Fight 写死逻辑：任何按 Forge API 注册、原本应作用于生物掉落的 Global Loot Modifier 都会恢复；也不需要对 Epic Fight 的编译依赖。

### 各种技能书、怪物与概率（Epic Fight 20.15.5 原始数据）

权重为同一池内相对权重，默认等权；`endurance` 等带权项以 EF 源码为准。默认配置 `skill_book_mob_drop_chance_modifier = 0`。

| 怪物 | 技能书随机池（仅列技能 ID，前缀 `epicfight:`） |
|---|---|
| zombie / husk / drowned | berserker、stamina_pillager、roll、step、guard、endurance（权重 0.5） |
| skeleton / stray | swordmaster、technician、roll、step、guard、emergency_escape（权重 0.5） |
| spider / cave_spider | roll、step、guard |
| creeper | hypervitality、impact_guard |
| enderman | hypervitality、forbidden_strength、endurance、emergency_escape、parrying、impact_guard |
| vindicator | hypervitality、berserker、guard、step、roll |
| pillager | hypervitality、stamina_pillager、guard、step、roll |
| witch | forbidden_strength、berserker |
| evoker | 主池 parrying、impact_guard；额外池 death_harvest、emergency_escape；额外池 adrenaline_fiend、catharsis |
| piglin | swordmaster、stamina_pillager、guard、step、roll |
| piglin_brute | 主池 hypervitality、parrying、endurance、impact_guard；额外池 vengeance、bonebreaker |
| zombified_piglin | berserker、stamina_pillager、guard、step、roll |
| wither_skeleton | swordmaster、stamina_pillager、guard、step、roll、death_harvest（权重 0.75） |
| elder_guardian | adaptive_skin |
| wither | death_harvest、revelation（两个独立必出/无随机条件池） |

怪物概率公式：`dropChanceModifier = (100 + 配置修正) / 200`；普通随机池每本判定概率 `0.025 × dropChanceModifier`（默认 2.5%），evoker 的 death_harvest/emergency_escape 特殊池为 `0.1 × dropChanceModifier`，其余额外池为 `0.025 × dropChanceModifier`。配置修正范围 -100..100；例如修正 100 时主池必出。

### 实测证据（隔离 Fabric Loader 0.20.1 + Kilt 20.1.23 服务端）

- **阴性基线（无怪物 GLM 修复）**：假玩家击杀 1000 只僵尸，原版掉落正常（rotten_flesh 1009 等），`epicfight:skillbook` 为 **0**。
- **修复后默认配置**：同样击杀 1000 只僵尸，得 **20 本技能书（2.0%）**，全部带有效 `skill` NBT：`stamina_pillager=3, berserker=6, step=4, roll=3, endurance=4`；其余原版战利品正常。
- **配置修正 100**：50 只僵尸掉 **50 本（100%）**，NBT 分布 `stamina_pillager=13, berserker=7, step=8, roll=14, guard=5, endurance=3`，证明读取 EF 配置生效。
- **v1.1.0 装备事件回归**：同一最终 jar 下盔甲架全槽换装重新捕获 11 条 `LivingEquipmentChangeEvent`（mainhand/offhand/feet/legs/chest/head，旧/新物品正确，无变化不重复）；同轮 300 杀掉落 4 本技能书；无 `ClassCastException` 或本模组相关异常。v1.0.0 的 `max_strikes` 属性实测仍有效。

## 宝箱技能书：Kilt 下本来就正常，本模组不注入宝箱

动态对照确认：在 Kilt 20.1.23 下 Forge `LootTableLoadEvent`/EF `WorldEvents.onLootTableLoad -> modifyVanillaLootPools` 实际会被调用，无需也不应再桥接宝箱。加载后十种原版箱的 LootPool 数量对照（未装 EF 对照 -> 装 EF）：

| 原版箱 | 池数对照 | EF 新增内容 |
|---|---:|---|
| `minecraft:chests/desert_pyramid` | 3 -> 5 | 技能书池 + 25% `epicfight:uchigatana` 池 |
| `minecraft:chests/jungle_temple` | 2 -> 4 | 技能书池 + 25% uchigatana 池 |
| `minecraft:chests/abandoned_mineshaft` | 3 -> 4 | 技能书池 |
| `minecraft:chests/stronghold_library` | 2 -> 3 | 技能书池 |
| `minecraft:chests/shipwreck_map` | 3 -> 4 | 技能书池 |
| `minecraft:chests/woodland_mansion` | 4 -> 6 | 技能书池 + 额外稀有技能池 |
| `minecraft:chests/underwater_ruin_big` | 2 -> 3 | 技能书池 |
| `minecraft:chests/pillager_outpost` | 6 -> 7 | 技能书池 |
| `minecraft:chests/bastion_other` | 5 -> 7 | 技能书池 + 额外稀有技能池 |
| `minecraft:chests/simple_dungeon` | 3 -> 4 | 技能书池 |

默认修正 0 时箱子概率：`desert_pyramid`/`jungle_temple` 主技能书池每次抽 1..2 次、每次 50% 出书，另有固定 25% uchigatana；`simple_dungeon` 等常规六箱抽 1..3 次、每次 15%；`stronghold_library`/`woodland_mansion`/`bastion_other` 主池抽 1..5 次、每次 15%，其中林地府邸另有 10% 的 adrenaline_fiend/catharsis 池，堡垒其他另有 10% 的 vengeance/bonebreaker 池。

用最终 v1.1.0 在隔离服务端通过原版命令 `loot spawn 0 100 0 loot minecraft:chests/<id>` 实测（无玩家背包干扰，按掉落物统计）：

- `desert_pyramid` 40 次：**29 本技能书**（期望约 30）与 **11 把 uchigatana**（期望 10）；技能分布 stamina_pillager=5、swordmaster=6、berserker=3、step=2、roll=3、phantom_ascent=4、guard=4、technician=2。
- `simple_dungeon` 60 次：**19 本技能书**（期望约 18）；stamina_pillager=5、berserker=3、step=4、roll=4、technician=3。
- `simple_dungeon` 修正 100 时 20 次：**12 本**（每次 30%、平均抽 2 次 => 期望 12）；guard=2 等。

排查中曾试做 Fabric `LootTableEvents.REPLACE -> ForgeEventFactory.loadLootTable` 宝箱桥，实测同一 40 次沙漠神殿掉书 68、uchigatana 23，属于重复注入，已从源码彻底移除。最终 jar 只含 3 个类（入口 + 2 个 Mixin），不含任何宝箱代码或 Fabric API 依赖。

## Guard / Parry / Dodge 是否只是没技能书？

按 EF 20.15.5 源码：

- 新玩家在 `PlayerPatch.onJoinWorld` 只自动获得 `BASIC_ATTACK` 与 `KNOCKDOWN_WAKEUP`。`guard`（GUARD 槽）、`parrying`（同 GUARD 槽的可选进阶格挡）、`roll`/`step`（DODGE 槽）、`impact_guard`、`phantom_ascent` 及被动等都属于可学习技能，只能通过技能书（或管理员命令/后续其他获取方式）学习，不能期待初始就有。
- 原版使用流程：手持带有效 `skill` NBT 的技能书右键 -> 客户端 `LocalPlayerPatch.openSkillBook` 打开 `SkillBookScreen` -> 点 Learn 后客户端 `acquireSkillTo` 执行 `setSkill`、`addLearnedSkill` 并通过 `CPChangeSkill` 通知服务器；服务端 `CPChangeSkill.handle` 再次校验并装备、学习、扣除一本书。Guard 类别只有一个 GUARD 槽，会直接学习并装备；服务器原版命令为 `/epicfight skill add <玩家> guard epicfight:guard`、`/epicfight skill add <玩家> dodge epicfight:roll` 等。
- 隔离服务端探针用 Fabric FakePlayer 取出 EF 的 `ServerPlayerPatch` 实测服务端链路：学习前 `hasGuard=false`、`canEquip=true`；执行与命令/学习包相同的 `SkillContainer.setSkill(GUARD)` + `CapabilitySkill.addLearnedSkill(GUARD)` 后 `equipped=true, current=epicfight:guard, learnedGuard=1, epicMode=true`；随后调用服务器 `CPSkillRequest.HOLD_START` 实际分发的 `SkillContainer.requestHold(ServerPlayerPatch, FriendlyByteBuf)`，结果 `started=true, activated=true, holdingGuard=true, current=epicfight:guard`，无异常。即：**Guard 从学习、装备到服务器进入格挡保持状态全部可用，没有发现额外的 Kilt 事件或服务端执行缺口。**
- 结论：Guard/Parry/Dodge 等缺失首先由技能书不掉落导致；掉落修复后需实际学习并装备，它们不是初始技能。Parry 与 Guard 共用 GUARD 槽、Roll/Step 共用 DODGE 槽，是二选一装配而非同时拥有。

## 游戏内验收

1. 升级到 1.1.0 后搜索日志 `Initialized epicfight_kilt_equipment_fix`；旧 1.0.0 jar 必须已移走。
2. 生存或创造持有权限，击杀僵尸/骷髅/苦力怕等上表怪物；默认 2.5%，样本少可能暂时不掉，可先打数百只或用配置修正 100 验证。掉出的技能书 tooltip 应显示具体技能名，而不是空白“Skill Book”。
3. 右键技能书打开界面，点 Learn（或使用 `/epicfight skill add @s guard epicfight:guard`）。Guard 应出现在 GUARD 技能槽；Roll 应进入 DODGE 槽。装备 EF 剑/斧等后按住格挡键（Guard）或闪避键（Dodge）应进入相应动作/格挡状态。
4. 宝箱无需额外操作：在沙漠神殿/丛林神庙/简单地下城等看到技能书或 `epicfight:uchigatana` 属 EF 原生注入，正常。
5. 武器属性/装备事件：`/attribute @s epicfight:max_strikes get` 空手 1.0、`epicfight:iron_longsword` 3.0、`epicfight:iron_greatsword` 5.0、`minecraft:diamond_sword` 2.0；长按 Weapon Innate 或独立键触发 `SWEEPING_EDGE`。

## 已知限制（请先读）

- **PortingLib decode 警告仍在**：`Could not decode GlobalLootModifier ... porting_lib:global_loot_modifier_serializers` 与 `Registry 'porting_lib:global_loot_modifier_serializers' was empty after loading` 来自 Kilt 内嵌的 PortingLib 自带空管理器，不影响 Kilt 自己的 Forge 管理器；怪物/箱子技能书实测均正常。不要为了消这行警告再往 PortingLib 注册表注册同一 modifier，否则会在其 roll-time 钩子中与 Kilt Forge 路径重复掉书。
- 本修复利用 Kilt 20.1.23 的运行时行为：只给仍缺少 Forge GLM 的 Consumer 生物掉落重载补钩子；若未来 Kilt 自己修复该路径，同时装本模组可能重复应用 GLM，应停用或升级本模组。
- Kilt 的 `ForgeHooks.modifyLoot(List, LootContext)` 两参重载在 20.1.23 有类型转换缺陷（`Object[]` 强转 `ItemStack[]` 的 `ClassCastException`），本模组刻意调用带真实表 ID 的三参重载规避；只验证了 Kilt 20.1.23，不保证其它 Kilt 版本内部方法名/字段一致。
- 仅验证专用服务端与 FakePlayer 服务端链路：没有启动物理客户端，未由真人右键技能书、实际鼠标长按格挡或测试 `SimpleChannel` 在真实客户端连接上的收发包；客户端 GUI/输入/网络为源码静态核对。若拿到书后客户端界面/按键仍异常，请附 `latest.log` 按 EF 网络缺口继续排查，不要假定已全部解决。
- 技能书原版掉率较低（默认 2.5%），不保证每种怪/每个技能短时间都见到；可调整 `config/epicfight-common.toml` 的 `skill_book_mob_drop_chance_modifier`（-100..100）或 `skill_book_chest_drop_chance_modifier` 验证。
- 宝箱路径为 EF 原生行为，本模组不修改；若宝箱缺书，先确认装的是 Kilt 20.1.23 + EF 20.15.5 且 EF 正常初始化，不是本模组能或需要注入的范围。
- 装备事件桥的既有边界仍适用：通用 Forge 事件可能唤醒其它模组此前因 Kilt 漏事件休眠的逻辑；依赖原版私有方法，大型改动 `LivingEntity` 的模组可能冲突。

## 从源码构建

需要 JDK 17、Gradle 8.7（使用 Loom 1.6.12、Minecraft 1.20.1 官方映射）。仓库不附带 Kilt/PortingLib jar，需要从自备的官方 `Kilt-20.1.23.jar` 提取编译期引用（均不打包进产物）：

```bash
mkdir -p libs
cp /path/to/Kilt-20.1.23.jar libs/Kilt-20.1.23.jar
unzip -p libs/Kilt-20.1.23.jar META-INF/jars/eventbus-6.2.40.jar > libs/eventbus-6.2.40.jar
unzip -p libs/Kilt-20.1.23.jar META-INF/jars/loot-2.3.9+1.20.1.jar > libs/loot-2.3.9+1.20.1.jar
gradle --no-daemon --max-workers=1 -Dorg.gradle.jvmargs=-Xmx1024m clean build dist --console=plain
```

产物：`build/libs/epicfight-kilt-equipment-fix-1.1.0.jar` 与 `dist/epicfight-kilt-equipment-fix-1.1.0.jar`。构建期依赖：Kilt 20.1.23 本体、内嵌 eventbus-6.2.40、内嵌 PortingLib `loot-2.3.9+1.20.1` 的 `LootTableExtensions` 接口；运行环境由 Kilt 提供对应类。

## 许可与致谢

- 本仓库原创代码与文档以 [MIT License](LICENSE) 发布。
- [Kilt](https://github.com/KiltMC/Kilt)（LGPL-2.1）、[Epic Fight](https://github.com/Antikythera-Studios/epicfight)（GPL-3.0）、Porting Lib 及 Minecraft 权利归各自作者；本仓库不包含其代码或 jar，与官方无隶属关系。
