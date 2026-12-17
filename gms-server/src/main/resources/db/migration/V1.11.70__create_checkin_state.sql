-- =====================================================================
-- V1.11.70 每日签到状态表（收编自 db/extensions/daily_checkin_standalone.sql）
--
-- 说明：V1.11.68__daily_gift_state.sql 建的是「每日礼物」表（192 原生 28 天），
--       与每日签到（DailyCheckinService）不是同一功能，不可互相替代。
--       此前签到建表只存在于 db/extensions 手工脚本，未纳入 Flyway。
-- 幂等：CREATE TABLE IF NOT EXISTS；不触碰 characters 表。
-- 降级：表缺失时服务端内存态工作，建表后即开始持久化。
-- =====================================================================
CREATE TABLE IF NOT EXISTS `checkin_state` (
  `characterid`      INT  NOT NULL COMMENT '角色ID，主键',
  `checkinDay`       INT  NOT NULL DEFAULT 0 COMMENT '本28天周期最后已领取天数(0..28)',
  `checkinClaimed`   INT  NOT NULL DEFAULT 0 COMMENT '本周期28天已领取位掩码',
  `checkinLastClaim` BIGINT NOT NULL DEFAULT 0 COMMENT '上次领奖时刻(epoch millis，24h gate)',
  PRIMARY KEY (`characterid`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '每日签到状态表（28天周期+24h gate）';
