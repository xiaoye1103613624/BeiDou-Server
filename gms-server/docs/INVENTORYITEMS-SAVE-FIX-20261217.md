# inventoryitems 保存报错修复（2026-12-17）

## 现象
```
[ERROR] Error saving chr Admin, level: 350
java.sql.SQLException: Column count doesn't match value count at row 1
  at org.gms.client.inventory.ItemFactory.saveItemsCommon(ItemFactory.java:386)
  at org.gms.client.Character.saveCharToDB(Character.java:8614)
```
V核心补齐后保存角色失败。

## 根因（行号级）
- `ItemFactory.java:369`（旧）`INSERT INTO inventoryitems VALUES (DEFAULT, ?, x12)` = 13 列靠位置。
- DB 表 `inventoryitems` 已被并发会话新增 3 列：`efftinthue`/`efftintchroma`/`efftintbright`（均 DEFAULT 0），从 13 列变 **16 列** → 位置 INSERT 列数不匹配报错。
- `InventoryitemsDO.java` 只映射 13 个业务列，无 efftint 列；`TintStore.java:11-12` 明确 tint 状态全在内存，DB efftint 列暂无业务数据、走默认 0 即可。

## 点到面排查（所有 inventoryitems INSERT）
- ItemFactory.java:369 旧位置 INSERT ← 修复
- ItemFactory.java:520 旧位置 INSERT ← 修复（商户/雇佣）
- inventorymerchant：4列 vs `DEFAULT+3?`=4 ✅
- inventoryequipment：68列，已是显式列名 INSERT（61业务列+其余DEFAULT）✅

## 修复
- 新增常量 `INSERT_INVENTORY_ITEMS`（ItemFactory.java:82-87）：显式列出13个业务列，12个占位符；新增列自动走 DEFAULT，与 INSERT_INVENTORY_EQUIPMENT 防漂移策略一致。
- 两处 INSERT 改为引用该常量（:382、:533）。
- 参数 setInt/setString 顺序与显式列名一一对应（已核对 :387-398）。

## 验证
- Maven `mvn -o compile` EXIT=0（服务端编译通过）。
- DBX 事务实测显式列名 INSERT 在16列表上成功（1 row affected），测试数据已删除（leftover=0）。
- **未重启服务端**：需重启加载新 class 才生效，待用户确认。
