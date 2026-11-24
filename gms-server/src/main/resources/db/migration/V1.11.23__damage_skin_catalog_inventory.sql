-- ============================================================
-- 伤害皮肤：皮肤目录（价格）+ 玩家拥有表。
-- 玩家当前激活皮肤沿用 V1.9.6 的 characters.damage_skin 列（0=默认）。
-- 价格 DB 权威；皮肤字形资源在客户端 Effect/DamageSkin.img/<id>。
-- ============================================================

CREATE TABLE IF NOT EXISTS `xy_damageskin_catalog` (
  `skinId`     INT(11) NOT NULL COMMENT '皮肤 id，对应客户端 DamageSkin.img/<id>',
  `priceMesos` BIGINT NOT NULL DEFAULT 1000000000 COMMENT '购买价格（游戏币）',
  `remark`     VARCHAR(255) NOT NULL DEFAULT '',
  PRIMARY KEY (`skinId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='伤害皮肤目录与价格';

CREATE TABLE IF NOT EXISTS `xy_damageskin_inventory` (
  `characterId` INT(11) NOT NULL,
  `skinId`      INT(11) NOT NULL,
  `acquireAt`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`characterId`, `skinId`),
  CONSTRAINT `fk_damageskin_inv_char` FOREIGN KEY (`characterId`)
    REFERENCES `characters` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家拥有的伤害皮肤';

-- 目录种子：id 必须匹配客户端 Data/Effect/DamageSkin.img/<id> 下的皮肤节点。
-- 首次部署请管理员按实际已入库的皮肤 id 补充；此处仅放 id=0 之外的示例行占位，
-- 价格 10 亿游戏币。picker 对不在目录中的 id 显示“未上架”，不会发假数据。
INSERT IGNORE INTO `xy_damageskin_catalog` (`skinId`, `priceMesos`, `remark`) VALUES
  (1, 1000000000, '示例皮肤1-按实际资源校正'),
  (2, 1000000000, '示例皮肤2-按实际资源校正');
