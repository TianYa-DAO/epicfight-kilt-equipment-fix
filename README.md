# Epic Fight Kilt Equipment Fix

一个很小的 Fabric 1.20.1 兼容模组，为 **Kilt + Epic Fight Forge 版**补回被 Kilt 漏发的 Forge `LivingEquipmentChangeEvent`。

> 本模组只负责补发装备变更事件，不修改、不替换 Kilt 或 Epic Fight 的 jar，也不包含任何 Epic Fight 类。它与启动修复 [`epicfight-kilt-compat-fix`](https://github.com/Bay4lly/epic-fight-kilt-fabric-compat-fix) 叠加使用。

## 它解决什么

在 Fabric 1.20.1 上通过 Kilt 加载 Forge 版 Epic Fight 20.15.5 时，能进入战斗模式、普攻动画也正常，但 Epic Fight 的换装处理没有被调用，于是：

- 服务器不会在换装时自动绑定武器固有技能，例如单手剑的 `SWEEPING_EDGE`（长按触发的主动横扫）。
- `epicfight:max_strikes`、`epicfight:impact` 等由武器数据驱动的属性不会随装备刷新。
- 依赖 Forge `LivingEquipmentChangeEvent` 的其他逻辑同样收不到通知。

本模组在 `LivingEntity.collectEquipmentChanges()` 检测到真实装备变化时，按 Forge 语义把旧物品与新物品通过 `LivingEquipmentChangeEvent` 发布到 Forge 事件总线。事件对全部装备槽生效，且不会对未变化的槽重复发布。

## 兼容环境

| 项目 | 版本 |
|---|---|
| Minecraft | 1.20.1（Fabric） |
| Java | 17 |
| Fabric Loader | >= 0.15.0 |
| Kilt | 20.1.23（已验证；`fabric.mod.json` 要求 `>= 20.1.23`） |
| Epic Fight | 20.15.5 Forge 版（经 Kilt 加载） |
| 现有启动补丁 | `epicfight-kilt-compat-fix-1.0.0.jar`（继续保留） |

客户端和服务端都需要安装本模组；Kilt、Epic Fight 及其原有前置保持不变。

## 安装

1. 关闭游戏与服务端，备份世界和整合包。
2. 将 [`dist/epicfight-kilt-equipment-fix-1.0.0.jar`](dist/epicfight-kilt-equipment-fix-1.0.0.jar) 放入客户端和服务器两边的 `mods` 目录。
3. **保留**原有的 `epicfight-kilt-compat-fix-1.0.0.jar`、`Kilt-20.1.23.jar`、Epic Fight 原 jar、Fabric API、fabric-language-kotlin 等全部现有文件。
4. 启动后在日志中应出现 `Initialized epicfight_kilt_equipment_fix equipment change bridge`，且没有本模组相关的 `Mixin apply failed` / `InvalidInjectionException`。

卸载时只需删除 `epicfight-kilt-equipment-fix-1.0.0.jar`，不会留下存档数据。

下载：[v1.0.0 Release](https://github.com/TianYa-DAO/epicfight-kilt-equipment-fix/releases/tag/v1.0.0)｜本地文件 `dist/epicfight-kilt-equipment-fix-1.0.0.jar`，大小 4,990 字节，SHA-256 `d5de0aa03f3cbb38d65379424e4e2e92fce61e0834f8f6a56c38dd134ebcf58a`。

## `max_strikes` 预期数值

Epic Fight 的 `MAX_STRIKES` 属性基础值是 `1.0`，武器 JSON 的 `max_strikes` 是对它的加法修正：

| 主手物品 | 武器修正 | 有效读数 |
|---|---:|---:|
| 空手 | 无 | 1.0 |
| `epicfight:iron_longsword` | +2 | 3.0 |
| `epicfight:iron_greatsword` | +4 | 5.0 |
| `minecraft:diamond_sword` | +1 | 2.0 |
| `minecraft:iron_sword` | +1 | 2.0 |

注意：Epic Fight 的单手剑**短按普攻本来只打一个目标**，不会自动触发原版横扫。横扫是武器固有主动技能 `SWEEPING_EDGE`，需要通过 Weapon Innate 键或长按攻击触发；此前如果服务器从未绑定该技能，长按也不会有反应。

## 游戏内验收

1. 搜索日志确认本模组初始化成功且无 Mixin 错误。
2. 进入有权限的世界，持不同武器后执行 `/attribute @s epicfight:max_strikes get`：空手 `1.0`，Epic Fight 铁长剑 `3.0`，铁巨剑 `5.0`，钻石剑 `2.0`；反复切换应随装备即时变化。
3. 进入 Epic Fight 战斗模式，使用 Epic Fight 单手剑，将 Weapon Innate 绑到独立按键，或长按左键超过 `long_press_count`（默认配置 2 tick，建议超过 0.2 秒），观察是否触发 `SWEEPING_EDGE` 动作并消耗武器蓄力、命中相邻目标。
4. 也可检查其他由武器数据驱动的属性（如 `epicfight:impact`）是否随换装更新。原版剑及多数 Epic Fight 原生剑的 JSON 没有 `reach` 字段；只有带该字段的武器才应额外增加触及距离。

## 已验证的内容

在隔离的专用服务器中，使用 Fabric Loader 0.20.1、Minecraft 1.20.1、Kilt 20.1.23、Epic Fight 20.15.5、启动修复与本模组：

- Mixin 成功注入 `LivingEntity`，全装备槽真实变更共发布 11 条事件，旧/新物品与槽位匹配，无变化槽不重复发布。
- 僵尸实验：基于 Epic Fight 自身 `EntityEvents.equipChangeEvent` 路径，持 `epicfight:iron_longsword` 时 `epicfight:max_strikes` 为 `3.0`，换 `iron_greatsword` 为 `5.0`，换钻石剑为 `2.0`，换回长剑回到 `3.0`。
- 阴性对照：同环境移除本模组后，同样换装产生 0 条事件，上述武器下 `max_strikes` 恒为 `1.0`。
- 生产 jar 仅含本模组两个类、元数据与 Mixin 配置/映射，不打包 Kilt、Forge、Epic Fight 或 Minecraft 类。

尚未声称验证：物理客户端里的 HUD、技能图标同步、真人长按鼠标释放横扫的手感与多人长时间战斗。服务端事件与属性链路已实测，玩家客户端表现请在实机按上方清单确认。

## 已知限制

- 仅针对 Minecraft 1.20.1 官方映射与 Kilt 20.1.23 验证。若未来 Kilt 自己开始发布 `LivingEquipmentChangeEvent`，同时安装本模组可能重复发布，应停用本模组。
- 依赖原版 `LivingEntity.collectEquipmentChanges()` 的内部调用点及私有装备快照方法；对其他大幅修改 `LivingEntity` 的模组不保证兼容。
- 事件恢复是通用的，可能让其他 Forge 监听器重新开始工作，这是恢复 Forge 语义的预期副作用。
- 不修复 Kilt 的其他缺口：技能书掉落、其他 Forge 事件、网络包或客户端渲染问题需单独排查。
- 只在 Kilt 20.1.23 + Epic Fight 20.15.5 组合上验证；其他版本请自行测试。

## 从源码构建

需要 JDK 17 与 Gradle 8.x（本模组使用 Fabric Loom 1.6.12 构建，Minecraft 1.20.1）。为遵守第三方许可，仓库不附带 Kilt jar，请自备官方文件作为编译期依赖：

```bash
# 将官方 Kilt-20.1.23.jar 放到 libs/ 目录，然后从中取出嵌套的 eventbus jar
mkdir -p libs
cp /path/to/Kilt-20.1.23.jar libs/Kilt-20.1.23.jar
unzip -p libs/Kilt-20.1.23.jar META-INF/jars/eventbus-6.2.40.jar > libs/eventbus-6.2.40.jar
gradle --no-daemon --max-workers=1 -Dorg.gradle.jvmargs=-Xmx1024m clean build dist --console=plain
```

产物位于 `build/libs/epicfight-kilt-equipment-fix-1.0.0.jar`，`dist/` 是发布副本。首次构建需要网络访问 Fabric Maven 与 Maven Central。

## 许可与致谢

- 本仓库原创代码与文档以 [MIT License](LICENSE) 发布。
- [Kilt](https://github.com/KiltMC/Kilt)（LGPL-2.1）与 [Epic Fight](https://github.com/Antikythera-Studios/epicfight)（GPL-3.0）及 Minecraft 的权利归各自作者所有；本仓库不包含它们的代码或 jar。
- 本模组是独立社区兼容补丁，与 Kilt、Epic Fight 官方无隶属关系。
