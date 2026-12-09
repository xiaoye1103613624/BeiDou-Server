package org.gms.service;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * CDK 兑换结果（供 NPC 脚本读取 getSuccess()/getMessage()）
 */
@Data
@AllArgsConstructor
public class CdkRedeemResult {
    private boolean success;
    private String message;
}
