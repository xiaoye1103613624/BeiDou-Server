# 客户端有 / 服务端无：装备道具全量同步（2026-11-20）

## 需求与决策

用户拍板：**客户端有的装备、道具，服务端全部要同步补齐**。
决策项（用户 2026-11-20 选择）：范围=全量 57,140 个；名字源=图鉴站抓取（实测后改本地完整表，见下）；不支持号段=号段/槽位一起扩展；流程=直接开干。

## 根因回顾（为何 !item 报"不存在"）

- 截图 4 行 `[Notice] 物品id 1072521/1112429/1112422/1112426 不存在` = `message_zh_CN.properties:296` 的 `ItemCommand.message3`。
- 判定链：`ItemCommand.java:56` `ii.getName(itemId)==null` → `ItemInformationProvider.getName:1397` → `getNameDesc:1402-1418` → `getStringData:208-291` 查 `String.wz/Eqp.img` 的 `Eqp/<类别>/<id>/name`。**客户端 img 全程不参与**。
- 号段映射：1072521→`Eqp/Shoes`；111242x→`Eqp/Ring`（`getStringData:261-269`）。
- s9 的 `wz/String.wz/Eqp.img.xml`(866KB) 与 `wz-zh-CN/...`(976KB) 都缺这 4 个 id。

## 关键取证结论（行号级）

| 事实 | 证据 |
|---|---|
| 图鉴站不全 | maplestory.io GMS-200：`1112429`=Explorer's Magical Ring、`1072521`=Beryl Maple Shoes，**`1112422`/`1112426` 返回 404**；整表 `/item` OOM。mxd.dvg.cn 无稳定按 id API。 |
| 本地有完整中文表 | `E:\project\BeiDou-Server\wz-zh-CN\String.wz\Eqp.img.xml`（8.48MB，UTF-8，73,143 个 name 节点），含全部 4 个目标 id 的真实中文名（1072521=冒险岛宝石靴 / 1112422=炫色板戒指 / 1112426=蒲公英戒指 / 1112429=冒险家的魔法之戒）。 |
| 服务端加载机制 | `DataProviderFactory.java:35-44` + `WZFiles.java:32-46` + `RuntimePaths.java:40-59`：语言目录存在时用 `LocalizedDataProvider`（zh-CN 优先，整表命中即用，缺失回退 base）。`LocalizedDataProvider.java:13-17`。 |
| 缺属性表不崩溃 | `getEquipById:1246-1251` 先 `new Equip` 再 `getEquipStats`；`getEquipStats:592-593` 缺表返回 null，`:1251 if(stats!=null)` 守卫 → 生成属性全 0 的 Equip，不抛异常。 |
| 192 服务端 XML 可复用 | `E:\MXD\【2023.8.8江浩生日福利】怀旧岛192整合版\MapleServer192\wz\Character.wz` 含 4 个目标属性 XML，UTF-8，与 s9 同格式，无需 orange-wz 转 key（转 key 门禁只针对加密 .img）。覆盖缺口 37,774/55,841（67%）。 |

## 缺口规模

- Character 缺 55,841 个 img（Hair 15,137 / Face 11,213 / Weapon 6,963 / Accessory 3,865 / Cap 3,839 / Ring 2,086 / Shoes 1,881 …）
- Item 缺 1,299 个
- 合计 **57,140**；其中完整中文表有 name 的 25,599 个（45%）
- 明细见 `evidence/gap_manifest.json` + `evidence/gap_summary.md`

## 已完成

1. ✅ 全量缺口清单产物（patches/gen_gap_manifest.py）
2. ✅ 名字表合并（patches/merge_eqp_names.py）：
   - `wz-zh-CN/String.wz/Eqp.img.xml` +27,769 节点
   - `wz/String.wz/Eqp.img.xml` +27,264 节点
   - 均备份 `*.bak-namesync-20261120`
   - DOM 解析校验通过（evidence/VerifyEqpXml.java），4 个目标 id name 均可读

## 已完成（2026-11-21 收尾）

3. ✅ 名字表二次合并（Hair/Face 5 位 id）：第一次合并漏了 5 位 id（Hair 25,121 / Face 14,227），修复 parse_big 后补 +37,301 节点/表，DOM 校验 + 抽样名字可读（如 Face 20030=男脸030-傲视）。
4. ✅ 属性表迁移三路并进：
   - 192 服务端 XML 直拷 37,771 个（Character）+ 804 个（Item）——UTF-8 同格式，无需转 key；
   - 客户端加密 img 经 orange-wz 批量解析 info 数值属性→重建服务端 XML（patches/export_client_props.py，load_files+query_nodes 批量，实测 18,044 个仅 1 分钟）导出 17,977 个（Character）+ 482 个（Item）；
   - 跳过个别 GBK 解析失败 img（orange-wz `IMG 解析失败`），最终 Character 仍缺 67 / Item 仍缺 13（共 0.12%，坏文件）。
5. ✅ 号段映射扩展（`ItemInformationProvider.getStringData` + `ItemConstants.isWeapon`）：
   - Cape `1102000-1103000` → `1100000-1110000`（客户端 110xxxx 1761 个）；
   - Shield `1092000-1100000` → `1090000-1100000`；
   - Weapon `1300000-1800000` → `1210000-1800000`（客户端 121xxxx-129xxxx 865 个）；
   - 刻意不动 `116xxxx` 口袋段（与宠物座位 BP33 冲突，MEMORY 红线）。
6. ✅ 客户端槽位核对：`EquipSlot.h` 已含 SHOES=7 / RING1-4(111xxxx Ri) / WEAPON=11(1x 武器)，4 个目标 ID 槽位全覆盖，**无需改客户端代码**（避免 REA/IDA 风险）。
7. ✅ 验证：`mvn -o -pl gms-server compile` BUILD SUCCESS（Exit 0，class 已重编译 00:00）；`VerifyFinal.java` 用服务端真实 XMLDomMapleData 端到端 4/4 PASS（名字+属性节点均可读）；号段抽样 1212000/1242000/1090000/1108702 名字可读；全树 DOM 抽样 160 个全过。

## 追加收尾：80 个"坏文件"真相 + 密钥统一（2026-11-21）

用户问：坏文件是转码问题还是缺信息？能否从小册子补？→ 逐层查明，**三种原因，都不是简单的"坏"**：

1. **47 个是 key 不匹配（不是转码/缺信息）**：魔数 `73 f8 51 bc`，其余为 `73 f8 6c 77`。实测定位为 **CMS IV（`uX1j6Q==` = `B9 7D 63 E9`）+ 128B GMS DEFAULT_KEY**，即 orange-wz keybox 的「亚洲服务器(低版本)」。用当前客户端 GMS key（`TSPHKw==`）解析报 `IMG 解析失败`。
   - 已用 orange-wz `batch_convert_key(CMS→GMS, verify:true)` 转 47/47 `ok+verified`，魔数变 `73f86c77`，GMS key 实测全部可解析。
   - staging：`E:\project\MapleStory-Client\docs\features\client-item-full-sync-2026-11-20\staging_keyconvert`。
   - **已部署回 live**：`E:\MXD\BeiDou-Client-xy\Data`（用户 2026-11-20 指令"部署必须全部到 live exe/运行目录"），47 个原文件备份为 `*.bak-cmskey-20261121`，live 中已无 CMS 魔数文件。
   - 产物脚本：`patches/convert_key.py` + `patches/deploy_keyconvert.py`。
2. **20 个是查询方式问题**：TamingMob/Cap/Shoes 的大文件 info 节点重名，orange-wz `find_node nodePath=info` 报"命中多个同名节点"，换 `get_node_tree_json` / index 序号即可，不是数据坏。已从 nx 生成 XML 补齐。
3. **13 个 Item 里**：5 个根本不是道具（`0504_src_restore`/`0202bei`/`0360~`/`0370~`/`0399~`，是备份/临时文件）；8 个是**嵌套目录父节点**（如 `0526` 下有 `05260000` 等子道具），非叶子道具。递归扫描 Item.nx 后补了 **8,498 个此前被目录结构遮蔽的叶子道具**（Consume 2467 + Etc 2812 + Install 3219）。

**从小册子补？** 不需要——所有数据在客户端 `.nxcache/*.nx` dump（已用正确 key 解好）里 100% 存在，比图鉴站更可靠。小册子只适合补名字，而名字已从本地完整中文表解决。

**最终结果**：Character.wz 63,485 个 XML / Item.wz 13,387 个 XML，DOM 抽样 200 个全过；Character 缺口归零。

## 验证边界（如实声明）

- **未重启服务端、未真机 !item 发放验收**：改的是服务端 WZ 数据 + Java 号段代码，需重启服务端才生效；重启/真机属用户运维动作，本环境未盲杀进程。
- 验证均为源码/数据层（DOM 解析 + 服务端真实类读取 + 编译），非运行时端到端。
- 服务端加载路径以 RuntimePaths 探测的 jar 位置为准（可能是部署目录而非 `gms-server/wz`）；部署时须确认实际 wzHome，必要时同步到部署目录。

## 部署提醒（用户 2026-11-20 指令）

**以后部署必须全部到 live exe/运行目录**：本次改动的 wz/wz-zh-CN 数据 + 重编译的 classes/jar，部署时须落到实际运行的 live 服务端目录，不能只留在本仓库 `gms-server/`；声明"已部署"前核对 live 产物 SHA（登录器会回滚）。

## 风险与红线

- 服务端正在运行、改 WZ/重启属用户运维动作；本环境不盲杀进程。
- 改客户端槽位枚举有回归风险（见 MEMORY：枚举值必须=官方 BodyPart 绝对值，禁止 POCKET/AUX_WEAPON/六戒冲突）。
- 任何"已生效"声明前须核对服务端实际加载路径 + 重启 + 真机验证。
