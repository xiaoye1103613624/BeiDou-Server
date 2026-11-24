# 统一资源管理模块（客户端路径 + 图片单源 + 共用资源按类型）— 2026-11-23

## 需求与裁决

用户诉求：
1. 客户端路径只在一处维护，后续默认都用这个路径；
2. 同步的图片只在一处管理，可按客户端目录或业务分类查看；
3. 各功能同步只是**查询**，初始化/同步只调用「资源管理」模块接口维护；
4. 共用资源（如装备道具也用于怪物爆物显示）——按什么逻辑查？
5. 一次性改完。

裁决（设计核心）：
- **共用资源按「规范化类型 + objectId」单份存储**。一张图片只有一个物理键
  `game-assets/<规范类型>/<id>.png`；装备/爆物/商店/抽奖只是「引用业务」，不复制图片、不各存 URL。
- 客户端目录视图、业务分类视图都是 `ResourceCatalog` 的别名，查询时归一，不参与存储。
- 路径唯一源 = `ClientDataPath`（game_config 键 `window_cashshop_client_data_path`，JVM `-Dgms.client.data` 可覆盖）。
- 图片唯一物理存储 = `SharedIconFiles`（`static/game-assets/<cat>/<id>.png`，DB 不存 blob）。
- 唯一维护门面 = `ResourceManageService` + `/resource/v1/*`。

## 关键取证（行号级）

> 两名子代理只读调查的核心发现：**S9 的「未移植」桩注释与事实矛盾**。
> `ClientPathService`/`ClientDataPath`/`SharedIconFiles`/`AssetService`/`GameIconService`/`AssetController`
> 在 S9 均完整存在且与 S10 逐字节相同，唯一真实缺口是 `WindowCashShopService` 里那两个降级桩。

| 事实 | 证据 |
|---|---|
| S9 已有完整路径服务（非桩） | `service/ClientPathService.java:30-137`（getInfo/setPath/validate/listDirectories）；`server/cashshop/ClientDataPath.java:14-21,36-99` |
| S9 已有统一图床（非桩） | `server/icon/SharedIconFiles.java:29-63`（根）、`:65-78`（normalizeCategory 折叠 item 子类型）、`:80-142`（读写） |
| 图片 DB 无 blob，仅 URL 列 | `SharedIconFiles.java:18` 注释；`V1.11.16__xy_cashshop_window.sql:32` `icon_url`；其余 drop/shop/gacha 只存 itemId |
| 三处类别归一化重复 | 后端 `SharedIconFiles.normalizeCategory:65-78`、前端 `utils/mapleStoryAPI.ts:33-43`、`views/dashboard/informationSearch/index.vue:320-326` |
| 两个「未移植」桩实为假 | `WindowCashShopService.java:829-874` 全零返回；`controller/WindowCashShopController.java:25-31` 注释称底层未移植，但底层类都在 |
| 技能图走错 URL 前缀 | `views/client/skillScheme/components/SkillTree.vue:19,44,65`、`LevelEditor.vue:4` 写死 `/static/game-assets/skill/`，服务端映射实际是 `/game-assets/**`（`config/IconStaticConfig.java:27-29`） |
| S9 缺 4 个扫描 API | `ItemInformationProvider` 缺 `itemExists/isCashEquipInFolder/listIdsInItemPack/getEquipDataInFolder`（S10 有 :311/:318/:341/:351） |

## 实现（一次性完成）

### 后端
- 新增 `server/resource/ResourceCatalog.java`：规范类型枚举（item/mob/npc/skill/map/quest），
  把 `cash/consume/eqp/etc/ins/pet/equip/character` 及客户端目录别名折叠到 `item`；
  `listView(canonical|client|business)` 提供三种查看角度；`canonicalize` 处理 `Data/Character` 等路径。
- 新增 `service/ResourceManageService.java`：唯一门面。路径读写委托 `ClientPathService`；
  图片 resolve/ensure 委托 `AssetService`；`categories/describe/info` 提供类型视图与共用关系反查。
- 新增 `controller/ResourceController.java`：`/resource/v1/{path,icon,categories,describe,ensure,info}`。
- 新增 `service/ClientDataSyncService.java`：客户端扫描与图标同步实现。
  - `syncIcons`：经门面补图（不再返回「未开放」），同一 id 只落 `game-assets` 一份；
  - `syncFromClientData`：路径只从门面取，全量扫描 `Character/*.img` + `Item/{Cash,Consume,Etc,Install}` pack
    + 坐骑 226 段，幂等 upsert，每 200 条分批提交（无长事务），图标只绑本地已有 PNG（不触 CDN）。
- `ItemInformationProvider`：移植 S9 缺失的 4 个只读扫描 API（`itemExists`/`listIdsInItemPack`/
  `getEquipDataInFolder`/`isCashEquipInFolder`）。
- `WindowCashShopService`：移除两个假桩，委托 `ClientDataSyncService`，扫描后统一热重载。
- `WindowCashShopController`：更新误导性「未移植」注释与 summary，端点保留兼容。
- i18n：`log_{zh_CN,en_US}.properties` 新增资源日志键。
- **零 DB 迁移、零 DDL/DML**：沿用现有 `game_config` 键与 `icon_url` 列。

### 前端
- 新增 `api/resource.ts`：统一 `/resource/v1` 调用。
- `views/client/assetHub/index.vue`：新增三块——客户端路径（全局唯一，内嵌修改）、资源分类视图
  （规范/客户端目录/业务切换）、共用资源查询（输入类型+ID 看被哪些业务/目录共用、本地图是否存在）；
  保留原补齐能力，分类下拉改为从后端规范类型取。
- `skillScheme` 两个组件的写死 `/static/game-assets/skill/` 改为经 `getIconUrl('skill', id)`（修 URL 前缀错误）。
- i18n：assetHub zh-CN/en-US 新增视图/路径/共用查询键。

## 验证（如实声明）

| 项 | 结果 |
|---|---|
| 后端 `mvn -o -pl gms-server compile` | BUILD SUCCESS（Exit 0） |
| 后端全量 `mvn -o -pl gms-server test` | Exit 0，全部通过 |
| 新增单测 `ResourceCatalogTest`（4 例：item 子类型折叠/共用业务反查/business 视图不拆存储/未知归一） | 4/4 PASS |
| 前端 `npm run type:check` | 我的改动 0 错误；仅 `game/file/index.vue:110-116` 3 处**既有** monaco 类型错误（未触碰该文件） |
| 前端 `npx vite build`（prod） | Exit 0，bundle 成功 |
| 编译产物复核 | `ResourceCatalog/ResourceManageService/ClientDataSyncService/ResourceController.class` 已生成；WCSS 编译产物中「未开放/skipped on S9」桩串已消失 |
| 运行时端到端（真机点击同步） | **未验收**：当前后端 PID 20076 仍加载旧 classes，需重启；带 JWT 的接口实测因 401 未做。声明"已生效"前须重启 + 真机点同步 + 核对日志 |

## 共用资源查询逻辑（回答用户问题）

- 不在各业务各自存图/存 URL：drop/shop/gacha/quest 只存 `itemId`，展示统一 `getIconUrl('item', id)` →
  `/game-assets/item/<id>.png`（`utils/mapleStoryAPI.ts:95-134`）。
- 「装备道具用于怪物爆物显示」= 同一个 `itemId`，读同一份 `game-assets/item/<id>.png`；
  `ResourceCatalog` 把 equip/cash/drop 都归到 `item`，物理只有一份。
- 需要知道「这个 id 被哪些业务用」时，走 `describe(cat,id)`：返回 aliases/clientDirs/businesses +
  本地图是否存在——**按类型反查视图，而非按业务复制资源**。
- 类型判定用 `CashShopTaxonomy.forItemId(itemId)`（装备/坐骑/宠物/特效号段）+ `ItemInformationProvider.isCash`；
  资源类型（item/mob/npc/skill）由 `ResourceCatalog.canonicalize` 归一。

## 风险与回滚

- 扫描同步会写 DB（新增分类/商品/关联）——这是用户要求的「初始化/同步由资源管理接口维护」；分批提交，失败保留已提交批次，重跑幂等。不自动删除既有分类/关联（未移植 S10 的 prune/migrate 破坏性步骤，属最小安全改动）。
- 回滚：本次为新增类 + 两个方法体替换 + 前端组件增强；删除新增文件、还原 `ItemInformationProvider`/`WCSS`/`WCSSController`/assetHub/skillScheme 即可。无 DB schema 变更，回滚无数据迁移负担。
- 真机前需重启后端加载新 classes；重启与点击验收属用户运维动作。

## 产物清单

- 后端：`gms-server/src/main/java/org/gms/{server/resource/ResourceCatalog.java, service/ResourceManageService.java, service/ClientDataSyncService.java, controller/ResourceController.java}`；修改 `ItemInformationProvider.java`/`WindowCashShopService.java`/`WindowCashShopController.java`；i18n 两文件。
- 测试：`gms-server/src/test/java/org/gms/server/resource/ResourceCatalogTest.java`。
- 前端：`gms-ui/src/api/resource.ts`；`views/client/assetHub/{index.vue,locale/*.ts}`；`views/client/skillScheme/components/{SkillTree.vue,LevelEditor.vue}`。
- 本目录：README（本文）、notes/、patches/、builds/。

## 追加：icon_url 批量回填（2026-11-23 15:14）

用户确认「补齐/同步」两条链都要把 `xy_cashshop_item.icon_url` 回填。

- 背景：1843 个商品本地已有 `game-assets/item/<id>.png`（1843 个文件），但 DB `icon_url` 全空；
  前端靠 `getIconUrl('item', id)` 按 id 拼 URL 才显示正常，字段形同虚设。
- 实现：
  - `XyCashShopItemMapper.backfillIconUrl(ids)`：`@Update` + `foreach`，一条 SQL 把
    `icon_url = CONCAT('/game-assets/item/', item_id, '.png')`，只写 `icon_url IS NULL OR =''` 的行（幂等、不覆盖）；
    Java 侧按 `SharedIconFiles.pngExists("item", id)` 过滤，只有本地确有 PNG 才回填。
  - 补齐链 `AssetService.ensure`：收集 `skipped`(本地已有) 与 `cached`(新写入) 的 item id，末尾批量回填。
  - 同步链 `ClientDataSyncService.syncFromClientData`：末尾取全部商品 id，经
    `ResourceManageService.backfillItemIconUrls` 批量回填（单份存储，统一门面）。
  - 两个 RtnDTO 新增 `iconUrlBackfilled`，前端 assetHub / 商城同步汇总展示「URL回填 N」。
- 零 DDL/DML 执行：仅实现代码，未对 live 库实际执行 UPDATE（skill 门禁 17：写库需用户明确授权；
  用户本次是功能改造，不是授权我操作库内数据）。DBX 只读验证 SQL 命中数正常。
- 验证：`mvn test` Exit 0、前端 `vite build` Exit 0。**真机未验收**：需重启服务端 + 点一次
  「补齐缺失」「客户端同步」，确认日志 `backfilled N xy_cashshop_item.icon_url` 且汇总显示回填数。

## 追加：非 item 分类「从目录取 ID」全为 0 的修复（2026-11-23 15:51）

用户报 skill/npc/mob 点「补齐缺失」全是 `请求=0 耗时=0ms`。

- 根因：`AssetService.resolveEnsureIds` 的 `fromCatalog` 原先只对 `item` 生效
  （只查 `xy_cashshop_item`），非 item 分类无任何 ID 来源 → 空列表 → 秒结束不干活。
- DB 侧确认没有任何表存 mob/npc/skill/map/quest 的 ID 全集（全是部分配置集或玩家数据），
  权威全集在服务端 WZ。
- 实现：
  - 新增 `server/resource/ResourceIdCatalog.java`：从服务端 WZ 枚举 ID——
    mob/npc 列 `WZFiles.MOB/NPC` 根目录 `NNNNNNN.img`；skill 读 `String.wz/Skill.img` 7 位节点
    （兜底遍历 `Skill.wz` 各职业包 skill 子节点，与 SkillFactory 同口径）；
    map 读 `String.wz/Map.img` 地区→分区→地图三级数字节点；quest 读 `Quest.wz/QuestInfo.img` 数字节点。
    走 DataProviderFactory（尊重语言回退/RuntimePaths），不裸读客户端 .img。
  - `resolveEnsureIds` 的 `fromCatalog` 扩展到所有分类：item 仍用商品表，其余用 ResourceIdCatalog。
  - 加 `limit`（默认 5000，上限 20000）：mob≈11056 / npc≈18678 个 ID，一次全补会发上万 HTTP 请求超时，
    前端加「单次上限」输入，分批补齐。显式 IDs / ID 区间不受 limit 限制。
  - 修复 `SharedIconFiles.normalizeCategory`：`quests` 未映射导致透传成 `quests`，
    补 `case "quests" -> "quest"`。
  - 前端：`AssetEnsurePayload.limit`、assetHub limit 输入 + 目录来源说明、zh/en i18n。
- XML 直接验证枚举数：Mob 11056 / Npc 18678 / Skill 459 / Quest 2901 / Map≈4418。
- 验证：`mvn test` Exit 0、前端 `vite build` Exit 0、`type:check` 我的改动 0 错误。
- **真机未验收**：需重启服务端 + 对某非 item 分类点「从目录补齐」，确认日志
  `[resource] enumerate <cat> -> N ids` 且 `确保完成 ... 请求=N`（不再是 0）；
  mob/npc 注意 limit 分批。重启与点击属用户运维动作。

## 追加：本地 img 优先 + 远程兜底（2026-11-23 16:15）

用户要求：图标优先解析本地 img 资源，拉不到再从 maplestory.io / 小册子取。

### 关键取证
- 服务端 `wz/*.img.xml` 的 canvas **只有 width/height/origin，没有像素数据** → 服务端自身无法提图。
- 真正像素在 live 客户端加密 `.img`：`E:\MXD\BeiDou-Client-xy\Data\{Skill,Mob,Npc}\*.img`（92/11059/18681 个）。
- maplestory.io 实测：item=200 image/png，但 **skill/mob/npc 全 404**（GMS83 无这些图标）。
- booklet 默认模板域名 `static.mapleartale.com` 实测不可达（000）；用户给的 `mxd.dvg.cn/item_list.php`
  是 SPA + wasm 加密 API，静态 HTML/常见路径均无图标 URL，无法在本次逆向出公开图片模板。

### 实测 CLI 提图（orange-wz DumpPoseFrame，classpath=tools_out+target/classes+jar+lib）
| 分类 | img | 节点路径 | 结果 |
|---|---|---|---|
| skill 1001003 | Data/Skill/100.img | `skill/1001003/icon` | OK 32x32 |
| mob 21 | Data/Mob/0000021.img | `stand/0` | OK 63x58 |
| npc 0 | Data/Npc/0000000.img | `stand/0` | OK 51x67 |

注意：S10 代码用 `key/icon`（无 skill 前缀），但本机客户端实测必须 `skill/<id>/icon`——已按实测修正。

### 实现
- `PoseFrameExtractService.java` 从 20 行桩扩为完整实现：移植 S10 的 `runDump/buildClasspath/
  resolveOrangeWzHome/resolveJavaBin/runProcess`（外部 java 子进程调 `DumpPoseFrame`，60s 超时，
  stdout 含 "OK " 判成功），新增 `ensureSkillIconBytes/ensureMobIconBytes/ensureNpcIconBytes`：
  - skill：`Data/Skill/{jobId}.img` → `skill/<id>/icon`（多 key 候选兼容）
  - mob：`Data/Mob/{id}.img` → `stand/0`/`move/0`/`0`
  - npc：`Data/Npc/{id}.img` → `stand/0`/`0`
  - 路径兼容「配置为客户端根时回退到 Data 子目录」（本机配置值正是客户端根）
  - 提取结果写 `SharedIconFiles` game-assets 单份存储
- `AssetService.ensureIconBytesWithSource` 新增 `extractFromLocalImg`：skill/mob/npc 先走本地 img 提取，
  失败才进原 provider 循环（maplestory.io → booklet）。**本地优先链成立**。
- `BookletIconProvider` 去掉「skill/map/quest 硬编码跳过」，是否支持改由可配置模板决定。
- i18n 补 5 个 `PoseFrameExtract.*` 键（zh/en）。

### 验证与边界
- `mvn -o -pl gms-server test` Exit 0。
- CLI 三条链已用真实客户端 img 实测出 PNG（见上表）；服务层包装已编译通过，但**未在服务端运行时端到端点按钮验收**——需重启后对 skill/mob/npc 点补齐，日志出现 `[图标提取] 已导出` 且 game-assets/skill|mob|npc 下出现 PNG。
- **小册子 mxd.dvg.cn 未接入**：图标走 wasm 加密 API，需要用户提供真实的图片 URL 模板（形如 `https://.../{category}/{id}.png`）才能配到 `gms.assets.booklet.icon-url-template`。若用户能提供，改配置即可，无需改代码。
- 本次未执行任何 DB 写操作；未盲杀进程；未部署到 live。

## 追加：orange-wz 解析能力内嵌 + 三组密钥（2026-11-23 16:30）

用户要求：orange-wz 是 Java 库，应把解析能力内嵌服务端（去掉外部 CLI 子进程），
支持 GMS/CMS/LATEST 三组密钥版本选择；先解析客户端，失败再走公开资源。

### 方案裁决
- 不把 orange-wz 当 Maven 依赖（它是 Spring Boot 4.0.0，会把 Spring 6.2 拖进服务端 Spring 3.2.3）。
- **复制核心解析源码到 `org/gms/wzparser/` 并改包名**：只依赖 JDK + lombok（服务端已有），
  零 Spring/Jackson/gson 冲突。排除了 gui/mcp/wzkey/WzXmlFile 等重依赖类；
  `WzDirectory`/`XmlExport` 用最小空壳满足编译（img 单文件解析用不到整包/导出逻辑）。
- 复制约 40 个类（provider 根 + properties/* + tools/* + audio/*），编译通过。

### 实现
- 新增 `org/gms/wzparser/ImgPngExtractor.java`：进程内提取门面。
  - `KeySpec`：AUTO / GMS(4D 23 C7 2B) / CMS(B9 7D 63 E9) / LATEST(全零 IV)，
    三组共用 128B DEFAULT_KEY；AUTO 按顺序试三个 IV，首个 parse 成功即用；
  - `extract(imgPath, nodePath, spec)`：WzImageFile.parse → getChild 遍历 → WzCanvasProperty.getPngImage → ImageIO PNG 字节。
- 重写 `PoseFrameExtractService`：删除全部外部 CLI 代码（ProcessBuilder/buildClasspath/
  resolveOrangeWzHome/resolveJavaBin/runProcess、ORANGE_WZ_HOME、tools_out、E:/project/orange-wz 硬编码），
  改为直接调 `ImgPngExtractor`；密钥版本由 `gms.assets.img-key-spec` 配置（默认 AUTO）。
- `application.yml` 新增 `gms.assets.img-key-spec: AUTO`。

### 端到端实测（内嵌库，独立 JVM 直调 ImgPngExtractor）
| 分类 | img | 节点 | AUTO 结果 |
|---|---|---|---|
| skill 1001003 | Skill/100.img | skill/1001003/icon | 453B PNG |
| mob 21 | Mob/0000021.img | stand/0 | 2012B PNG |
| npc 0 | Npc/0000000.img | stand/0 | 2459B PNG |

分组密钥验证：mob 用 GMS=2012B(成功)、CMS=EMPTY、LATEST=EMPTY →
证明 AUTO 自动探测确实选中正确 IV（本客户端是 GMS）。mob 的 2012B 与之前 CLI 方案字节数一致，内嵌等价。

### 验证与边界
- `mvn -o -pl gms-server test` Exit 0（期间一次 surefire fork 瞬时崩溃，重试通过）；前端 `vite build` Exit 0。
- **真机未验收**：需重启服务端 + 对 skill/mob/npc 点补齐，确认日志 `[图标提取] 已导出` 且 game-assets 下出现 PNG。
- 公开资源兜底（maplestory.io/小册子）逻辑未变，仍在内嵌提取失败后执行；
  mxd.dvg.cn 图标走 wasm 加密 API，未接入（需用户提供真实图片 URL 模板配 `gms.assets.booklet.icon-url-template`）。
- 未写 DB、未部署 live、未盲杀进程。
