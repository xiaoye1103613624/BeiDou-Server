# 套装系统服务端权威化 — 缓存 + 热更新 + Web 管理 + 客户端下发（完整开发 Plan）

> 个人学习与技术研究用途，单机离线环境。证据驱动，行号级，未真机验收项如实标注。
> 方向由用户 2026-11-18 拍板：**以服务端 `xy_set_item` 表为唯一权威**，启动加载缓存、预留 web 管理、实现热更新。
> 本文是**一次性完整 Plan**，不是实现提交；按 skill 门禁，确认后才进入实现。

## 0. 需求与硬约束

- 用户逐字方向（2026-11-18）：「对已这个表为主，服务端启动增加缓存机制，后续会增加 web 端管理，实现热更新」。
- 历史背景：本服务端 `beidou.xy_set_item` 已导入 61 行权威数据（`beidou_s9` 迁移而来），但**服务端零消费代码**（穷尽 1133 个 Java 文件 + resources + 全文件类型取证：表名仅出现在 migration `V1.11.10__set_item.sql:12`、"套装"仅 `SendOpcode.java:364` 一条注释；opcode `0x175/0x176/0x17A` 在 `SendOpcode.java:367-369` 只定义不发包）。

## 1. 现状取证（行号级，已验证）

### 1.1 服务端（BeiDou-Server_s9，连 `beidou` 库）

| 项 | 位置 | 事实 |
| --- | --- | --- |
| 数据源表 | `beidou.xy_set_item` | 61 行，`set_id/set_name/complete_count/item_ids/enabled/sort_order/remark/tiers_json`，tiers_json 为 `{"schemaVersion":2,"tiers":[{"count":N,"enabled":bool,"stats":{键:值}}]}`，键含 pad/mad/str/dex/int/luk/mhp/mmp/acc/eva/speed/jump/pdd/mdd |
| 数据契约样本 | set 13 强力漫步者套装 / set 32 冒险岛宝石套装 | 档位 count 2/3/4、5/7/8；stats 键名如上（小写缩写） |
| 无消费代码 | 全工程 grep | 表名/特征字段/套装类/发包调用全部零命中（见背景） |
| opcode 已定义 | `SendOpcode.java:367-369` | `SET_ITEM_FINAL_DAMAGE(0x175)` / `SET_ITEM_SKILL_BONUS(0x176)` / `SET_SKILL_BONUS(0x17A)`；0x177 预留 Recv |
| 穿戴触发点 | `Character.java:2791-2798` `equipChanged()` | 已在换装/卸下/卷轴/商城等 14 处调用（`InventoryManipulator.java:675/726/817`、`ScrollHandler.java:175` 等）；内部 `updateLocalStats()` |
| 缓存黄金范本 | `config/GameConfig.java:21-29` | 单例静态缓存 `private static final GameConfig config`；构造时 `ServerManager.getApplicationContext().getBean(ConfigService.class).loadGameConfigs()` 全量读 DB；`add/remove/update`(:31/:55/:73) 增量维护内存 |
| DB 访问范本 | `dao/entity/GameConfigDO.java:21-35` + `dao/mapper/GameConfigMapper.java:12` | MyBatis-Flex `@Table("...")` + `@Id(keyType=Auto)` Lombok `@Data/@Builder`；Mapper `extends BaseMapper<T>` 空接口 |
| Service 范本 | `service/ConfigService.java:47-57` | `@Service @AllArgsConstructor @Slf4j`；注入 Mapper；`selectAll()` 全量加载；CRUD 带 `@Transactional` |
| Web 范本 | `controller/ConfigController.java:22-24` | `@RestController @RequestMapping("/config")` |
| 启动钩子 | `manager/ServerManager.java:26,36-38` | `implements ApplicationRunner`；`run()` 内 `Server.getInstance().init()`；持有静态 ApplicationContext（:29） |
| 热更新范本 | `GameConfig.update()`(:73-120) + `ConfigService.updateConfig()`(:117) | DB 改 → `GameConfig.update(dO)` 同步内存 → 特殊字段额外下发；web 端经 Controller 调用即热更新 |

### 1.2 客户端（MapleStory-Client，当前分支 feature/dev_0.0.1）

| 项 | 位置 | 事实 |
| --- | --- | --- |
| 收包注册 | `Net/PacketSwitch.cpp:416-417,783-784` | `SET_ITEM_FINAL_DAMAGE=0x175` 已注册 `SetItemFinalDamageHandler` |
| 套装展示 | `IO/Components/SetTooltip.cpp:58-128` + `Data/SetItemData.cpp` | 走本地 `set_of()` 查表（读 WZ/txt）；因 img 后端合并 Etc 时漏掉 `SetItemInfo.img`（运行时探针铁证：24 子节点无该文件），当前降级 txt 且 txt 无 set 32 → 1003242 无 tooltip |
| 已提交 commit | `b570ea17` | 套装花名册 `load_from_wz()` + txt 兜底（已锁定） |

## 2. 目标架构（端到端）

```
[web 管理端/运营]  ──CRUD──>  beidou.xy_set_item（唯一权威）
                                    │
[服务端启动] ServerManager.run() ──> SetItemManager.init() ──全量读表──> 静态缓存
                                    │                              （set 定义 + item→set 映射 + 档位）
[穿戴变化] Character.equipChanged() ──> SetItemManager.refresh(chr)
                                    │      ├─ 算件数 → 加成注入 CharStats
                                    │      └─ 发包 0x175/0x176（最终伤害% + 套装展示文案）
[热更新] web PUT /setItem/{id} ──> SetItemService ──DB + SetItemManager.reloadOne()/reloadAll()──> 缓存刷新
                                    │      └─ 广播 0x176 全量下发 → 在线玩家即时生效
[客户端] SetItemFinalDamageHandler(0x175) + 新增 SetItemSkillBonusHandler(0x176)
         → SetTooltip 改用服务端下发文案/档位（不再依赖本地 WZ）
```

## 3. 一次性任务计划（Phase 1–4，全部闭环）

### Phase 1 — 服务端缓存 + 启动加载（本次核心）

1. **Entity**：新增 `dao/entity/SetItemDO.java`，照 `GameConfigDO.java:21-35` 范式，`@Table("xy_set_item")`，字段 `id(Long)/setId(Integer)/setName(String)/completeCount(Integer)/itemIds(String)/enabled(Integer)/sortOrder(Integer)/remark(String)/tiersJson(String)/createTime/updateTime(Date)`。
2. **Mapper**：新增 `dao/mapper/SetItemMapper.java`，`extends BaseMapper<SetItemDO>`（照 `GameConfigMapper.java:12`）。
3. **缓存管理器**：新增 `server/setitem/SetItemManager.java`，完全照 `GameConfig.java` 单例静态缓存范式：
   - `private static final SetItemManager INSTANCE`；内部 `Map<Integer, SetDef> setsBySetId` + `Map<Integer,Integer> itemToSet`（`ConcurrentHashMap`/不可变快照）。
   - `SetDef{setId,name,completeCount,enabled,itemIds:int[],tiers:List<Tier>}`；`Tier{count,enabled,Map<String,Integer> stats}`，用 fastjson2 解析 `tiers_json`（pom.xml:120 已有 fastjson2 依赖）。
   - `init()`：从 `ServerManager.getApplicationContext().getBean(SetItemService.class).loadAll()` 全量读 → 构建两张映射（**原子替换**整个快照，避免半更新）。
   - 查询 API：`getSet(int setId)` / `setOf(int itemId)` / `activeTiers(int setId,int count)` / `allSets()`（供发包与 web）。
   - 加成口径：stats 键（pad/mad/...）→ 本端 `Character` 属性字段，逐键映射（设计时列出完整键表，不猜）。
4. **启动接线**：在 `ServerManager.run()`（:37-38，`Server.getInstance().init()` 之后）调用 `SetItemManager.getInstance().init()`。
5. **属性注入**：在 `Character.equipChanged()`（:2791）内，`updateLocalStats()` 之后或之中调 `SetItemManager.refreshBonuses(this)`，按已穿戴件数把套装 stats 注入 `CharStats`（需读 `updateLocalStats()` 实现确认注入点，用 `addStat` 类 API，不硬改字段）。

### Phase 2 — 发包 + 客户端展示（让 tooltip 真正显示）

6. **服务端发包**：新增 `util/PacketCreator` 套装封包方法（照 README 契约）：
   - `0x175`：short 最终伤害% + int 皮肤 id（注意 s9 该 opcode 现语义，先确认现有 handler 兼容）。
   - `0x176`：count + 每条 `{int setId, byte enabled, string mapleString}`（mapleString = 套装展示文案，服务端按缓存渲染）。
   - 穿戴变化时对本人发包；热更新/登录时全量下发。
7. **Recv 0x177 handler**：新增 `SetItemBonusRequestHandler`（悬停按需拉某 setId 文案），注册到 RecvOpcode/PacketProcessor。
8. **客户端扩展**：
   - `PacketSwitch.cpp` 注册 `0x176`（及 0x17A 如需）handler；新增 `SetItemSkillBonusHandler` 收包塞进客户端缓存。
   - `SetTooltip.cpp:58-128` 改为优先读服务端下发文案（`setId → text`），本地 WZ/txt 降级为「服务端未下发时兜底」；这样服务端一改、客户端即时同步。
   - 关键：客户端仍需在悬停时触发对某 setId 的请求或由登录全量下发，保证第一次 hover 有数据。

### Phase 3 — 热更新（用户明确要求）

9. **Service**：新增 `service/SetItemService.java`，`@Service` + 注入 Mapper，照 `ConfigService.java:47-57`：`loadAll()`（selectAll）、`save/update/delete`（`@Transactional`）。
10. **reload API**：`SetItemManager.reloadOne(int setId)`（读单行→更新缓存单项）与 `reloadAll()`（全量原子替换）；变更后广播 `0x176` 给在线玩家。
11. **触发方式（双通道）**：
    - web：`SetItemController`（`@RequestMapping("/setItem")`，照 ConfigController CRUD）暴露 `GET /list`、`POST /update`、`POST /reload`；运营改表即热更新。
    - GM 命令（可选，便于无 web 时验证）：新增 `/reloadsetitem` command 调 `reloadAll()`。

### Phase 4 — 验证门禁 + 产物

12. **构建**：服务端 `mvn clean package`（JDK 21，pom.xml:32）通过；客户端 MSBuild 强制重编（touch+删 obj，核对 exe SHA 变化）。
13. **验证**：
    - 数据表 61 行 → 启动日志打印「SetItemManager loaded N sets / M mappings」。
    - `setOf(1003242)==32`、set 32 tiers=3 档（服务端日志/单测）。
    - 真机：悬停 1003242 出现「冒险岛宝石套装」tooltip（截图由用户提供，须本端）。
    - 热更新：web 改某套装 set_name → 不重启服务端，客户端 hover 立即变（或 0x176 广播后刷新）。
14. **产物**：本文更新为实现文档；evidence 归档（表名零使用取证、探针 trace、opcode 定义行号、构建日志）；临时调试日志清理。

## 4. 影响面与风险

| 项 | 评估 |
| --- | --- |
| 爆半径 | 服务端新增 ~6 个类 + Character/ServerManager 各 1 处接线 + PacketCreator 发包；客户端新增 2 handler + SetTooltip 数据源改造；不碰既有玩法逻辑 |
| 兼容 | 客户端首次 hover 若服务端未下发，走本地 txt 兜底（当前无 set 32 → 仍不显示）；需保证登录/进入游戏时全量下发 0x176 |
| opcode 冲突 | 0x178/0x179 已被 WORLD_MAP 占用（`SendOpcode.java:361-362`），套装用 0x17A（:369），0x177 为 Recv；已避开 |
| 属性注入口径 | tiers_json 键（pad/mad/str…）→ CharStats 映射需逐键核对，不能猜；这是 Phase 1 最大风险点 |
| DB 安全 | 用户已授权导数据；后续 web CRUD 属新增能力，DDL 已完成（表已存在），Phase 3  CRUD 均为 DML，需用户明确同意后才接 web 写库 |

## 4.5 xy 分支现成实现移植评估（2026-11-18 补充，用户提示"web 管理另一服务端做过"）

已通读 xy 分支整套实现（14 文件）：
- `server/setitem/SetItemManager.java`（667 行）、`SetBonus.java`、`SetBonusColor.java`、`SetSkillMod.java`、`SetTiersV2Parser.java`
- `controller/SetItemController.java`（111 行，list/detail/save/delete/reload/preview/wzImport/meta）、`service/SetItemService.java`（294 行）
- `dao/entity/SetItemDO.java`、`dao/mapper/SetItemMapper.java`、6 个 DTO、`SetItemBonusRequestHandler.java`

**移植结论（关键——不能整套照搬，必须按 s9 现实裁剪）：**

| 组件 | xy 现成 | s9 现状 | 决策 |
| --- | --- | --- | --- |
| web 基建 ResultBody/SubmitBody/BizException/ApiConstant/swagger | 有 | **全有**（ConfigController 已验证） | ✅ Controller/Service/DTO/Entity/Mapper 可直接移植 |
| SetItemManager | 有，但深度依赖 `combat.stat.CombatStatProfile/Provider/Resolver`、`CombatStatFormatter`、`ExtendedEquipRegistry` | s9 **没有**这套 combat.stat 框架；`Character.recalcLocalStats():7449` 是注入点 | ⚠️ **重写轻量版**：保留 DB 缓存 + getSetId + countEquipped + buildSetBonusText；加成注入改走 s9 的 recalcLocalStats |
| Character 套装方法（getSetFinalDamage 等 6 个） | 有 | **没有** | ⚠️ 不照搬，s9 自建最小集或省略（若只做展示不做战斗加成） |
| 发包 `setItemFinalDamageBonus` | xy 版带 combatProfile 多参数 | **客户端 0x175 handler 实解析扩展结构**：final_damage_percent(short)+skin(int)+dam_r/boss_dam_r/normal_dam_r/ignore_pdr/ignore_mdr/crit_rate/crit_dam/pad_r/mad_r(各 short)+fd_count(short)+fd条目+item_drop_prop/meso_drop_prop/damage_reduce(各 short)+可选 asr_r/buff_time_r/stance_prop（`CommonHandlers.cpp:63-102`） | 🔴 **硬约束**：s9 发包必须按客户端这个布局，否则读错位！先确认 s9 现有 0x175 谁在发（当前无人发，客户端 handler 处于空等） |
| Recv 0x177 + Handler | 有 | opcode 未定义、无注册 | ✅ 照搬 Handler 逻辑（setId→text→回包），适配 s9 PacketProcessor |
| 客户端 SetTooltip 数据源 | 本地 WZ/txt | 已提交 b570ea17，本地 WZ 取不到→降级 txt→无 set 32 | ✅ 改服务端下发优先（新增 0x176 handler 填缓存），本地兜底 |

**用户已拍板（2026-11-18）：P1–P4 全做**，web 管理照搬 xy 现成实现。本 Plan 从"待拍板"转为"施工蓝图"，决策点章节仅存档历史。

## 4.6 最终实现记录（2026-11-18，边做边固化）

用户拍板"P1–P4 全做 + web 照搬 xy 现成实现"后的实际落地：

**服务端（BeiDou-Server_s9，全部已落地，mvn compile 通过）**
| 文件 | 改动 |
| --- | --- |
| `dao/entity/SetItemDO.java` / `dao/mapper/SetItemMapper.java` | 从 xy 照搬，字段与 xy_set_item 表完全匹配 |
| `server/setitem/SetBonus.java` | s9 轻量版：去 combat.stat，固定数值 + combatStats 字符串 Map |
| `server/setitem/SetDefinition.java` / `SetSkillMod.java` | 照搬 |
| `server/setitem/SetTiersV2Parser.java` | DB-only 精简版：解析 tiers_json + 反向序列化，去 WZ/combat.stat 依赖 |
| `server/setitem/SetItemManager.java` | DB 权威静态缓存（volatile 不可变映射原子替换）+ reload() + getSetId/countEquipped/getTotalSetBonus/buildSetBonusText + getItemIds + sendSetBonusPackets + refreshOnlinePlayers |
| `util/PacketCreator.java` | `setItemSkillBonusAll/Single` + `writeSetBonusEntry`：0x176 布局 = short count + {int setId, byte enabled, string text, short itemCount, int itemId×N} |
| `net/opcodes/RecvOpcode.java` | +SET_ITEM_BONUS_REQUEST(0x177) |
| `net/server/channel/handlers/SetItemBonusRequestHandler.java` | 0x177 按需回 0x176 单条 |
| `net/PacketProcessor.java` | 注册 0x177 handler |
| `manager/ServerManager.java` | run() 挂 SetItemManager.reload()（Server.init 之后） |
| `client/Character.java` | reapplyLocalStats() 注入套装固定数值（str/dex/int/luk/mad/pad/mhp/mmp）；equipChanged() 发 0x176 |
| `net/server/channel/handlers/PlayerLoggedinHandler.java` | 登录完成后发一次 0x176（保证首次 hover 有数据） |
| `service/SetItemService.java` / `controller/SetItemController.java` | s9 精简版 web CRUD（list/detail/save/delete/reload），写库后自动 reload + 广播 |

**客户端（MapleStory-Client，进行中）**
| 文件 | 改动 |
| --- | --- |
| `Data/SetItemData.h/cpp` | +server_text 缓存 + set_server_text/get_server_text/has_server_text + set_server_mapping（服务端 item→set 覆盖本地） |
| `Net/Handlers/CommonHandlers.h/cpp` | +SetItemSkillBonusHandler：解析 0x176（含 itemIds），填映射+文案 |
| `Net/PacketSwitch.cpp` | +SET_ITEM_SKILL_BONUS=0x176 枚举 + emplace 注册 |
| `IO/Components/SetTooltip.cpp` | set_item() 有服务端文案时按 \r\n 拆行覆盖本地构建（首行=标题，其余=属性行） |

**关键架构决策：0x176 扩包带 item_ids**。原因：live img 后端合并 Etc 时漏掉 SetItemInfo.img（运行时探针铁证），客户端本地 `set_of(1003242)` 取不到 set 32。让服务端在 0x176 里下发 {setId,itemIds}，客户端收到即建 item→set 映射，彻底不依赖本地 WZ——这才是真·服务端权威，也避免老坑重演。

**验证状态**：服务端 mvn compile 通过；客户端强制重编进行中；真机 hover 1003242 + 热更新即时生效待用户提供截图（agent 无 GUI 操作权，如实声明）。

## 5. 决策点（已拍板，存档）

1. **范围**：Phase 1–4 一次性全做（推荐，符合"一次成型"硬要求），还是先做 Phase 1+2（缓存+发包+显示）把 tooltip 打通、热更新/web 随后？
2. **属性加成**：服务端是否也要真正注入战斗属性（Phase 1.5 属性注入），还是本阶段只做"展示文案下发 + tooltip 显示"（加成仍由客户端本地 `Player::apply_set_item_bonuses` 算）？——这决定要不要碰 CharStats 注入点。
3. **客户端数据源切换**：SetTooltip 改为"服务端下发优先、本地兜底"，还是"完全删掉本地读 WZ/txt，只认服务端"？
4. **web 管理**：本次是否连 `SetItemController` CRUD 一起做（含写库 DML），还是只做 reload 接口 + GM 命令、web UI 后续单独迭代？
5. **是否授权进入实现**（确认后按 Phase 顺序一次性做完）。

## 6. 可复用现成基建清单（不重造轮子）

| 能力 | 现成实现 | 复用方式 |
| --- | --- | --- |
| 静态单例缓存 + 增量维护 | `GameConfig.java:21-29,31,55,73` | 照抄结构，换成套装数据 |
| DB Entity/Mapper | `GameConfigDO.java` / `GameConfigMapper.java` | 照抄 Lombok + MyBatis-Flex 范式 |
| Service + 事务 | `ConfigService.java:47-57,89,117` | 照抄 `@Service/@AllArgsConstructor/@Transactional` |
| Web Controller | `ConfigController.java:22-24` | 照抄 `@RestController/@RequestMapping` |
| 启动加载 | `ServerManager.java:26,37-38` | 在 run() 挂 init |
| JSON 解析 | fastjson2（pom.xml:120 已依赖） | 解析 tiers_json |
| 穿戴触发 | `Character.equipChanged():2791` + 14 处调用点 | 挂 refresh |
| opcode | `SendOpcode.java:367-369` | 直接用已定义的 0x175/176/17A |
