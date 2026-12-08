package org.gms.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 批量补齐任务提交响应：仅回 taskId，进度走 /asset/v1/ensure/status/{taskId}。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssetEnsureSubmitDTO {
    private String taskId;
}
