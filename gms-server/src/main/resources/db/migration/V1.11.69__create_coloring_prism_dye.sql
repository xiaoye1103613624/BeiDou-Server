-- =====================================================================
-- V1.11.69 七彩棱镜染色持久化表（收编自外部文档 装备染色功能/七彩棱镜染色功能实现指南.md §3.2）
--
-- 背景：ColoringPrismStorage.java:4 引用 resources/db/extensions/coloring_prism_zh.sql
--       （"由运维手工执行"），但该文件从未落库 → 运行报
--       Table 'beidou.coloring_prism_dye' doesn't exist，代码 memory-only 降级。
--       本迁移把建表纳入 Flyway，启动自动执行，堵住"脚本只在外部文档"的缺口。
--
-- 语义：主键用背包实例 ID（inventoryitemid），两件同模板装备可不同色；
--       下发客户端只带 itemId + HSL，不传 inventory PK。
-- 幂等：CREATE TABLE IF NOT EXISTS；不触碰 characters/inventory 等既有表。
-- 列定义与 ColoringPrismStorage.java:96-168 的 INSERT/SELECT/DELETE 完全一致。
-- =====================================================================
CREATE TABLE IF NOT EXISTS `coloring_prism_dye` (
  `inventoryitemid` INT UNSIGNED NOT NULL PRIMARY KEY
    COMMENT 'FK inventoryitems.inventoryitemid；背包实例ID',
  `characterid`     INT NOT NULL COMMENT '角色ID',
  `itemid`          INT NOT NULL COMMENT 'WZ 模板ID，给客户端用',
  `hue`             FLOAT NOT NULL DEFAULT 0 COMMENT '色相',
  `sat`             FLOAT NOT NULL DEFAULT 0 COMMENT '饱和度',
  `light`           FLOAT NOT NULL DEFAULT 0 COMMENT '明度',
  `updated_at`      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    ON UPDATE CURRENT_TIMESTAMP COMMENT '最后染色时间',
  KEY `idx_coloring_char` (`characterid`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '七彩棱镜染色持久化（每背包实例独立颜色）';
