-- ============================================================================
-- V1.11.33 — 神秘之力 / 奥术之力数据表（197 TMS280 Arcane/Authentic Force 移植）
-- 来源（197 只读参考，任务书给定；本机未找到 197 源码/配置，未逐字复验）：
--   - config/arcaneforce.properties（GBK，实测）：arc=10 / attribute=100 / admin.full=true
--   - src/server/console/groups/setting/ArcaneForceConfigGroup.java:16-18：三个配置键
--   - src/client/MapleUnionInfo.java 等：arcaneForce 字段（玩家属性）
-- 命名：沿用 s9 现有小写表名 + camelCase 列名风格（参考 V1.11.31__familiar.sql / V1.11.32__vcore.sql）。
-- 状态：本脚本只落文件，不执行；当前 ArcaneForceService 用 ConcurrentHashMap 缓存代替 DB 读写
--       （简化点，见 ArcaneForceService 类注释）；何时执行/接 DAO 由 lead 决定。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 玩家力量主表（一角色一行；对应 197 玩家属性 arcaneForce / authenticForce）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `character_force` (
  `characterid`     INT NOT NULL COMMENT '角色 ID（197 玩家属性所属角色；s9 简化为 id 而非对象引用）',
  `arcaneForce`     INT NOT NULL DEFAULT 0 COMMENT '神秘之力（197 arcaneForce；地图门槛值，不进伤害乘区）',
  `authenticForce`  INT NOT NULL DEFAULT 0 COMMENT '奥术之力（197 authenticForce / Authentic Force）',
  PRIMARY KEY (`characterid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家神秘/奥术之力表（197 TMS280 移植；门槛值非伤害乘区）';
