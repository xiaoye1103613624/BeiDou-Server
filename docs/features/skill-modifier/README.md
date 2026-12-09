# 技能修改器（skill-modifier）—— 最终实现逻辑

> 日期：2026-12-08
> 需求/开发详细/测试文档：`xy_docs/skill-modifier/`
> 状态：**代码闭环、构建与单测通过；DDL 未执行、真机短启未验收**（见诚实边界）

## 1. 它是什么

以**客户端技能资源为数据源**、服务端作**管理工具**的技能修改器。与原有「技改方案（运行时覆盖器）」完全并列、数据不混：

| 维度 | 技改方案（旧） | 技能修改器（新） |
| --- | --- | --- |
| 数据源 | 服务端 WZ 镜像（14 字段） | 客户端 Data/Skill/*.img（全属性） |
| 版本 | 无 | 079/083/085，默认版本只读 |
| 输出 | 运行时覆盖包 0x3745 | 写回客户端 .img |

## 2. 最终实现逻辑

### 2.1 版本识别（IV 试探，不猜）
`ClientVersionDetector.detect(dir)` 扫描 `Data/Skill/*.img`，用 `ImgPngExtractor.detectKeySpec`（本需求新增）逐个 IV 试探 parse，多数票定版本：GMS→083 / CMS→079 / LATEST→085；全失败返回 UNKNOWN 由前端手填。
**实测**：083 live 样本 6/6 票 GMS，识别正确（单测日志佐证）。

### 2.2 导入（全属性入库）
`SkillModImportService.doImport`：
1. 识别版本（或手填）→ 建/覆盖版本头（`skill_mod_version`）；
2. 遍历 `Data/Skill/{jobId}.img`（jobId 从文件名枚举，不硬编码职业表）；
3. `SkillModStore.readSkillBook/readAllLevels` 用 wzparser 直读 img，节点路径 `skill/{id}/level/{lv}/{attr}`；
4. 全属性（int/float/short/string/double/long）落 `skill_mod_entry.fields_json`，含 masterLevel/invisible/req/field_types。
选「默认」则 `is_default=1, locked=1`，覆盖时清旧 entry 重建（平移 `SkillSchemeService.initBaseline` 语义）。

### 2.3 编辑（默认只读，副本全属性可改）
`SkillModService.updateEntry`：默认/锁定版本拒绝（复用 `SkillScheme.baseline.readonly` 文案）；副本按字段名合并写入，未传字段保留。字段列由详情的 `attrs` 并集动态生成——**不是固定 14 字段**。

### 2.4 写出（全量 + 单技能）
`SkillModExportService.write`：
1. 按 versionId（或单 skillId）从 DB 取 entry，按 jobId 分组，一个 img 只开一次；
2. 按目标版本 IV 打开 img（`ivOf`），逐属性 `setValue` 保型写回，`setChanged(true)`；
3. `WzImageFile.save(Path)` 落盘——内建 `.bak` + 10 次占用重试 + 原子替换（`WzImage.java:111-160`）；
4. dry-run 只预览清单不改文件。
跨版本写出必须选对目标 IV（未做自动数值换算，AGENTS.md §3.1 硬门禁）。

### 2.5 服务端角色
纯管理工具：导入/解析/编辑/写出 API（`SkillModController` `/skillMod/v1/*`），写操作由 `gms.dev.skill-mod.enabled` 开关控制（默认 false）。**不碰战斗逻辑**，与 `StatEffect.applySchemeFields`/0x3745 覆盖包零耦合。

## 3. 涉及文件清单

**服务端（新增）**：
- `config/SkillModProperties.java`
- `controller/SkillModController.java`
- `dao/entity/SkillModVersionDO.java`、`SkillModEntryDO.java`
- `dao/mapper/SkillModVersionMapper.java`、`SkillModEntryMapper.java`
- `model/dto/skillmod/`（7 个DTO：SkillLevel/SkillWriteReq/SkillNode/SkillDetailRtn/SkillBookRtn/SkillEdge/SkillStringWriteReq）
- `service/skillmod/`（ClientVersionDetector/SkillModStore/SkillModImportService/SkillModExportService/SkillModService）
- `db/migration/V1.11.65__skill_modifier.sql`
- `wzparser/ImgPngExtractor.java`（**修改**：新增 public `detectKeySpec(Path)`）

**前端（新增）**：
- `api/skillMod.ts`
- `views/client/skillModifier/{index.vue, components/VersionList.vue, ImportDialog.vue, SkillGrid.vue, ExportDialog.vue}`
- **修改**：`router/routes/modules/client.ts`、`locale/{zh-CN,en-US}.ts`

**测试（新增）**：`src/test/java/org/gms/service/skillmod/SkillModDetectorTest.java`

## 4. 验证结果（逐条）

| 项 | 结果 | 证据 |
| --- | --- | --- |
| 服务端编译 | PASS | `mvn -q -pl gms-server -DskipTests compile` `MVN_EXIT=0` |
| 前端本模块类型检查 | PASS | `vue-tsc --noEmit --skipLibCheck` 本模块错误数=0 |
| 前端打包 | PASS | `npx vite build --config vite.config.prod.ts` `VITE_EXIT=0` |
| 单测 | PASS | `-Dtest=SkillModDetectorTest` `EXIT=0`；日志 `version detected: key=GMS version=083 votes={GMS=6}` |
| 真实样本读取 | PASS | skill 1001004 level1 damage=165 / mpCon=4，与历史基准一致 |
| DDL 执行 | **未执行** | 仅落 migration 脚本，待用户授权（门禁 17） |
| 真机短启 | **未验收** | 见诚实边界 |

## 5. 诚实边界

1. **DDL 未执行**：`V1.11.65` 只落脚本；未连库、未建表、未做任何 DML（门禁 17，用户未授权）。服务端重启后 Flyway 会自动建表，但本会话未执行。
2. **真机短启未验收**：写出包未在客户端实测加载；`.bak` 回滚/占用重试逻辑来自源码阅读与单测，未做占用实测。**未点测不写"已闭环"。**
3. **085 IV 未实测**：识别候选 LATEST（空 IV）来自 `WzAESConstant` 与跨版本先例推断，未对 085 样本实测确认；识别失败由前端手填兜底。
4. **effect 帧 / icon 位图 / String 文案**：D4 预留，本版未实现写出。
5. **他人 WIP 隔离**：验证编译期间，工作区存在他人未完成的 `PartyQuestService.java` WIP（悬空逗号导致全量编译失败）。本需求用"临时恢复 HEAD→编译→逐行还原"验证，已将该文件**恢复到与开工前完全一致**（git diff 1 insert/2 delete、同一 hunk），未改其任何功能语义。该文件最终仍是他人破损 WIP，需其本人处理。

## 5.6 导入后 NPE 修复（2026-12-08 实测反馈）

**现象**：导入成功（jobs=103/skills=1647/entries=10661）后，加载技能报
`NullPointerException at SkillModStore.resolveSkillDir:59 (Path.of(null))`；前端 toast「请求的数据格式不符」
其实是 `GlobalExceptionHandler:30-35` 把所有 RuntimeException 统一包装成 BODY_NOT_MATCH 的误导呈现。

**根因**：`SkillModImportService` 首次建默认版本分支（version==null）漏存 `sourceDir`/`ivName`
→ DB `skill_mod_version` 的 source_dir/iv_name 为 NULL（截图「IV:—」）→ 后续 `SkillModService.skillBook/skillDetail`
读 `v.getSourceDir()` 为 null → `Path.of(null)` NPE。

**一次性修复（点到面三处）**：
1. `SkillModImportService.java:83` 首次建版本分支补 `.sourceDir(clientDir).ivName(ivName)`（另两分支本就有）；
2. `SkillModStore.resolveSkillDir` 对 null/空/非法路径抛明确 `BizException`，不再 NPE 被伪装成格式错误；
3. `SkillModExportService` 删除重复的 `resolveSkillDir`，改注入并复用 `SkillModStore` 的防御版，堵住写出侧同类 NPE。

**存量数据自愈**：无需 UPDATE——重启后走新代码，页面重新导入一次（覆盖重建分支 `:90-91` 会补存字段）即可。

## 6. 下一步（需用户拍板/授权）

- 授权 DDL 执行（建 `skill_mod_version`/`skill_mod_entry`）→ 才能端到端跑通导入/编辑/写出。
- 真机短启验收写出包（客户端加载 + .bak 回滚）。
- 085 样本实测 IV。
- D4 预留项（effect/icon/String 文案）若要做，另立需求。
