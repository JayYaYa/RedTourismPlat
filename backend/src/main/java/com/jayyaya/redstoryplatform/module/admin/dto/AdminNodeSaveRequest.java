package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台创建/修改节点请求。
 */
@Data
public class AdminNodeSaveRequest {

    @NotBlank(message = "nodeType 不能为空")
    private String nodeType;

    @Size(max = 64, message = "speakerName 长度不能超过 64")
    private String speakerName;

    @NotBlank(message = "content 不能为空")
    private String content;

    private String questionType;
    private Long defaultNextNodeId;
    private Long counterfactualNodeId;
    private Integer sortOrder = 0;
}
