package com.jayyaya.redstoryplatform.module.archive.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 错题掌握状态切换请求。
 */
@Data
public class WrongMasteredRequest {

    @NotNull(message = "mastered 不能为空")
    private Boolean mastered;
}
