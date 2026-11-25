-- ============================================================================
-- V1.11.29 — 拍卖行数据表（197 TMS280 移植：服务端数据层）
-- 来源：197 sql/chms.sql:35759 auctionequipment / :35861 auctionitems
-- 命名：沿用 s9 现有 inventoryitems/inventoryequipment 的 camelCase + 小写表名风格。
-- 金额：一律 BIGINT（对应 Java long），避免 197 bigint(30) 溢出/符号歧义。
-- 物品快照：本脚本只存「基础字段」（itemid/quantity/position/flag/expiration/
--   owner/giftFrom/petid + 装备核心属性+潜能+197 品级/强化字段），不存 197 的
--   familiar/怪怪卡/剪刀次数/染色/SPP 等全量字段——见 AuctionService 顶部诚实标注。
-- 说明：本脚本只落文件，不执行；何时执行由 lead 决定（Flyway 版本迁移）。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 拍卖道具主表（对应 197 auctionitems）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `auctionitems` (
  `inventoryitemid` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '拍卖条目物品ID（对应客户端 addAuctionItemInfo 的 invId）',
  `type`            TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '道具类型：1=装备 2=其他 3=宠物（对齐 ItemConstants.getInventoryType）',
  `characterid`     INT DEFAULT NULL COMMENT '卖家角色ID',
  `accountid`       INT DEFAULT NULL COMMENT '卖家账号ID',
  `itemid`          INT NOT NULL DEFAULT 0 COMMENT '道具ID',
  `inventorytype`   INT NOT NULL DEFAULT 0 COMMENT '物品所在背包类型',
  `position`        INT NOT NULL DEFAULT 0 COMMENT '物品槽位',
  `quantity`        INT NOT NULL DEFAULT 0 COMMENT '数量',
  `owner`           VARCHAR(45) DEFAULT NULL COMMENT '道具持有人名字',
  `gmlog`           VARCHAR(255) DEFAULT NULL COMMENT '获得道具的日志信息（197 GM_Log，s9 改小写）',
  `petid`           INT NOT NULL DEFAULT -1 COMMENT '宠物ID（-1=无）',
  `flag`            INT NOT NULL DEFAULT 0 COMMENT '道具标志位',
  `expiration`      BIGINT NOT NULL DEFAULT -1 COMMENT '道具自身过期时间',
  `giftfrom`        VARCHAR(45) DEFAULT NULL COMMENT '礼物来源（197 sender 语义）',
  `uniqueid`        INT NOT NULL DEFAULT -1 COMMENT '唯一ID（宠物/戒指 cashId 等价物）',
  `equiponlyid`     INT NOT NULL DEFAULT -1 COMMENT '装备唯一ID（197 equipOnlyId）',
  `espos`           INT NOT NULL DEFAULT 0 COMMENT '装备额外槽位',
  `extended`        INT NOT NULL DEFAULT -1 COMMENT '小背包状态',
  -- 拍卖业务字段（197 bid/meso/expired/bargain/ownername/buyer*/*time/starttime/status）
  `bid`             BIGINT NOT NULL DEFAULT 0 COMMENT '成交报酬（出价），long',
  `meso`            BIGINT NOT NULL DEFAULT 0 COMMENT '标价（单价），long',
  `expiredate`      BIGINT NOT NULL DEFAULT -1 COMMENT '下架到期时间（毫秒时间戳）',
  `bargain`         TINYINT NOT NULL DEFAULT 0 COMMENT '是否可议价',
  `ownername`       VARCHAR(45) NOT NULL DEFAULT '' COMMENT '卖家角色名',
  `buyer`           INT NOT NULL DEFAULT 0 COMMENT '买家角色ID（0=未售）',
  `buyeraccid`      INT NOT NULL DEFAULT 0 COMMENT '买家账号ID',
  `buyername`       VARCHAR(45) NOT NULL DEFAULT '' COMMENT '买家角色名',
  `buytime`         BIGINT NOT NULL DEFAULT 0 COMMENT '购买时间',
  `sellreceivetime` BIGINT NOT NULL DEFAULT 0 COMMENT '卖家领取报酬时间',
  `buyreceivetime`  BIGINT NOT NULL DEFAULT 0 COMMENT '买家领取物品时间',
  `starttime`       BIGINT NOT NULL DEFAULT 0 COMMENT '上架开始时间',
  `status`          INT NOT NULL DEFAULT 0 COMMENT '拍卖状态（对齐 197 type 原值：0 在售/2 已买/4 下架/9 重新上架历史/18 已领报酬/...）',
  PRIMARY KEY (`inventoryitemid`),
  KEY `idx_auctionitems_char` (`characterid`),
  KEY `idx_auctionitems_acc` (`accountid`),
  KEY `idx_auctionitems_unique` (`uniqueid`),
  KEY `idx_auctionitems_status_expire` (`status`, `expiredate`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='拍卖行主表（197 auctionitems 移植）';

-- ----------------------------------------------------------------------------
-- 拍卖装备附表（对应 197 auctionequipment，外键关联 auctionitems）
-- 采用 s9 inventoryequipment 已有的字段子集 + V1.11.28 的 197 扩展（第6槽/品级/强化）。
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `auctionequipment` (
  `inventoryequipmentid` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  `inventoryitemid`      BIGINT UNSIGNED NOT NULL COMMENT '关联 auctionitems.inventoryitemid',
  `upgradeslots`         INT NOT NULL DEFAULT 0,
  `level`                INT NOT NULL DEFAULT 0,
  `str`                  INT NOT NULL DEFAULT 0,
  `dex`                  INT NOT NULL DEFAULT 0,
  `int`                  INT NOT NULL DEFAULT 0,
  `luk`                  INT NOT NULL DEFAULT 0,
  `hp`                   INT NOT NULL DEFAULT 0,
  `mp`                   INT NOT NULL DEFAULT 0,
  `watk`                 INT NOT NULL DEFAULT 0,
  `matk`                 INT NOT NULL DEFAULT 0,
  `wdef`                 INT NOT NULL DEFAULT 0,
  `mdef`                 INT NOT NULL DEFAULT 0,
  `acc`                  INT NOT NULL DEFAULT 0,
  `avoid`                INT NOT NULL DEFAULT 0,
  `hands`                INT NOT NULL DEFAULT 0,
  `speed`                INT NOT NULL DEFAULT 0,
  `jump`                 INT NOT NULL DEFAULT 0,
  `vicious`              INT NOT NULL DEFAULT 0 COMMENT '197 ViciousHammer/addViciousHammer 合并简化',
  `itemexp`              BIGINT NOT NULL DEFAULT 0,
  `itemlevel`            INT NOT NULL DEFAULT 0,
  `flag`                 INT NOT NULL DEFAULT 0,
  `potential1`           INT NOT NULL DEFAULT 0,
  `potential2`           INT NOT NULL DEFAULT 0,
  `potential3`           INT NOT NULL DEFAULT 0,
  `bonuspotential1`      INT NOT NULL DEFAULT 0 COMMENT '197 potential4',
  `bonuspotential2`      INT NOT NULL DEFAULT 0 COMMENT '197 potential5',
  `bonuspotential3`      INT NOT NULL DEFAULT 0 COMMENT '197 potential6（第6槽）',
  `potstate`             INT NOT NULL DEFAULT 0 COMMENT '197 主潜能品级 state',
  `addstate`             INT NOT NULL DEFAULT 0 COMMENT '197 附加潜能品级 state',
  `ringid`               INT NOT NULL DEFAULT -1,
  `limitbreak`           BIGINT NOT NULL DEFAULT 0 COMMENT '197 武器突破上限：突破卷累计',
  `addlimitpoint`        BIGINT NOT NULL DEFAULT 0 COMMENT '197 极限突破石一次性加成',
  `addlimitnum`          INT NOT NULL DEFAULT 0 COMMENT '197 极限突破石使用标记 0/1',
  `spark`                INT NOT NULL DEFAULT 0 COMMENT '197 火花（简化为 int）',
  `soul`                 INT NOT NULL DEFAULT 0,
  `starforce`            INT NOT NULL DEFAULT 0,
  `anvilitemid`          INT NOT NULL DEFAULT 0,
  -- 以下为 197 字段的「占位兼容列」：当前端 Item/Equip 无对应语义，恒为默认值。
  `durability`           INT NOT NULL DEFAULT -1,
  `state`                INT NOT NULL DEFAULT 0 COMMENT '197 装备状态',
  `itemcolorvar`         INT NOT NULL DEFAULT 0 COMMENT '197 染色',
  `sealedlevel`          INT NOT NULL DEFAULT 0,
  `sealedexp`            BIGINT NOT NULL DEFAULT 0,
  `arc`                  INT NOT NULL DEFAULT 0,
  `arcexp`               INT NOT NULL DEFAULT 0,
  `arclevel`             INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`inventoryequipmentid`),
  KEY `idx_auctionequip_item` (`inventoryitemid`),
  CONSTRAINT `fk_auctionequip_item` FOREIGN KEY (`inventoryitemid`)
    REFERENCES `auctionitems` (`inventoryitemid`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='拍卖装备附表（197 auctionequipment 移植，字段子集）';
