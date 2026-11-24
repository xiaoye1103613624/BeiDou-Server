# 技改方案管理 + 运行时覆盖（s9，2026-11-23）

> 状态：**代码闭环，服务端/前端构建已过；真机联调未验收**（见「诚实边界」）。
> 决策：1A（直接在 `BeiDou-Server_s9` 开发）+ 2R（运行时覆盖包，客户端叠加/NX 兜底）。

## 1. 版本语义（本功能的核心约束）

| 概念 | 规则 | 实现位置 |
|------|------|----------|
| 第一版 = 客户端版本 | 从服务端 `SkillFactory` 已加载的 WZ 技能数值镜像初始化；标签固定「客户端版本」 | `SkillSchemeService.initBaseline` |
| 只读锁定 | `kind=CLIENT_BASELINE` / `locked=1`，`updateEntry` 直接拒绝 | `SkillSchemeService.updateEntry` |
| 只能复制修改 | 复制产生 `kind=EDITABLE` 新方案，深拷贝全部 entry | `SkillSchemeService.copy` |
| diff 恒对第一版 | 即使从副本再复制，`baseline_id` 也永远指向第一版；不做方案间互比 | `SkillSchemeService.copy` / `SkillSchemeManager.diffVsBaseline` |
| 激活唯一 | 全局仅一份 `active=1`；激活时先用基线快照还原 StatEffect（抵消上次覆盖），再叠加本方案 diff + 广播；切回客户端版本可正确回退 | `SkillSchemeManager.activate` / `restoreFromBaseline` |

## 2. 三栏管理 UI（直观 / 好维护）

路径：客户端 → 技改方案（`gms-ui/src/views/client/skillScheme/`）

```
┌─ 方案列表 ─────┬─ 技能树（图标）────┬─ 技能详情 + 等级宽表 ──────────────┐
│ 客户端版本(锁)   │ [图标] 技能名 [改]   │ 头: 图标+名称+ID；只读/编辑态       │
│ 技改A ★激活     │ 搜索 / 只看差异      │ 表: Lv | 各字段 | V1对照 | Δ高亮     │
│ 技改B  [复制]   │                      │ 满级置顶；输入即保存               │
└─────────────────┴──────────────────────┴───────────────────────────────┘
```

- 图标：`/static/game-assets/skill/{id}.png`（复用资源中心 `AssetService`）；缺图灰占位。
- 字段列由后端 `SkillFieldMeta` 驱动（`fieldMeta` API），加字段只改 meta + `applySchemeFields`，UI 自动出列。
- 组件拆分：`SchemeList.vue` / `SkillTree.vue` / `LevelEditor.vue`，主页面只做编排。

## 3. 目录导入（P2）

- `GET /skillScheme/v1/scanSource?sourceDir=...` 扫描客户端 Data 根下 `Skill/` 的 `.img/.wz/.nx/.xml` 清单（只列文件，不裸读裸拷二进制）。
- `POST /skillScheme/v1/initBaseline {sourceDir}` 以 **SkillFactory 的 WZ 数值镜像**为权威初始化第一版，目录仅写入 `source_dir` 溯源。
- 理由：跨端 img/nx 解析需 orange-wz MCP（AGENTS.md 硬门禁），不适合放进 7×24 服务端运行时；服务端自身 WZ 已是「客户端版本」数值镜像，更稳且无密钥风险。

## 4. 运行时覆盖包（2R）

- **Opcode**：`SKILL_STAT_OVERRIDE = 0x3745`（服务端 `SendOpcode.java:400`，客户端 `PacketSwitch.cpp:441/824/1229`）。
  - 纠正：旧计划写 `0x3743`，但客户端 `PacketSwitch.cpp:439` 已占用为 `SIDE_MENU_SYNC`；`0x3744` 保留 recv twin，故选 `0x3745`，双端核实无冲突。
- **布局**（`PacketCreator.skillStatOverride`，`:4388+`）：
  `short skillCount` + 每技能 `{ int skillId, byte levelCount, 每级 { byte level, byte fieldCount, 每字段 { byte keyIdx, int value } } }`。
  `keyIdx` = `SkillFieldMeta.FIELDS` 顺序；空表 = 清覆盖。
- **服务端推送**：登录（`PlayerLoggedinHandler:277-283`）、方案激活广播（`SkillSchemeManager.broadcast`）。
- **客户端落地**：
  - `SkillStatOverrideCache`（登记被覆盖技能，用于清包回退）。
  - `SkillData::apply_overlay/clear_overlay`（`SkillData.cpp:267/295`），独立 `overlay_stats` 表不污染 NX 缓存。
  - `SkillData::get_stats`（`:248`）优先返回 overlay 副本，无覆盖回退 `Skill.nx`。
  - `SkillStatOverrideHandler`（`CommonHandlers.cpp:202`）解析 0x3745；空包清全部 overlay。
  - 换图**不清**覆盖（`SetFieldHandlers` 未改）：方案是全局状态，与地图无关；只在收到空包时清，避免 UI 回退而服务端仍用技改值的不一致。

## 5. 字段口径（逐条，已核对源码）

| 字段 | 服务端 StatEffect | 客户端 Stats | 覆盖支持 |
|------|-------------------|--------------|----------|
| damage | `int damage`（百分整数，如 150） | `float damage = WZ/100` | 是（下发百分整数，客户端 /100） |
| attackCount | `int attackCount` | `uint8_t attackcount` | 是 |
| mobCount | `int mobCount` | `uint8_t mobcount` | 是 |
| mpCon | `short mpCon` | `int32_t mpcost` | 是 |
| hpCon | `short hpCon` | `int32_t hpcost` | 是 |
| matk | `short matk` | `int32_t matk` | 是 |
| fixdamage | `int fixdamage` | `int32_t fixdamage` | 是 |
| bulletCount / bulletConsume | `short` | `uint8_t`/`int16_t` | 是 |
| time | `int duration`，**存秒**（`loadFromData:241` 直接赋值；`AbstractDealDamageHandler:432` `SECONDS.toMillis(getDuration())` 佐证） | 客户端 Stats **无此字段** | 服务端生效，UI 无法叠加（首版边界） |
| cooltime / x / y / watk | `int` | 客户端 Stats 无字段 | 服务端生效，UI 无法叠加（首版边界） |

`StatEffect.applySchemeFields`（`:1962`）`time` 不乘 1000，与 `loadFromData:241` 完全一致（曾发现 1000 倍偏差 bug 并修正）。

## 6. 战斗权威

伤害计算 95 处走 `SkillFactory.getSkill(...).getEffect(...)`（如 `AbstractDealDamageHandler:406/432/438`），激活时 `applyToSkillFactory` 直接改这些 `StatEffect` 实例 → **服务端伤害/消耗以方案为准**。客户端覆盖只保证 Tooltip/预判一致；不一致时战斗仍对。

## 7. 验证结果（逐条）

| 项 | 结果 | 证据 |
|----|------|------|
| 服务端编译 | PASS | `mvn -q -DskipTests compile` `MVN_EXIT=0`（多轮） |
| 前端 skillScheme 类型检查 | PASS（我的 8 个错误已清零） | `vue-tsc`：仅剩 `views/game/file/index.vue` 3 个既有错误（未触碰） |
| 前端打包 | PASS | `npx vite build --config vite.config.prod.ts` `VITE_EXIT=0` |
| 客户端编译 | **未执行** | 执行时已有 MSBuild(cl.exe) 在运行（PID 2804/57372），按记忆教训不并发构建避免 PDB 竞争；仅完成静态一致性检查（新 cpp 已入 vcxproj + filters、无重复定义、const_cast 有项目惯例） |
| 真机联调 | **未验收** | 见诚实边界 |

## 8. 诚实边界

1. **真机未验收**：未进游戏验证登录覆盖包、Tooltip 与伤害一致性；客户端产物未构建/未部署。
2. **客户端能力边界**：`time/cooltime/x/y/watk` 在客户端 `Stats` 无对应字段，覆盖包虽下发但客户端忽略 → 这些字段的 UI 展示仍为 NX 原值；服务端战斗正确。若要 UI 也一致，需扩展客户端 `Stats` 结构（后续版本）。
3. **`SkillData::get(id)` 空壳**：Skill 根未装载时构造的空壳不进缓存；若覆盖包早于技能资源装载到达，相关技能可能无 overlay。首版按登录时序（资源先装载）设计，未做极端竞态兜底。
4. **数据库**：新增 2 张表（Flyway `V1.11.20`），未直接操作库内数据（无 DML 授权）；需服务端重启由 Flyway 建表。
5. **`技改.xls`**：仅作策划对照清单，未做自动导入（名称→ID 映射需人工确认），符合计划非目标。
6. **P0 三菜单**：从 S10 移植 ClientPath/Asset/Icon 后端到 s9，编译通过；页面实际点击验收需服务端重启后完成。

## 9. 四项 UI 问题修复（2026-11-23 用户实测反馈，点到面一次性修完）

| # | 用户问题 | 根因（行号实证） | 修复 |
|---|----------|------------------|------|
| 1 | 初始化能否多次点、是否覆盖第一版 | `index.vue:96-107` 旧逻辑对已有基线仍弹确认且传 `force=!!baseline`（**已有基线时传 true=直接覆盖**）；后端 `initBaseline:67` 仅靠 force 控制 | 前端：`SchemeList.vue` 已有基线时按钮 disabled + tooltip，`index.vue:initBaseline` 直接拒并提示；后端拒绝文案收紧。双保险，界面上无法重复初始化 |
| 2 | 版本无开启状态、应互斥唯一 | `SchemeList.vue:15-17` 旧逻辑只在副本显示"激活"tag，基线无入口；已开启方案未禁用按钮 | `SchemeList.vue`：`★ 已开启`醒目 tag + 左侧色条；已开启的按钮 disabled；**基线也能"切回此版本"**（=清覆盖回 NX），实现真正互斥唯一（全局 active=1） |
| 3 | 技能应分大职业→几转→点开才显示技能 | 旧 `SkillTree.vue` 一上来 `filteredIds` 平铺全部技能 | 后端新增 `skillTree` 接口（`SkillTreeClassify` 职业/转数 + `SkillFactory.getSkillDesc` 描述）；`SkillTree.vue` 重写为三级懒加载（职业→几转→技能），新手/单转职业直接列技能不显示转数层，搜索时跨职业扁平结果 |
| 4 | 满级行在最上、技能只有等级没内容、字段全空 | `LevelEditor.vue:96-97` 满级置顶排序；无 desc；`:27-28` 用 `fieldKeys.includes(column.dataIndex)` 判断，Arco bodyCell 插槽 `column.dataIndex` 为空 → 判断失败 → **字段列全空白**（截图实证，DB fields_json 有值已用 dbx SELECT 核实） | 等级严格升序 1→N；详情头显示 String.wz `desc`；去掉 dataIndex 判断，改 `column.key` 与显示/编辑同源，`else` 分支兜底所有字段列 |

验证：服务端 `mvn compile` PASS；前端 skillScheme `vue-tsc` 0 错误、`vite build` PASS；DB 数据只读 SELECT 核实（skill 1001004 damage 165→260 有值，非后端缺数据）。新增接口 `GET /skillScheme/v1/skillTree`。

## 10. 涉及文件清单

**服务端**：`controller/SkillSchemeController.java`、`service/skill/{SkillSchemeService,SkillSchemeManager,SkillFieldMeta}.java`、`dao/entity/{SkillSchemeDO,SkillSchemeEntryDO}.java`、`dao/mapper/{SkillSchemeMapper,SkillSchemeEntryMapper}.java`、`db/migration/V1.11.20__skill_scheme.sql`、`StatEffect.java`、`SkillFactory.java`、`SendOpcode.java`、`PacketCreator.java`、`PlayerLoggedinHandler.java`、`application.yml` + i18n。

**前端**：`api/skillScheme.ts`、`router/routes/modules/client.ts`、`views/client/skillScheme/{index.vue,components/*.vue}`、`locale/{zh-CN,en-US}.ts`。

**客户端**：`Character/SkillStatOverrideCache.{h,cpp}`、`Data/SkillData.{h,cpp}`、`Net/Handlers/CommonHandlers.{h,cpp}`、`Net/PacketSwitch.cpp`、`MapleStory.vcxproj(.filters)`。

**P0 移植（S10→s9）**：`ClientPathController/AssetController/IconController`、`ClientPathService/AssetService/GameIconService`、`service/asset/*`、`ItemIconFiles/SharedIconFiles`、`AssetProperties/IconStaticConfig`、6 个 DTO、`PoseFrameExtractService` 精简桩、`ClientDataPath`、`V1.9.12__client_path_asset_hub.sql`、i18n。
