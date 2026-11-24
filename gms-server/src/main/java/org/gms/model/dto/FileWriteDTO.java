package org.gms.model.dto;

import lombok.Data;

@Data
public class FileWriteDTO {
    private String title;
    private String currentKey;
    private String content;
    /** 乐观锁：读文件时返回的内容 hash；写入时服务端比对，不一致拒绝（防并发覆盖）。 */
    private String expectedHash;
}
