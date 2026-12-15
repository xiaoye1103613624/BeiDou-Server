-- =====================================================================
-- 192 原生 28 天每日礼物（私有协议 C→S 0x3721 / S→C 0x3722）独立状态表。
-- 运维手动执行一次即可；AI 不执行 DDL。表缺失时服务端自动降级为纯内存状态，
-- 不阻塞角色加载，运维建表后即开始持久化（与 checkin_state 同范式）。
-- 幂等：CREATE TABLE IF NOT EXISTS；不触碰 characters 表。
-- =====================================================================
CREATE TABLE IF NOT EXISTS `daily_gift_state` (
  `characterid`   INT         NOT NULL COMMENT '角色ID，主键；与 characters.characterid 对应，但不修改 characters 表',
  `giftDay`       INT         NOT NULL DEFAULT 0 COMMENT '本周期最后已领取的天数(0..28)；0=尚未领取；超过28天或>48h未领取时由 DailyGiftStore 重置周期',
  `giftClaimed`   INT         NOT NULL DEFAULT 0 COMMENT '本周期28天已领取位掩码(bit0=第1天…bit27=第28天)，由 DailyGiftStore.applyClaim 置位',
  `giftLastClaim` BIGINT      NOT NULL DEFAULT 0 COMMENT '上次领奖时刻(epoch millis)；24小时内不可再领，超过48小时重置整个28天周期',
  `giftMonthKey`  INT         NOT NULL DEFAULT 0 COMMENT '上次领奖所属月份(YYYYMM)；跨月时重置月限(月内premium次数)，由 DailyGiftStore 维护',
  `premiumLeft`   SMALLINT    NOT NULL DEFAULT 1 COMMENT '本月内 premium 额外剩余领取次数；按192协议快照固定下发1，跨月由 giftMonthKey 重置',
  PRIMARY KEY (`characterid`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '192原生28天每日礼物独立状态表（私有协议0x3721/0x3722，不触碰characters）';
