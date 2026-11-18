-- ============================================================
-- 2026-11-18 天气系统持久化（D3 裁剪版）
-- 区域表现 / 季节权重 / map→区域归属 / 天空时间 override 入库。
-- 时钟（minuteOfDay）保持 System.currentTimeMillis() 纯函数，不在此建计数器。
-- 表现层（profiles/palettes 颜色）仍在客户端，服务端只下发 region/bias/tint/season weight。
-- 表注释风格沿用 V1.9.4__add_all_table_comments.sql。
-- ============================================================

-- ---- weather_region：区域表现配置：夜间染色 tint / 强制天空 / 季节权重偏向 ----
CREATE TABLE IF NOT EXISTS `weather_region` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `region_name` VARCHAR(64) NOT NULL COMMENT '区域名，对应 WeatherRegion 枚举名（如 EL_NATH/HENESYS/DEFAULT）',
  `forced_profile` TINYINT(4) NOT NULL DEFAULT '-1' COMMENT '强制天空 profile id（0..8）；-1=按季节随机',
  `tint_rgb` INT(11) DEFAULT NULL COMMENT '夜间染色 0xRRGGBB；NULL=使用枚举默认值',
  `bias_csv` VARCHAR(255) DEFAULT NULL COMMENT '9 列 profile 权重乘子，逗号分隔；NULL=使用枚举默认值',
  `enabled` TINYINT(1) NOT NULL DEFAULT '1' COMMENT '是否启用该覆盖：0=使用枚举默认值',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_weather_region_name` (`region_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='天气区域表现配置：夜间染色/强制天空/季节权重偏向';

-- ---- weather_season_weight：季节×天空 随机权重：每季每 profile 一行 ----
CREATE TABLE IF NOT EXISTS `weather_season_weight` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `season` VARCHAR(16) NOT NULL COMMENT '季节：SPRING/SUMMER/AUTUMN/WINTER',
  `profile_id` TINYINT(4) NOT NULL COMMENT '天空 profile id（0..8：clear,rain,snow,overcast,storm,blizzard,leaves,blossom,sandstorm）',
  `weight` INT(11) NOT NULL DEFAULT '0' COMMENT '随机权重（非负；同季各行不必和为100，roll 时按总和归一化）',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_weather_season_profile` (`season`, `profile_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='天气季节权重：每季每个天空 profile 的随机权重';

-- ---- weather_map_region：地图到区域的归属覆盖：覆盖 mapId 前缀的默认判定 ----
CREATE TABLE IF NOT EXISTS `weather_map_region` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `map_id` INT(11) NOT NULL COMMENT '地图 ID',
  `region_name` VARCHAR(64) NOT NULL COMMENT '归属区域名，对应 WeatherRegion 枚举名',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_weather_map_id` (`map_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='天气地图区域归属覆盖：mapId→WeatherRegion';

-- ---- weather_override：天空/时间 GM override 持久化：只保留一条当前生效记录 ----
CREATE TABLE IF NOT EXISTS `weather_override` (
  `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键 ID',
  `scope` VARCHAR(16) NOT NULL DEFAULT 'global' COMMENT '作用范围：global（当前仅全局）',
  `profile_id` TINYINT(4) DEFAULT NULL COMMENT '强制天空 profile id；NULL=不强制天空',
  `time_minute` INT(11) DEFAULT NULL COMMENT '冻结时钟到当天第几分钟（0..1439）；NULL=不冻结',
  `bare_sky` TINYINT(1) NOT NULL DEFAULT '0' COMMENT '是否隐藏地图自身天空（仅月亮星空）：0=否，1=是',
  `expire_at` BIGINT(20) NOT NULL COMMENT '到期墙钟毫秒 epoch；过期后自动失效（自愈）',
  `enabled` TINYINT(1) NOT NULL DEFAULT '1' COMMENT '是否生效：0=历史记录，不再生效',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_weather_override_active` (`enabled`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='天气天空/时间 override 持久化：含到期时间的自愈记录';
