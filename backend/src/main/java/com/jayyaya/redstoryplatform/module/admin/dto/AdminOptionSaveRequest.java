package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台创建/修改选项请求。
 */
@Data
public class AdminOptionSaveRequest {

    @NotBlank(message = "optionKey 不能为空")
    @Size(max = 16, message = "optionKey 长度不能超过 16")
    private String optionKey;

    @NotBlank(message = "optionText 不能为空")
    @Size(max = 500, message = "optionText 长度不能超过 500")
    private String optionText;

    private Long targetNodeId;
    private Integer sortOrder = 0;
}
