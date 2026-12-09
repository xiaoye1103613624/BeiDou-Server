# TMS282.5 券道具 · 服务端数据层补齐（2026-12-01）

> 用户方案 A：只补服务端数据层，消除客户端/服务端数据不一致导致的道具下发错误；不写发放脚本。
> 关联客户端批次1：`E:\project\MapleStory-Client\docs\features\tms282-item-port-assessment-2026-12-01\PORT-RESULT-batch1.md`

## 1. 问题根因（源码级证据）

- `gms-server/src/main/java/org/gms/server/ItemInformationProvider.java:143-146`：从 `WZFiles.ITEM/CHARACTER/STRING/ETC` 读道具定义。
- `:378-405 getItemData(int itemId)`：`idStr = "0"+itemId`（如 2830642 → `02830642`），按 `idStr.substring(0,4)+".img"` 找分卷（`0283.img`），再 `getChildByPath(idStr)`。
- 服务端 XML 三处原本**均无** 2830642：
  - `gms-server/wz/Item.wz/Consume/0283.img.xml` 不存在（只有 0251/0287 旧分卷）
  - `gms-server/wz/String.wz/Consume.img.xml` / `wz-zh-CN/String.wz/Consume.img.xml` 无 2830 段（grep=0）
- 客户端批次1 已补 `Data/Item/Consume/0283.img` + `String/Consume.img`（SHA 留证）→ 两端不一致，服务端 `getItemData(2830642)` 返回 null → 下发/使用出错。

## 2. 补齐内容（服务端三处 XML）

| 文件 | 大小 | SHA256 | 内容 |
| --- | --- | --- | --- |
| `gms-server/wz/Item.wz/Consume/0283.img.xml` | 12,563 | `914b763f5425395d85617a0c96ae3c8176eed1b48b7e7bf66a4dc0e7c9f8d528` | 新建，19 券属性（8 位键 `0283xxxxx`，canvas 真实尺寸 34x34/34x35 等，slotMax/price/notConsume/notSale/collabo，spec.script/npc） |
| `gms-server/wz/String.wz/Consume.img.xml` | 551,821 | `d5414a9cde3f958486210cdd3c075922892cd0a8c2459afce6955c61c378f065` | 追加 19 节点（简体名） |
| `gms-server/wz-zh-CN/String.wz/Consume.img.xml` | 496,402 | `2781c0c9afff124494cbbf7800595595f8b95e1796aa68cf0f4be0206c8a0715` | 追加 19 节点（简体名+desc，zh-CN 实际生效层，`application.yml:63 language: zh-CN`） |

**19 个 ID**：2830053/2830946/2830957/2830993/2830974/2832535/2832334/2832335/2832950/2830642/2830644/2830645/2830646/2830649/2830653/2830655/2830656/2830657/2830658（含 9 个芙莉莲联动角色套组）。

## 3. 数据来源（非编造）

- 属性/图标 origin：`orange-wz` 从 TMS282.5 `Consume_000.wz/0283.img/0283xxxxx` 全量导出 → `evidence/tms282_19coupons_attrs.json`（客户端仓库）。
- canvas 尺寸：从 live GMS `Data/Item/Consume/_Canvas/0283.img` 解析真实 width/height → `evidence/tms282_19coupons_canvas_sizes.json`。
- 名称/描述：282 String 繁体原文经 `zhconv tw→cn` 转简体（用户硬要求）；样例 2830642 `芙莉莲时装套组`。
- **所有数值均来自源端解析，未编造**（曾误用 1x1 占位尺寸，已用真实尺寸重写）。

## 4. 验证（已执行）

- XML 语法：ElementTree 解析三处均 OK。
- 节点完整：Item 层 19 节点、String 两层各追加 19；抽查 2830642/644/658 三处命中 3/3。
- 简体名：zh-CN 层 2830642 = `芙莉莲时装套组`。
- 键规格匹配 `getItemData`：分卷 `0283.img` + 8 位键 `02830642` 与 `:384/:389` 拼法一致。
- git 改动范围：仅 3 处 XML（2 M + 1 新），无越界。

## 5. 边界 / 未验证

1. **未做真机发包/点测**：服务端需重启加载新 wz XML 才生效；未重启、未验证客户端使用券时服务端是否真正下发成功。
2. **脚本未写（用户方案 A）**：券 `spec.script=consume_2830642` 无对应 `scripts-zh-CN/item/consume_2830642.js`，`spec.npc=9010000`；服务端有了道具定义（不再 null），但用券换外观的发放逻辑仍缺——等外观本体（Character 部件）移植时再补脚本。
3. **英文层用简体名兜底**：`wz/String.wz`（英文基础层）也写简体名（因 lang=zh-CN 生效层为 zh-CN；如切 en-US 会显示简体），如需纯英文可后续补。
4. **未提交 git**：3 处 XML 改动未 commit（用户未要求提交）。

## 6. 备份 / 回滚

- `gms-server/wz/String.wz/Consume.img.xml.bak-tms282-20261201`（原始，SHA 1681ab26…对应客户端那份是另一路径；服务端这份从改前 cp）
- `gms-server/wz-zh-CN/String.wz/Consume.img.xml.bak-tms282-20261201`（从 git HEAD 提取的原始版本，SHA 4f9b45a4…）
- `wz/Item.wz/Consume/0283.img.xml` 为新建，删除即回滚。
