-- ============================================================
-- 2026-11-24 魔女森林倒计时改「活动截止时间」+ 奖池预览展示。
-- 参考端倒计时为活动剩余总时长(HH:MM:SS，如 01:41:59)，非轮换周期。
-- 给 xy_witch_activity_config 增 end_at（活动结束时间 DATETIME，NULL=常驻）。
-- 服务端 WitchConfigManager.secondsUntilEnd() 下发距 end_at 的秒数。
-- ============================================================

ALTER TABLE `xy_witch_activity_config`
  ADD COLUMN `end_at` DATETIME DEFAULT NULL COMMENT '活动截止时间；NULL=常驻(倒计时0)。到期后活动不可抽' AFTER `cycle_minutes`;
