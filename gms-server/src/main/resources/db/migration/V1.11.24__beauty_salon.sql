-- ============================================================
-- 美容院：玩家保存的造型槽（Hair/Face/Skin 三 tab 各 6 槽）+ 解锁槽数。
-- 与 v83 扩展包同语义；表名沿用 beautystorage/beautyunlock 便于对照。
-- ============================================================

CREATE TABLE IF NOT EXISTS `beautystorage` (
  `id`          INT(11) NOT NULL AUTO_INCREMENT,
  `characterid` INT(11) NOT NULL,
  `slot`        TINYINT NOT NULL COMMENT '槽位 0..5',
  `slottype`    TINYINT NOT NULL COMMENT '0= Hair, 1= Face, 2= Skin',
  `gender`      TINYINT NOT NULL DEFAULT 0,
  `skin`        INT(11) NOT NULL DEFAULT 0,
  `hair`        INT(11) NOT NULL DEFAULT 0,
  `face`        INT(11) NOT NULL DEFAULT 0,
  `hat`         INT(11) NOT NULL DEFAULT 0,
  `top`         INT(11) NOT NULL DEFAULT 0,
  `bottom`      INT(11) NOT NULL DEFAULT 0,
  `shoes`       INT(11) NOT NULL DEFAULT 0,
  `weapon`      INT(11) NOT NULL DEFAULT 0,
  `cashweapon`  INT(11) NOT NULL DEFAULT 0,
  `savedat`     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_beauty_slot` (`characterid`, `slot`, `slottype`),
  CONSTRAINT `fk_beauty_char` FOREIGN KEY (`characterid`) REFERENCES `characters` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='美容院造型槽';

CREATE TABLE IF NOT EXISTS `beautyunlock` (
  `characterid` INT(11) NOT NULL,
  `slots`       TINYINT NOT NULL DEFAULT 0 COMMENT '已解锁槽数 0..6（三 tab 共享）',
  PRIMARY KEY (`characterid`),
  CONSTRAINT `fk_beautyunlock_char` FOREIGN KEY (`characterid`) REFERENCES `characters` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='美容院槽位解锁数';
