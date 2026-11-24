-- ============================================================
-- 侧栏统一功能菜单（side_menu）— DB 权威 + Web 可配 + 版本号下发。
-- 客户端 side_menu.json 为本表快照的本地缓存；revision 递增触发热重载。
-- 单表 JSON 快照：菜单树（folder/leaf + order + iconKey + action + arg）
-- 全量存在 json_text，Web 编辑后整体写回并 revision++。
-- ============================================================

CREATE TABLE IF NOT EXISTS `xy_side_menu` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `revision`   BIGINT       NOT NULL DEFAULT 1 COMMENT '菜单版本号，客户端据此热重载',
  `json_text`  MEDIUMTEXT   NOT NULL COMMENT 'side_menu.json 完整快照（UTF-8）',
  `remark`     VARCHAR(255) NOT NULL DEFAULT '',
  `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='侧栏功能菜单 JSON 快照（DB 权威）';

-- 初始快照：与客户端 builtin_seed 对齐（root 叶子+4 目录，带 order）。
INSERT INTO `xy_side_menu` (`revision`, `json_text`, `remark`)
VALUES (1, '{"schemaVersion":1,"revision":1,"features":[],"icons":[],"items":[]}', 'init-seed-replaced-by-web');
