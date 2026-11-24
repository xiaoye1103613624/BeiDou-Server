-- ============================================================================
-- 天气 × 元素属性系统（2026-11-23）
-- weather_element_rule：天气(sky/夜晚) × 元素 × 作用域 → 伤害倍率
--
-- 作用域 scope：
--   0 = SKILL      玩家技能伤害倍率（skill.element 命中该元素时）
--   1 = MONSTER_IN 怪物承受伤害倍率（怪物自身元素命中该元素时；<1=增强/更耐打）
--   2 = MONSTER_OUT怪物攻击伤害倍率（怪物自身元素命中该元素时；>1=增强）
-- sky_id：0..8 = WeatherProfile.id()；9 = NIGHT 夜晚伪天空（nightLevel>0.5 时叠加）
-- element：0..7 = org.gms.server.life.Element.getValue()
-- 幂等：ON DUPLICATE KEY UPDATE id=id（Flyway 重放不重复插）
-- ============================================================================

CREATE TABLE IF NOT EXISTS `weather_element_rule` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `sky_id`     TINYINT      NOT NULL COMMENT '0..8=天气id, 9=夜晚',
  `element`    TINYINT      NOT NULL COMMENT '0=NEUTRAL 2=FIRE 3=ICE 4=LIGHTING 5=POISON 6=HOLY 7=DARKNESS',
  `scope`      TINYINT      NOT NULL COMMENT '0=SKILL 1=MONSTER_IN 2=MONSTER_OUT',
  `multiplier` DECIMAL(4,2) NOT NULL DEFAULT 1.00 COMMENT '伤害倍率 0.50..2.00',
  `enabled`    TINYINT      NOT NULL DEFAULT 1,
  `remark`     VARCHAR(128) DEFAULT NULL,
  `create_time` DATETIME    DEFAULT NULL,
  `update_time` DATETIME    DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_weather_element_rule` (`sky_id`, `element`, `scope`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='天气元素伤害倍率规则';

-- ---------------------------------------------------------------------------
-- 种子：按参考实现 README 的建议起始表（雷=雨、冰=雪、火/圣=晴、毒=阴/沙尘、暗=夜）
-- 同类增强 1.15 / 削弱 0.85；怪物承受方向取倒数语义（增强=0.85 承受更少）。
-- ---------------------------------------------------------------------------
INSERT INTO `weather_element_rule`
  (`sky_id`, `element`, `scope`, `multiplier`, `enabled`, `remark`, `create_time`, `update_time`)
VALUES
  -- SKILL(scope=0)：天气眷顾的元素技能 +15%，被压制的 -15%
  (1, 4, 0, 1.15, 1, '雨天·雷系技能增强', NOW(), NOW()),
  (4, 4, 0, 1.15, 1, '暴风·雷系技能增强', NOW(), NOW()),
  (2, 3, 0, 1.15, 1, '雪天·冰系技能增强', NOW(), NOW()),
  (5, 3, 0, 1.15, 1, '暴雪·冰系技能增强', NOW(), NOW()),
  (0, 2, 0, 1.15, 1, '晴天·火系技能增强', NOW(), NOW()),
  (0, 6, 0, 1.15, 1, '晴天·圣系技能增强', NOW(), NOW()),
  (3, 5, 0, 1.15, 1, '阴天·毒系技能增强', NOW(), NOW()),
  (8, 5, 0, 1.15, 1, '沙尘·毒系技能增强', NOW(), NOW()),
  (9, 7, 0, 1.15, 1, '夜晚·暗系技能增强', NOW(), NOW()),
  (1, 2, 0, 0.85, 1, '雨天·火系技能削弱', NOW(), NOW()),
  (5, 2, 0, 0.85, 1, '暴雪·火系技能削弱', NOW(), NOW()),
  (0, 3, 0, 0.85, 1, '晴天·冰系技能削弱', NOW(), NOW()),
  (9, 6, 0, 0.85, 1, '夜晚·圣系技能削弱', NOW(), NOW()),
  -- MONSTER_IN(scope=1)：怪物自身元素被天气眷顾 → 承受伤害 ×0.85（更强）；被压制 → ×1.15
  (1, 4, 1, 0.85, 1, '雨天·雷系怪物增强(受伤-15%)', NOW(), NOW()),
  (2, 3, 1, 0.85, 1, '雪天·冰系怪物增强', NOW(), NOW()),
  (0, 2, 1, 0.85, 1, '晴天·火系怪物增强', NOW(), NOW()),
  (9, 7, 1, 0.85, 1, '夜晚·暗系怪物增强', NOW(), NOW()),
  (1, 2, 1, 1.15, 1, '雨天·火系怪物受克制(受伤+15%)', NOW(), NOW()),
  (0, 3, 1, 1.15, 1, '晴天·冰系怪物受克制', NOW(), NOW()),
  -- MONSTER_OUT(scope=2)：怪物自身元素被天气眷顾 → 攻击伤害 ×1.15；被压制 → ×0.85
  (1, 4, 2, 1.15, 1, '雨天·雷系怪物攻击增强', NOW(), NOW()),
  (2, 3, 2, 1.15, 1, '雪天·冰系怪物攻击增强', NOW(), NOW()),
  (0, 2, 2, 1.15, 1, '晴天·火系怪物攻击增强', NOW(), NOW()),
  (9, 7, 2, 1.15, 1, '夜晚·暗系怪物攻击增强', NOW(), NOW()),
  (1, 2, 2, 0.85, 1, '雨天·火系怪物攻击削弱', NOW(), NOW()),
  (0, 3, 2, 0.85, 1, '晴天·冰系怪物攻击削弱', NOW(), NOW())
ON DUPLICATE KEY UPDATE `id` = `id`;
