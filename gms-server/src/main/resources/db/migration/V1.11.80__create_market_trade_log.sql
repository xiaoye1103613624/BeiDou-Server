-- 游戏助手自由市场成交记录（2026-12-21）：HiredMerchant/PlayerShop 购买时落库，
-- 供「成交行情」（七日均价 / 成交量 / 最近成交）聚合查询。
CREATE TABLE IF NOT EXISTS `market_trade_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `itemid` INT NOT NULL COMMENT '道具ID',
    `unit_price` BIGINT NOT NULL COMMENT '单价（每件）',
    `quantity` INT NOT NULL DEFAULT 1 COMMENT '成交数量',
    `buyer_name` VARCHAR(45) DEFAULT NULL COMMENT '买家',
    `seller_name` VARCHAR(45) DEFAULT NULL COMMENT '卖家',
    `channel` INT DEFAULT 0 COMMENT '频道',
    `trade_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '成交时间',
    PRIMARY KEY (`id`),
    KEY `idx_item_time` (`itemid`, `trade_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自由市场成交记录';
