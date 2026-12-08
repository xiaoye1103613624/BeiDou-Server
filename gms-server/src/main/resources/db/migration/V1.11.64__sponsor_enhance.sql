-- V1.11.64 赞助系统增强：礼包管理 / CDK 增强 / 赞助流水(时段统计) / 审计(账号+角色)

-- 1. 礼包表：可设置兑换时限与永久礼包，礼包绑定物品；CDK 与赞助商店都绑定礼包
CREATE TABLE IF NOT EXISTS `xy_gift_bag` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `name`          VARCHAR(64) NOT NULL DEFAULT '' COMMENT '礼包名称',
    `remark`        VARCHAR(255) NOT NULL DEFAULT '' COMMENT '备注',
    `reward_json`   TEXT        NULL COMMENT '奖励JSON：{"nx":0,"maple":0,"meso":0,"items":[{"id":0,"qty":0,"period":0}]}',
    `exchange_mode` TINYINT     NOT NULL DEFAULT 1 COMMENT '兑换时效：1永久有效 2限时(需 exchange_start/exchange_end)',
    `exchange_start` DATETIME   NULL COMMENT '可兑换开始时间',
    `exchange_end`   DATETIME   NULL COMMENT '可兑换结束时间（过期兑换不了）',
    `sponsor_price` INT         NOT NULL DEFAULT 0 COMMENT '赞助商店售价（可消费赞助），0=不售卖',
    `enabled`       TINYINT     NOT NULL DEFAULT 1 COMMENT '是否启用',
    `create_by`     VARCHAR(64) NOT NULL DEFAULT '' COMMENT '创建人',
    `create_time`   DATETIME    NOT NULL,
    `update_time`   DATETIME    NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='赞助礼包（绑定物品/兑换时限/永久）';

-- 2. CDK 批次增强：绑定礼包 / 兑换时限 / 默认兑换次数 / 备注 / 难破解已由 code 生成保证
ALTER TABLE `xy_cdk_batch`
    ADD COLUMN `gift_bag_id`      BIGINT       NULL DEFAULT 0 COMMENT '绑定礼包ID（优先于reward_json）',
    ADD COLUMN `exchange_start`   DATETIME     NULL COMMENT '兑换开始时间',
    ADD COLUMN `exchange_end`     DATETIME     NULL COMMENT '兑换结束时间（过期无效）',
    ADD COLUMN `max_exchange`     INT          NOT NULL DEFAULT 1 COMMENT '每张卡默认兑换次数（默认1）',
    ADD COLUMN `remark`           VARCHAR(255) NOT NULL DEFAULT '' COMMENT '批次备注';

-- 3. CDK 明细增强：可兑换次数 / 已兑换次数 / 备注
ALTER TABLE `xy_cdk_code`
    ADD COLUMN `max_exchange`    INT          NOT NULL DEFAULT 1 COMMENT '本卡可兑换次数',
    ADD COLUMN `exchange_count`  INT          NOT NULL DEFAULT 0 COMMENT '已兑换次数',
    ADD COLUMN `remark`          VARCHAR(255) NOT NULL DEFAULT '' COMMENT '卡密备注';

-- 4. 赞助流水表：每笔充值一条，带账号ID+角色ID，用于日/周/月/季/年统计
CREATE TABLE IF NOT EXISTS `xy_sponsor_ledger` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `account_id`    INT         NOT NULL COMMENT '账号ID',
    `account_name`  VARCHAR(64) NOT NULL DEFAULT '' COMMENT '账号名',
    `character_id`  INT         NOT NULL COMMENT '角色ID',
    `character_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '角色名',
    `amount`        INT         NOT NULL COMMENT '本次赞助金额（元），负数=扣减',
    `balance_after` INT         NOT NULL DEFAULT 0 COMMENT '入账后总赞助',
    `source`        VARCHAR(32) NOT NULL DEFAULT '' COMMENT '来源：GM发放/CDK兑换/赞助商店/后台',
    `ref_id`        VARCHAR(64) NOT NULL DEFAULT '' COMMENT '关联单号（CDK码/批次ID）',
    `create_time`   DATETIME    NOT NULL COMMENT '发生时间（时段统计依据）',
    PRIMARY KEY (`id`),
    KEY `idx_account_time` (`account_id`, `create_time`),
    KEY `idx_char_time` (`character_id`, `create_time`),
    KEY `idx_source` (`source`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='赞助流水（日周月季年统计依据）';

-- 5. 赞助/CDK 统一审计表：必须含账号ID+角色ID
CREATE TABLE IF NOT EXISTS `xy_sponsor_audit` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `account_id`    INT         NOT NULL COMMENT '账号ID（必填）',
    `account_name`  VARCHAR(64) NOT NULL DEFAULT '' COMMENT '账号名',
    `character_id`  INT         NOT NULL DEFAULT 0 COMMENT '角色ID（必填，0=账号级操作）',
    `character_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '角色名',
    `action`        VARCHAR(32) NOT NULL COMMENT '动作：RECHARGE/SPEND/CDK_REDEEM/GIFT_BAG/CARD_BUY/VIP',
    `amount`        INT         NOT NULL DEFAULT 0 COMMENT '涉及赞助金额',
    `detail`        TEXT        NULL COMMENT '详情JSON',
    `operator`      VARCHAR(64) NOT NULL DEFAULT '' COMMENT '操作人（GM/系统/玩家）',
    `ip`            VARCHAR(64) NOT NULL DEFAULT '' COMMENT 'IP',
    `result`        TINYINT     NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
    `fail_reason`   VARCHAR(255) NOT NULL DEFAULT '',
    `create_time`   DATETIME    NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_account` (`account_id`),
    KEY `idx_char` (`character_id`),
    KEY `idx_action_time` (`action`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='赞助/CDK统一审计日志（账号ID+角色ID）';

-- 6. 给现有 CDK 兑换日志补 account_id（若已执行过 62，用 ALTER；新库也兼容）
ALTER TABLE `xy_cdk_exchange_log`
    ADD COLUMN `account_id`   INT NOT NULL DEFAULT 0 COMMENT '账号ID',
    ADD COLUMN `account_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '账号名';
