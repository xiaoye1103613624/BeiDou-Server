-- ============================================================================
-- 2026-11-23: weather_override 增加 time_mode
--   0 = freeze 定格在 time_minute（原生 GM !weather 语义，FLAG_FROZEN）
--   1 = flow   跳到 time_minute 后继续自然走（用户要的"时间逐渐增加"）
-- 新列默认 0，不影响既有行；用 ALTER 幂等（Flyway 只跑一次，MySQL 无 IF NOT EXISTS
-- 也不需要——V1.11.20 只会被应用一次）。
-- ============================================================================
ALTER TABLE `weather_override`
  ADD COLUMN `time_mode` TINYINT NOT NULL DEFAULT 0
  COMMENT '0=freeze定格 1=flow跳到该点后继续走' AFTER `time_minute`;
