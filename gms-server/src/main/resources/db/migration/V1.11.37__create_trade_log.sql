-- 2026-11-30：面对面交易流水审计表。
-- 交易成功（completeTrade）后由 Trade.writeTradeLog 写一条（双向各一条）。
-- 与 logTrade 文本日志并列：文本用于排障，此表用于可查询审计。
CREATE TABLE IF NOT EXISTS `trade_log`
(
    `trade_logid` BIGINT(20)  NOT NULL AUTO_INCREMENT,
    `charid_from` INT(11)     NOT NULL DEFAULT '0' COMMENT '给出物品/金币的角色ID',
    `charid_to`   INT(11)     NOT NULL DEFAULT '0' COMMENT '收到物品/金币的角色ID',
    `meso`        BIGINT      NOT NULL DEFAULT 0 COMMENT '交易金币（税前，双方各自视角）',
    `fee`         BIGINT      NOT NULL DEFAULT 0 COMMENT '手续费',
    `items`       TEXT        COMMENT '物品摘要（itemId x qty，人工可读文本）',
    `mapid`       INT(11)     NOT NULL DEFAULT '0' COMMENT '交易发生地图',
    `trade_time`  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`trade_logid`),
    KEY `charid_from` (`charid_from`),
    KEY `charid_to` (`charid_to`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;
