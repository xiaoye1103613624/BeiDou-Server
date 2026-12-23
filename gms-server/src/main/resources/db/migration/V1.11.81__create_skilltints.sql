-- =====================================================================
-- V1.11.81 七彩棱镜技能染色表（对齐 coloring-prism2 / server/db/coloring-prism.xml）
-- 18 列 tint* 由 V1.11.72 已加；技能没有背包行，故独立表存 (角色, 技能) 染色。
-- 幂等：CREATE TABLE IF NOT EXISTS；外键级联删角色，避免角色 ID 复用继承旧染色。
-- =====================================================================
CREATE TABLE IF NOT EXISTS `skilltints` (
  `characterid` INT NOT NULL COMMENT '角色ID',
  `skillid` INT NOT NULL COMMENT '技能ID',
  `tinthue` SMALLINT NOT NULL DEFAULT 0 COMMENT '有符号色相：0不变/正旋转/负绝对-(deg+1)',
  `tintchroma` TINYINT NOT NULL DEFAULT 0 COMMENT '彩度 -100..100',
  `tintbright` TINYINT NOT NULL DEFAULT 0 COMMENT '明度 -100..100',
  PRIMARY KEY (`characterid`, `skillid`),
  CONSTRAINT `fk_skilltints_character` FOREIGN KEY (`characterid`)
    REFERENCES `characters` (`id`) ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '七彩棱镜技能染色';
