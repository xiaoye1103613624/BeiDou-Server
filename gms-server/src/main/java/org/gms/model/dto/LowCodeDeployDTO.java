package org.gms.model.dto;

import lombok.Data;
import org.gms.scripting.lowcode.FlowModel;

import java.util.Map;

/** /script/v1/deploy 请求体。source 二选一：model（结构化）或 content（直接 JS 文本）。 */
@Data
public class LowCodeDeployDTO {
    /** model | content */
    private String source;
    private FlowModel model;
    private String content;
    /** npc | quest | reactor | event */
    private String scriptType;
    /** 相对 scripts 根的路径，如 npc/9000000.js；缺省按 kind/targetKey 推导。 */
    private String path;
    /** expectedHash 乐观锁；空表示不校验。 */
    private String expectedHash;
    /** true 仅预览不落盘。 */
    private boolean previewOnly;
    /** 部署后是否 reload（event/portal/map 有效；npc/quest 下次对话生效）。 */
    private boolean reloadAfter;
}
