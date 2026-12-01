-- ============================================================================
-- V1.11.39 — 金币市场（282 jar 业务引擎移植，用户 2026-12-01 拍板完整移植）
--
-- 用途：金币市场订单表 + 成交表。照搬 282 jar
--   net.swordie.ms.world.tms282.mesomarket.MesoMarketStore 的 CREATE_ORDERS / CREATE_TRADES
--   常量（javap 实证：MesoMarketStore.javap.txt:7 / :9）：
--   - 订单表列序/默认值/索引 idx_book(world_id,state,is_buy,price,id) / idx_user_day / idx_char
--   - 成交表 gross_meso/tax_meso + idx_buy / idx_sell
-- 本端口径：DDL 只由 Flyway 随部署执行（DB 已应用到 1.11.38，本脚本为 1.11.39），
--   Java DAO 只做 SELECT/INSERT/UPDATE，禁止在 Java 常量里 CREATE TABLE。
-- 配置 enabled 默认 false，未配置 meso_market_* 时市场关闭，本表无数据写入。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 金币市场订单表（282 tms282_meso_market；一条挂单一行）
-- 状态机：OPEN → FILLED（成交满额） / CANCELLED（撤单）
-- escrow_meso：买单托管的枫币（price*count），撤单退回 pending_meso
-- pending_meso / pending_points：待领取的枫币 / 点券（282 用 User.getMaplePoints，
--   本端映射 CashShop.MAPLE_POINT），领取后 received_count 累加防重复
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `tms282_meso_market` (
  `id`             BIGINT NOT NULL AUTO_INCREMENT COMMENT '订单 ID（282 MesoMarketOrder.id）',
  `created_at`     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（282 用 created_at>=CURDATE() 统计每日下单数）',
  `updated_at`     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
  `world_id`       INT NOT NULL DEFAULT 0 COMMENT '世界 ID（282 worldId）',
  `user_id`        INT NOT NULL COMMENT '账号 ID（282 Char.getUser().getId() / 本端 getAccountId）',
  `character_id`   INT NOT NULL COMMENT '角色 ID（282 characterId）',
  `is_buy`         TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否买单：1 买单（托管枫币）/ 0 卖单（托管点券）',
  `price`          BIGINT NOT NULL COMMENT '单价（282 price）',
  `count`          BIGINT NOT NULL COMMENT '挂单数量（282 count）',
  `trade_count`    BIGINT NOT NULL DEFAULT 0 COMMENT '已成交数量；count-trade_count=剩余，满额置 FILLED',
  `received_count` BIGINT NOT NULL DEFAULT 0 COMMENT '已领数量标记（领取时 += pending_points，防重复领取）',
  `escrow_meso`    BIGINT NOT NULL DEFAULT 0 COMMENT '托管枫币：买单=price*count，卖单=0',
  `pending_meso`   BIGINT NOT NULL DEFAULT 0 COMMENT '待领取枫币（成交/撤单后累加）',
  `pending_points` BIGINT NOT NULL DEFAULT 0 COMMENT '待领取点券（卖方成交/撤单后累加）',
  `state`          VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT '状态：OPEN/FILLED/CANCELLED（282 三态）',
  PRIMARY KEY (`id`),
  -- 282 idx_book：撮合 book 查询（world_id,state,is_buy,price,id）复合索引
  KEY `idx_book` (`world_id`, `state`, `is_buy`, `price`, `id`),
  -- 282 idx_user_day：每日下单数统计（user_id, created_at）
  KEY `idx_user_day` (`user_id`, `created_at`),
  -- 282 idx_char：我的订单 / 领取（character_id）
  KEY `idx_char` (`character_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='金币市场订单表（282 tms282_meso_market 移植）';

-- ----------------------------------------------------------------------------
-- 金币市场成交表（282 tms282_meso_market_trade；每笔撮合一行）
-- gross_meso：成交总额；tax_meso：税额（282 config.tax(gross)，税率默认 10%）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `tms282_meso_market_trade` (
  `id`            BIGINT NOT NULL AUTO_INCREMENT COMMENT '成交记录 ID（282 trade.id）',
  `created_at`    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '成交时间（282 lastTradePrice 按 id 倒序取最近价）',
  `world_id`      INT NOT NULL DEFAULT 0 COMMENT '世界 ID',
  `buy_order_id`  BIGINT NOT NULL COMMENT '买单订单 ID（282 idx_buy）',
  `sell_order_id` BIGINT NOT NULL COMMENT '卖单订单 ID（282 idx_sell）',
  `price`         BIGINT NOT NULL COMMENT '成交单价',
  `count`         BIGINT NOT NULL COMMENT '成交数量',
  `gross_meso`    BIGINT NOT NULL COMMENT '成交总额（282 gross_meso）',
  `tax_meso`      BIGINT NOT NULL COMMENT '税额（282 tax_meso）',
  PRIMARY KEY (`id`),
  KEY `idx_buy` (`buy_order_id`),
  KEY `idx_sell` (`sell_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='金币市场成交流水表（282 tms282_meso_market_trade 移植）';
