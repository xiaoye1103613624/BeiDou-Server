-- ============================================================
-- 套装花名册数据迁移：beidou_s9.xy_set_item -> beidou.xy_set_item
-- 生成时间：2026-11-17
-- 源库：beidou_s9（旧 BeiDou-Server / xy 分支，61 行权威数据）
-- 目标库：beidou（本服务端 BeiDou-Server_s9 连接的库，application.yml:18）
-- 说明：
--   1. 两库位于同一 MySQL 实例（127.0.0.1:3306），故用跨库 INSERT...SELECT，
--      数据在库内流转、零转码失真（中文名/tiers_json 原样保留）。
--   2. 源表比目标表多 set_name_zh / set_name_en 两列，目标表无对应列，
--      故字段逐个列出、跳过这两列。
--   3. set_id 为 UNIQUE，加 ON DUPLICATE KEY UPDATE 保证脚本可重复执行（幂等）。
--   4. 目标表当前 0 行；导入后应为 61 行。
-- ============================================================

INSERT INTO beidou.xy_set_item
    (`id`, `set_id`, `set_name`, `complete_count`, `item_ids`,
     `enabled`, `sort_order`, `remark`, `tiers_json`, `create_time`, `update_time`)
SELECT
    s.`id`, s.`set_id`, s.`set_name`, s.`complete_count`, s.`item_ids`,
    s.`enabled`, s.`sort_order`, s.`remark`, s.`tiers_json`, s.`create_time`, s.`update_time`
FROM beidou_s9.xy_set_item s
ON DUPLICATE KEY UPDATE
    `set_name`      = VALUES(`set_name`),
    `complete_count`= VALUES(`complete_count`),
    `item_ids`      = VALUES(`item_ids`),
    `enabled`       = VALUES(`enabled`),
    `sort_order`    = VALUES(`sort_order`),
    `remark`        = VALUES(`remark`),
    `tiers_json`    = VALUES(`tiers_json`),
    `update_time`   = VALUES(`update_time`);

-- 核验：应为 61 行、61 个不同 set_id
-- SELECT COUNT(*) AS rows, COUNT(DISTINCT set_id) AS ids FROM beidou.xy_set_item;
