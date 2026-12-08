# 远征 Boss 完整信息管理（2026-12-08 已实现）

日期：2026-12-08 ｜ 状态：**P0/P1/P2/P3 全部已实现，构建/单测/真机 API 通过；游戏内真机进场未验**

## 落地记录（2026-12-08）

- **DDL**：V1.11.48（bosslog_daily/weekly bosstype ENUM→VARCHAR；新增 expedition_boss_event_log / expedition_boss_op_log）、V1.11.49（初始化 13 种次数配置）、V1.11.50（修复大写 code→小写，MySQL 大小写不敏感 collation 导致 V1.11.49 的 LOWER+NOT EXISTS 误判，ZAKUM 小写行缺失）。
- **P0 配置化**：`ExpeditionBossLog.BossLogEntry` 扩到 13+1 种（枚举名 == ExpeditionType.name()，PAPULATUS 保留），`entries()` 优先读 `game_config expedition.daily_limit.<小写TYPE>`（0=不限， GameConfig.getValueProp 对 key toLowerCase，故必须小写），`attemptBoss()` 用 `entries()`。
- **逐人伤害占比**：`damage_detail` JSON 每条目新增 `ratio`（服务端算好 2 位小数，damage/totalDamage*100），不改表结构；单测断言 5000/8000=62.50%。
- **P2 审计**：`ExpeditionEventStore` 写事件/操作；`Expedition.start()` 为每个成员记 JOIN，击杀落库后记 KILL；GM 操作（SET_LIMIT/RESET_USAGE）写 op_log。
- **P1 后端**：`ExpeditionBossController`（/expeditionBoss/v1/：getTypes/setDailyLimit/getUsage/resetUsage/getKillLog/getEvents/getOps/getStats）+ `ExpeditionBossService` + `ExpeditionBossQueryStore`（全部只读查询：id 精确 + 名称模糊、分页）。
- **P1 前端**：`views/game/expeditionBoss/index.vue`（4 Tab：类型配置/已用次数/击杀审计含逐人占比/事件统计审计）+ `api/expeditionBoss.ts` + zh/en locale + 路由。
- **顺带修复**：`ImgPngExtractor.java:114`（getChildren List 当 Optional）、`AssetAsyncService.java:6`（缺 AssetEnsureRtnDTO import）、`sponsor/index.vue:367/388`（type:check 阻塞）——均为其它未完成改动，不修则全项目编译不过。

**验证**：`mvn compile/package`、2 个单测类、`yarn type:check`/`yarn build` 全通过；真机 API：getTypes 13 种（ZAKUM 2/SCARGA 1/BALROG 0）、getUsage/getKillLog/getEvents/getOps/getStats 均 code=20000、setDailyLimit ZAKUM→5 后 getTypes 立即读到 5（热更通）、GM 操作审计落库。
**未做**：游戏内真机进场验证次数限制生效与事件审计写入（需开服打一次远征）；用户浏览器侧远征管理页截图确认。

## 一、现状（行号级证据，保留供查）

## 一、现状（行号级证据）

1. **远征类型**：`ExpeditionType.java:31-44` 共 13 种（BALROG_EASY/NORMAL, SCARGA, SHOWA, ZAKUM, HORNTAIL, CHAOS_ZAKUM, CHAOS_HORNTAIL, ARIANT/1/2, PINKBEAN, CWKPQ），每种带 minSize/maxSize/minLevel/maxLevel/注册分钟数（:46-58）。
2. **每日次数限制**：`ExpeditionBossLog.BossLogEntry`（:41-46）只硬编码 **5 种**（ZAKUM 2/日、HORNTAIL 2/日、PINKBEAN 1/日、SCARGA 1/日、PAPULATUS 2/日），`attemptBoss()`（:169-191）校验；其余 8 种远征**无次数限制**。
3. **次数记录表**：`bosslog_daily`（V1.0.3）字段仅 `characterid/bosstype/attempttime`，`bosstype` 是 ENUM 限死 5 种（无法扩展新远征）；`bosslog_weekly` 同构。
4. **击杀审计表**：`expedition_boss_kill_log`（V1.11.47）字段完整（world/channel/type/boss_mob_id/name/leader_cid+name/start_at/kill_at/duration_ms/participant_count/party_member_count/killer_cid+name/mvp_cid+name/mvp_damage/total_damage/damage_detail JSON），索引 4 个（type+time、boss+time、leader+time、time）——**已落库但管理端无查询接口**。
5. **管理端**：`controller/` 下无远征相关 Controller（只有 WildBossController 管野外 boss）。

## 二、功能清单（可做，按优先级）

### P0 配置化管理（替代硬编码）
- `game_config` 新增 `expedition.daily_limit.<TYPE>`（默认沿用现有 2/2/1/1/2，其余 8 种默认 0=不限）；热重载，不重启。
- `ExpeditionBossLog.BossLogEntry` 从 5 种扩展到全部 13 种，`attemptBoss()` 改为按 `GameConfig.getWorldInt("expedition.daily_limit."+type.name())` 取（0=不限），保留周限制开关。
- DDL：`bosslog_daily/weekly` 的 `bosstype` ENUM 改为 VARCHAR(64)（MySQL `MODIFY COLUMN`，按 CLAUDE.md 规范带完整定义+COMMENT），以容纳 13 种。

### P1 管理端查询/操作（新 Controller `ExpeditionBossController`）
- `getTypes`：13 种远征的类型/人数/等级/注册时长/每日次数配置/当前启用状态。
- `setDailyLimit(type, n)`：改次数配置（写 game_config，热重载）。
- `getUsage(world, date, type, cid, name)`：玩家当日/本周**已用次数**查询（支持 ID 精确 + 名称模糊，显示名称）。
- `resetUsage(cid, type, date)`：GM 重置/增加次数（带审计）。
- `getKillLog`：远征击杀审计查询，支持按 日期/大区/频道/远征类型/Boss/队长/击杀者/MVP 筛选；结果含耗时、队伍人数、个人伤害明细。

### P2 审计日志完善
- 现有 `expedition_boss_kill_log` 已覆盖击杀结果（开始/结束/耗时/队员/伤害），补齐**进入/退出/超时/失败**事件审计：新表 `expedition_boss_event_log`（type/角色cid+name/事件类型 ENTER/EXIT/TIMEOUT/KILL/FAIL/时间/耗时/备注），索引同上。
- 所有 GM 操作（改次数、重置次数）写 `expedition_boss_op_log`（operator/action/target/detail/time）。

### P3 统计报表
- 按 Boss/日期聚合：击杀次数、平均/最快/最慢耗时、参与人数分布、热门队长；借 `duration_ms`/`participant_count` 索引直接 SQL 聚合。

## 三、与已做部分的关系

- 不碰 `WildBossManager` 及野外 boss 管理（两套独立）。
- 复用现有 `expedition_boss_kill_log` 表与字段；不改 `Expedition.java` 的击杀回调链（已落库）。
- 次数限制从 `ExpeditionBossLog` 硬编码迁到 GameConfig，**行为等价**（默认沿用现值），无玩法突变。

## 四、验证门禁

- DDL：ENUM→VARCHAR 迁移不丢数据；新表列级 COMMENT 完整；
- 服务端：单测覆盖 13 种类型次数读取 + 0=不限；`mvn package`；
- 管理端：type:check + build；真机：改次数后开一次远征验证限制生效、击杀日志可筛选。

## 五、执行台账（待确认）

- [ ] 0. 用户确认方案范围（P0/P1/P2/P3 全做还是分批）
- [ ] 1. DDL + GameConfig 次数化
- [ ] 2. ExpeditionBossController + Service + DTO
- [ ] 3. 前端远征管理页面
- [ ] 4. 真机验收

## 2026-12-08 中文化 + 时间标准化补丁

用户反馈：①远征类型英文枚举无中文对照；②以后英文/数字枚举常量都要中文描述、下拉框中英对照；③有开始时间就要有结束时间、耗时也要，时间标准格式化（DB 记录到毫秒）。一次性改完：

- **类型中文对照**：`ExpeditionBossService` 加 `TYPE_NAMES`（14 种：BALROG_EASY=炎魔(简单)/ZAKUM=扎昆/HORNTAIL=暗黑龙王/PINKBEAN=品克缤/CWKPQ=女神塔…），`getTypes()` 返回 `nameZh`；前端 `typeLabel()` 显示"ZAKUM（扎昆）"，三个下拉框全部中英对照。
- **事件/操作类型中文**：前端 `EVENT_ZH`（JOIN=加入/KILL=击杀/TIMEOUT=超时/FAIL=失败…）、`OP_ZH`（SET_LIMIT=改次数/RESET_USAGE=重置次数），表格+下拉中英对照；wildBoss 坐标策略 FIXED/RANDOM 也中文化。
- **结束时间 + 标准格式**：击杀审计表新增"结束时间"列（`killAt` 即结束），开始/结束时间统一 `yyyy-MM-dd HH:mm:ss.SSS`；耗时从 `duration_ms` 直出 `HH:mm:ss.SSS`（统计列同）；日期选择器 `format/value-format` 带 `.SSS`。
- 真机验证：`getTypes` 返回 13 种且 `nameZh` 中文正确（unicode 校验 \u708e\u9b54=炎魔），ZAKUM 次数仍为 5；服务无 ERROR；`mvn compile`/`yarn type:check`/`yarn build` 全通过。
