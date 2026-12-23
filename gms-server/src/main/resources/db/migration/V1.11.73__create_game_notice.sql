-- 游戏助手公告表（2026-12-20）：web 管理维护，客户端倒序查询最近 N 条。
CREATE TABLE IF NOT EXISTS `game_notice` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NOT NULL COMMENT '公告标题（列表显示）',
    `content` TEXT NOT NULL COMMENT '公告正文（右侧详情显示）',
    `notice_type` VARCHAR(32) DEFAULT 'general' COMMENT '公告类型：general/event/update/notice',
    `publish_time` DATETIME DEFAULT NULL COMMENT '发布时间（列表按此倒序）',
    `sort_order` INT DEFAULT 0 COMMENT '手动置顶权重（越大越靠前，倒序查询时优先）',
    `enabled` TINYINT DEFAULT 1 COMMENT '1=启用 0=下架',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_enabled_publish` (`enabled`, `publish_time`),
    KEY `idx_enabled_sort` (`enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='游戏助手公告';

-- 初始示例公告（对齐参考端：最近发布 7 条）
INSERT INTO `game_notice` (`title`, `content`, `notice_type`, `publish_time`, `sort_order`, `enabled`) VALUES
('【置顶】关于内测高级会员领取', '感谢参与内测。高级会员奖励请前往商城-会员中心领取，领取截止日期详见活动公告。', 'notice', '2026-12-11 10:00:00', 100, 1),
('【置顶】关于AGAInMAPLE', 'AGAInMAPLE 版本更新说明：新增游戏助手、优化掉落查询、修复已知问题。', 'notice', '2026-12-10 10:00:00', 100, 1),
('2026年12月18日更新公告', '本次更新内容：\n1. 游戏助手新增怪物图鉴、任务图鉴、排行榜、自由市场等功能。\n2. 优化客户端性能，修复部分场景卡顿。\n3. 调整怪物掉落爆率显示。', 'update', '2026-12-18 10:00:00', 0, 1),
('2026年12月15日更新公告', '本次更新内容：\n1. 新增时装预览功能。\n2. 职业技能详情支持等级切换。\n3. 修复若干已知问题。', 'update', '2026-12-15 10:00:00', 0, 1),
('2026年12月17日更新公告', '本次更新内容：\n1. 自由市场支持七日均价对比。\n2. 排行榜增加人气榜。\n3. 优化公告列表加载。', 'update', '2026-12-17 10:00:00', 0, 1),
('2026年12月14日更新公告', '本次更新内容：\n1. 任务图鉴支持按名称/地区/ID 查询。\n2. 新增任务奖励展示。', 'update', '2026-12-14 10:00:00', 0, 1),
('2026年12月13日更新公告', '本次更新内容：\n1. 游戏助手功能菜单上线。\n2. 首页快捷入口。', 'update', '2026-12-13 10:00:00', 0, 1);
