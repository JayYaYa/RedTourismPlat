package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 历史时期创建/修改请求。
 */
@Data
public class AdminChapterSaveRequest {

    @NotBlank(message = "chapterName 不能为空")
    @Size(max = 64, message = "chapterName 长度不能超过 64")
    private String chapterName;

    @Size(max = 500, message = "description 长度不能超过 500")
    private String description;

    @NotNull(message = "sortOrder 不能为空")
    private Integer sortOrder;

    private Integer status = 1;
}
