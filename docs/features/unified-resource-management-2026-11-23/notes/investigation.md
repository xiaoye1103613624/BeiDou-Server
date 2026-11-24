# 调研笔记：统一资源管理

## S9 vs S10 基础设施对照（子代理只读取证）

两名子代理对 `E:\project\BeiDou-Server_s9` 与 `E:\project\BeiDou-Server_S10` 做了逐文件 `diff -q`：

- 逐字节相同：`AssetService`、`GameIconService`、`SharedIconFiles`、`AssetController`、`AssetProperties`、
  `IconStaticConfig`、`ClientDataPath`、`ClientPathController`。
- `ClientPathService.java` 唯一差异：S9 `:124 list.get(0)` / S10 `:124 list.getFirst()`（等价）。
- 差异集中在上层接线：S10 的 `WindowCashShopService`（1769 行）有真实 `syncIcons`/`syncFromClientData`，
  S9（876 行）是两处全零桩；S10 `ItemInformationProvider` 多 4 个扫描 API。

**结论**：S9 注释里反复出现的「S9 未移植 GameIconService/SharedIconFiles/AssetService/ClientPathService」
是移植时的历史误判，底层类其实都在。本次改名/重接而非重新移植底层。

## 客户端路径记忆

- 源码：`E:\project\MapleStory-Client`
- live 客户端：`E:\MXD\BeiDou-Client-xy`（历史记录，须以实际为准）
- 当前服务端：`E:\project\BeiDou-Server_s9`
- 全局 Client Data 路径：`ClientDataPath`（`window_cashshop_client_data_path` game_config，
  `-Dgms.client.data` 覆盖）——路径单点，不改键名、不加新表。

## 共用资源裁决依据

- `SharedIconFiles.normalizeCategory`（:65-78）早已把 `cash/consume/eqp/etc/ins/pet/equip → item`，
  说明项目原本就把所有道具当一类图床存储——「按类型单份」是既有事实，本次只是把它显式化并暴露视图。
- 各业务表（DropDataDO/ShopitemsDO/GachaponRewardDO）只存 itemId，无 name/icon 列；
  唯一存 URL 的是 `xy_cashshop_item.icon_url`。=> 不存在「同 id 多份图」，只需防止新增副本。
- 名字解析：`CashShopItemNames.resolve`（WZ 优先，DB 名回退）与 `ii.getName()` 实时解析并存；
  商城 name 落库是为 WZ 缺失兜底，不引入图片多份。

## 截图来源说明

用户提供截图为管理端菜单（客户端路径 / 新商城客户端同步 / 游戏资源中心 / 技改方案），
对应 `router/routes/modules/client.ts` 的 4 个子路由，非客户端实机截图；无需走 REA/IDA 客户端证据链。
