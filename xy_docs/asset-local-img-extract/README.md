# 资源补齐本地提图修复 — 最终实现逻辑

> 功能：游戏资源中心（assetHub）批量补齐图标，修复 1205 个 mob 落到 CDN 超时的问题。
> 实现日期：2026-12-07。范围：BeiDou-Server_s9（gms-server 后端 + gms-ui 前端）。
> 状态：源码 + 单测 + 构建已通过；**真机未部署/未点测，不宣称线上已修复**。

## 一、根因（orange-wz MCP 实测）
9300572/78/81 三个 mob 的 `.img` 自身只有 `info` 节点，像素在 `info.link`（8800009/6400003/8810003）指向的基怪里；
原 `PoseFrameExtractService.ensureActionIcon` 只试 `stand/0/move/0/0`，既不跟随 link、也不认飞行怪 `fly/0` → 本地提取全 empty → 落 CDN 15s 超时 → failed=1205。
证据：`_xy_asset_forensic*.json/.out`（同目录，脱敏）。

## 二、实现逻辑（按文件）

### 后端 gms-server
| 文件 | 改动 |
|---|---|
| `wzparser/ImgPngExtractor.java` | 重构出 `withParsed` 共享 IV 探测/parse/`finally unparse`；新增 `readString(nodePath)` 读 STRING_PROPERTY（用于 info.link）、`listChildNames(parent)` 列出直接子节点（用于动态动作节点）；`extract` 行为不变 |
| `service/chair/PoseFrameExtractService.java` | `ensureActionIcon` 跟随 `info.link` 链（visited 防环、MAX_LINK_HOPS=5）；动作白名单 `stand/0→move/0→fly/0→0` + LIST 子节点动态兜底；落盘仍以请求 id 为键 |
| `service/chair/ItemIconExtractService.java`（新增） | item 本地提图：`Data/Item/<子类>/<4位前缀>.img → <8位id>/info/icon`（iconRaw 回退）；装备 `Data/Character/**/<8位id>.img → info/icon` |
| `service/AssetService.java` | `extractFromLocalImg` 纳入 item；map/quest 显式返回 empty（客户端无图标 canvas，远程兜底）；`ensure` 改为有界并发（min(CPU,8) + Semaphore），新增 `ensure(req, progress)` 回调变体 |
| `service/AssetEnsureTaskStore.java`（新增） | 内存任务表：taskId/状态/done/total/result，完成结果保留 30 分钟 TTL |
| `service/AssetAsyncService.java`（新增） | 提交任务到守护线程池，立即返回 taskId；`assetService.ensure(req, progress)` 上报进度 |
| `service/asset/RemoteFailureBreaker.java`（新增） | 轻量熔断：连续失败 5 次→熔断 60s，成功复位 |
| `service/asset/MapleStoryIoIconProvider.java`、`BookletIconProvider.java` | 注入 breaker，fetch 前 `allow()`；超时/连接异常降 debug + recordFailure；成功 recordSuccess |
| `controller/AssetController.java` | `POST /asset/v1/ensure`、`/ensureMissing` 改为提交任务返回 `{taskId}`；新增 `GET /asset/v1/ensure/status/{taskId}`；`info/resolve/cache` 接口不变 |
| `model/dto/AssetEnsureSubmitDTO.java`（新增） | `{taskId}` 提交响应 |

### 前端 gms-ui
| 文件 | 改动 |
|---|---|
| `api/asset.ts` | ensure/ensureMissing 返回 `AssetEnsureSubmitResult`；新增 `getEnsureStatus` 与 `AssetEnsureStatusResult` |
| `views/client/assetHub/index.vue` | `runEnsure` 改为提交 taskId → 1.5s 轮询 status → 完成/失败展示汇总；路径区改只读 + 跳转「客户端路径」页（唯一维护入口） |
| `views/client/assetHub/locale/{zh-CN,en-US}.ts` | 更新解析顺序/hint 文案；新增 task.submitted/running/failed、path.readonlyHint、path.goEdit；移除旧 path.edit/saved |

## 三、闭环与预留
- 闭环：item/skill/mob/npc 本地 .img 提图；mob link + fly 修复；批量补齐异步化 + 有界并发；远程熔断降噪；三菜单职责收敛；assetHub 路径只读。
- 显式预留：map/quest 客户端 Data 无图标 canvas（orange-wz 搜 icon 0 命中），保留 maplestory.io/小册子远程兜底，**不宣称本地覆盖**。
- 未触碰：客户端玩法、DB 表结构、其他菜单路由。

## 四、验证（已执行）
- `mvn -q -pl gms-server -am -DskipTests compile` → EXIT=0
- `mvn -q -pl gms-server -am -Dtest=PoseFrameExtractLiveTest,ResourceCatalogTest test` → EXIT=0
  - `PoseFrameExtractLiveTest`：Tests run 3, Failures 0, Errors 0, **Skipped 0**（用 live 客户端实测 info.link、link 基怪 stand/0、飞行怪 fly/0、熔断逻辑）
  - `ResourceCatalogTest`：Tests run 4, 全通过
- `npx vue-tsc --noEmit` → EXIT=0
- `mvn -q -pl gms-server -am -DskipTests package` → EXIT=0，产出 `gms-server/target/BeiDou.jar`（118,562,188 bytes）

## 五、真机验收声明
**未部署、未真机点测**。以上均为源码/单测/构建级证据。上线需在管理端「游戏资源中心」实际点一次「补齐缺失」验证：
1. 对 mob 跑补齐，failed 应显著下降（原 1205/5000）；
2. 提交后立即返回、页面显示进度，不再卡 14 分钟；
3. 无 `[图标] CDN 下载失败 ... HttpTimeoutException` 刷屏。
登录器可能回滚 exe/jar，部署后须实时核对 live 产物 SHA 再下"已修复"结论。

## 六、回滚
各改动独立文件，可按功能回退；异步 API 变更后旧前端不兼容（拿到 taskId 当结果），前后端须同批发布。保留旧同步语义为 `AssetService.ensure(req)`（内部仍可用）。
