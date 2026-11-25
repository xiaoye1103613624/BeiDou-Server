-- ============================================================================
-- V1.11.31 — 精灵/怪物收藏数据表（197 TMS280 MonsterFamiliar / FamiliarCard 移植）
-- 来源：197 MonsterFamiliar.java(309) 字段：
--       id/familiar/owner/exp/name/fh/grade(0-4)/level(1-5)/skill/option1-3/index/pad/summon/lockStatus
-- 命名：沿用 s9 现有小写表名 + camelCase 列名风格（参考 V1.11.29__auction.sql）。
-- 状态：本脚本只落文件，不执行；当前 FamiliarService 用 ConcurrentHashMap 缓存代替 DB 读写
--       （简化点，见 FamiliarService 类注释）；何时执行/接 DAO 由 lead 决定。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 玩家精灵主表（一只精灵一行；对应 197 内存中一个 MonsterFamiliar）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `familiars` (
  `id`          INT NOT NULL COMMENT '精灵实例唯一ID（197 MonsterFamiliar.id；进程内由 AtomicInteger 分配，简化实现见 service 注释）',
  `characterid` INT NOT NULL COMMENT '拥有者角色ID（197 owner 对应的角色；s9 简化为 id 而非对象引用）',
  `familiar`    INT NOT NULL DEFAULT 0 COMMENT '精灵模板/怪物ID（197 familiar，对应 StructFamiliar 配置键）',
  `name`        VARCHAR(45) NOT NULL DEFAULT '' COMMENT '精灵昵称（197 name）',
  `grade`       TINYINT NOT NULL DEFAULT 0 COMMENT '品级 0-4（197 grade）',
  `level`       TINYINT NOT NULL DEFAULT 1 COMMENT '等级 1-5（197 level）',
  `exp`         INT NOT NULL DEFAULT 0 COMMENT '当前经验（197 exp；回包按 int 写出）',
  `skill`       INT NOT NULL DEFAULT 0 COMMENT '技能ID（197 skill）',
  `option1`     INT NOT NULL DEFAULT 0 COMMENT '附加选项1（197 option1）',
  `option2`     INT NOT NULL DEFAULT 0 COMMENT '附加选项2（197 option2）',
  `option3`     INT NOT NULL DEFAULT 0 COMMENT '附加选项3（197 option3）',
  `summon`      TINYINT NOT NULL DEFAULT 0 COMMENT '召唤标记：0=未召唤 1=召唤中（197 summon，单角色互斥）',
  `lockstatus`  TINYINT NOT NULL DEFAULT 0 COMMENT '锁定状态：0=未锁定 1=锁定（197 lockStatus）',
  `idx`         INT NOT NULL DEFAULT 0 COMMENT '列表下标（197 index；idx 规避 MySQL INDEX 保留词）',
  `owner`       VARCHAR(45) NOT NULL DEFAULT '' COMMENT '拥有者角色名冗余列（197 owner 字符串语义）',
  `fh`          INT NOT NULL DEFAULT 0 COMMENT '197 fh 原字段（范围/高度，业务暂不使用）',
  `pad`         INT NOT NULL DEFAULT 0 COMMENT '197 序列化对齐保留字段（业务不读写）',
  PRIMARY KEY (`id`),
  KEY `idx_familiars_char` (`characterid`),
  KEY `idx_familiars_template` (`familiar`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='玩家精灵/怪物收藏表（197 MonsterFamiliar 移植）';
