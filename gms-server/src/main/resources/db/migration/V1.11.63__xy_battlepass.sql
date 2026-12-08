-- 战令系统（完整赛季节制）：赛季 + 等级配置（免费/付费双轨奖励）+ 角色进度 + 领取记录
-- 经验来源：赞助金额（充值1元=1战令经验，可后台配置倍率），日常任务经验另计
CREATE TABLE IF NOT EXISTS `xy_battlepass_season` (
    `id`           INT          NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `name`         VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '赛季名称，如 第1赛季·梦幻战令',
    `start_time`   DATETIME     NOT NULL COMMENT '开始时间',
    `end_time`     DATETIME     NOT NULL COMMENT '结束时间',
    `exp_per_sponsor` INT       NOT NULL DEFAULT 1 COMMENT '每1元赞助折算战令经验',
    `premium_price` INT         NOT NULL DEFAULT 0 COMMENT '解锁付费轨道所需赞助额/点券（0=免费解锁）',
    `enabled`      TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用：1启用 0停用',
    `create_time`  DATETIME     NOT NULL COMMENT '创建时间',
    `update_time`  DATETIME     NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='战令赛季配置';

CREATE TABLE IF NOT EXISTS `xy_battlepass_level` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `season_id`    INT          NOT NULL COMMENT '赛季ID',
    `level`        INT          NOT NULL COMMENT '等级',
    `exp_required` INT          NOT NULL COMMENT '升到本级所需累计经验',
    `free_reward`  TEXT         NULL COMMENT '免费轨道奖励JSON：{"nx":0,"maple":0,"meso":0,"items":[{"id":0,"qty":0,"period":0}]}',
    `premium_reward` TEXT       NULL COMMENT '付费轨道奖励JSON，结构同上',
    `create_time`  DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_season_level` (`season_id`, `level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='战令等级与双轨奖励配置';

CREATE TABLE IF NOT EXISTS `xy_battlepass_progress` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `season_id`    INT          NOT NULL COMMENT '赛季ID',
    `character_id` INT          NOT NULL COMMENT '角色ID',
    `exp`          INT          NOT NULL DEFAULT 0 COMMENT '当前战令经验',
    `level`        INT          NOT NULL DEFAULT 1 COMMENT '当前等级（按exp推算）',
    `premium`      TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已解锁付费轨道：0否 1是',
    `create_time`  DATETIME     NOT NULL COMMENT '创建时间',
    `update_time`  DATETIME     NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_season_char` (`season_id`, `character_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色战令进度';

CREATE TABLE IF NOT EXISTS `xy_battlepass_claim` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `season_id`    INT          NOT NULL COMMENT '赛季ID',
    `character_id` INT          NOT NULL COMMENT '角色ID',
    `level`        INT          NOT NULL COMMENT '领取的等级',
    `track`        VARCHAR(16)  NOT NULL COMMENT '轨道：free免费 premium付费',
    `claim_time`   DATETIME     NOT NULL COMMENT '领取时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_season_char_level_track` (`season_id`, `character_id`, `level`, `track`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='战令奖励领取记录（每级每轨限领一次）';

-- 第1赛季种子 + 10级示例配置（免费/付费双轨，奖励可后台改）
INSERT INTO `xy_battlepass_season` (`name`, `start_time`, `end_time`, `exp_per_sponsor`, `premium_price`, `enabled`, `create_time`, `update_time`)
SELECT '第1赛季·蘑菇战令', NOW(), DATE_ADD(NOW(), INTERVAL 90 DAY), 1, 688, 1, NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_battlepass_season` WHERE `id` = 1);

INSERT INTO `xy_battlepass_level` (`season_id`, `level`, `exp_required`, `free_reward`, `premium_reward`, `create_time`)
SELECT 1, n, n * 100,
       JSON_OBJECT('nx', n * 500, 'maple', 0, 'meso', n * 100000, 'items', JSON_ARRAY()),
       JSON_OBJECT('nx', n * 1000, 'maple', 0, 'meso', n * 500000, 'items', JSON_ARRAY()),
       NOW()
FROM (SELECT 1 n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
      UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10) nums
WHERE NOT EXISTS (SELECT 1 FROM `xy_battlepass_level` WHERE `season_id` = 1 AND `level` = nums.n);
