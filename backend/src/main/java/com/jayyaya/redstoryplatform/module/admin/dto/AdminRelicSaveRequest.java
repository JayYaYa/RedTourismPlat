package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 历史信物创建/修改请求。
 */
@Data
public class AdminRelicSaveRequest {

    @NotNull(message = "chapterId 不能为空")
    private Long chapterId;

    @NotBlank(message = "relicName 不能为空")
    @Size(max = 64, message = "relicName 长度不能超过 64")
    private String relicName;

    @Size(max = 64, message = "era 长度不能超过 64")
    private String era;

    @NotBlank(message = "imageUrl 不能为空")
    @Size(max = 512, message = "imageUrl 长度不能超过 512")
    private String imageUrl;

    private String historicalStory;

    @Size(max = 255, message = "unlockHint 长度不能超过 255")
    private String unlockHint;

    private Integer isEnabled = 1;

    private Integer sortOrder = 0;
}
