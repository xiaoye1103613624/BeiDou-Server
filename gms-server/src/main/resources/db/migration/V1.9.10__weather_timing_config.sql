-- ============================================================
-- 2026-11-18 天气频率参数 web 可配（用户反馈：天气切换频率太高）
-- 昼夜长度 / 天空重 roll 间隔 / 广播周期三个原硬编码常量落库为单行配置表。
-- WeatherConfigManager.reload() 读表灌入 WeatherService 的 volatile 快照；
-- 表空、行禁用或字段越界 → 一律回退代码默认值（行为与升级前一致）。
-- 时钟仍是墙钟纯函数 floorMod(now, day_length_ms)，不引入任何计数器。
-- 广播周期在 World 启动注册 Timer 时一次性读取：web 改后下次服务端重启生效。
-- 表注释风格沿用 V1.9.4__add_all_table_comments.sql / V1.9.9__create_weather_tables.sql。
-- ============================================================

-- ---- weather_timing_config：天气时序单行配置：昼夜/roll/广播三个频率 ----
CREATE TABLE IF NOT EXISTS `weather_timing_config` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `day_length_minutes` INT(11) NOT NULL DEFAULT '240' COMMENT '游戏一整天对应的现实分钟数（10..1440）；默认 240=4 小时，与旧常量 DAY_LENGTH_MS 行为一致；改小=昼夜过渡变慢（一天更长）',
  `roll_interval_minutes` INT(11) NOT NULL DEFAULT '15' COMMENT '天空自动重 roll 的现实间隔分钟数（1..720）；默认 15',
  `broadcast_interval_seconds` INT(11) NOT NULL DEFAULT '60' COMMENT '天气广播周期的现实秒数（10..600）；默认 60；下次服务端重启生效（Timer 注册时一次性读取）',
  `enabled` TINYINT(1) NOT NULL DEFAULT '1' COMMENT '是否启用该行：0=使用代码默认值',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='天气时序配置：单行控制昼夜长度/重roll间隔/广播周期';

-- 默认行：day_length_minutes=240 保持升级前 4 小时一整天的现行为，体验零变化。
-- WHERE NOT EXISTS 兜底：全新库建表后插入；若该行已被运维删除，回退代码默认值（语义一致）。
INSERT INTO `weather_timing_config`
  (`day_length_minutes`, `roll_interval_minutes`, `broadcast_interval_seconds`, `enabled`, `remark`, `create_time`, `update_time`)
SELECT 240, 15, 60, 1, '默认时序：游戏一天=现实240分钟，重roll间隔15分钟，广播周期60秒', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `weather_timing_config`);
