-- 天赋系统：角色已学天赋等级存储（2026-11-29）
-- 通过道具/途径学习天赋、提升等级，真实增强属性与抗性。
CREATE TABLE IF NOT EXISTS talent (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    characterid INT NOT NULL,
    talentid    INT NOT NULL,
    level       INT NOT NULL DEFAULT 0,
    UNIQUE KEY uk_talent_char_talent (characterid, talentid),
    KEY idx_talent_char (characterid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色天赋等级';
