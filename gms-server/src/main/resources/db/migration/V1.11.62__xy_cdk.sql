-- CDK 卡密系统：三方充值后生成卡密（Web 后台/GM 发放），玩家游戏内输入兑换
-- 与赞助系统联动：兑换的 recharge_amount 直接写入 xy_character_sponsor 的总赞助/可消费赞助
CREATE TABLE IF NOT EXISTS `xy_cdk_batch` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `batch_name`   VARCHAR(64) NOT NULL DEFAULT '' COMMENT '批次名称',
    `recharge_amount` INT      NOT NULL DEFAULT 0 COMMENT '每张卡对应的赞助金额（元），0表示仅发物品不发赞助',
    `reward_json`  TEXT        NULL COMMENT '兑换奖励JSON：{"nx":0,"maple":0,"meso":0,"items":[{"id":0,"qty":0,"period":0}]}',
    `total_count`  INT         NOT NULL DEFAULT 0 COMMENT '生成数量',
    `used_count`   INT         NOT NULL DEFAULT 0 COMMENT '已兑换数量',
    `enabled`      TINYINT     NOT NULL DEFAULT 1 COMMENT '是否启用',
    `create_by`    VARCHAR(64) NOT NULL DEFAULT '' COMMENT '创建人',
    `create_time`  DATETIME    NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='CDK卡密批次';

CREATE TABLE IF NOT EXISTS `xy_cdk_code` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `batch_id`     BIGINT      NOT NULL COMMENT '批次ID',
    `code`         VARCHAR(64) NOT NULL COMMENT '卡密明文',
    `status`       TINYINT     NOT NULL DEFAULT 0 COMMENT '状态：0未用 1已兑换 2已作废',
    `character_id` INT         NULL COMMENT '兑换角色ID',
    `character_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '兑换角色名',
    `exchange_ip`  VARCHAR(64) NOT NULL DEFAULT '' COMMENT '兑换IP',
    `exchange_time` DATETIME   NULL COMMENT '兑换时间',
    `create_time`  DATETIME    NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_batch_id` (`batch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='CDK卡密明细';

CREATE TABLE IF NOT EXISTS `xy_cdk_exchange_log` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `code_id`      BIGINT      NOT NULL COMMENT '卡密ID',
    `character_id` INT         NOT NULL COMMENT '兑换角色ID',
    `recharge_amount` INT      NOT NULL DEFAULT 0 COMMENT '本次计入赞助的金额（元）',
    `reward_json`  TEXT        NULL COMMENT '本次实际发放奖励快照',
    `result`       TINYINT     NOT NULL DEFAULT 1 COMMENT '结果：1成功 0失败',
    `fail_reason`  VARCHAR(255) NOT NULL DEFAULT '' COMMENT '失败原因',
    `exchange_time` DATETIME   NOT NULL COMMENT '兑换时间',
    PRIMARY KEY (`id`),
    KEY `idx_char_time` (`character_id`, `exchange_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='CDK兑换审计日志';
