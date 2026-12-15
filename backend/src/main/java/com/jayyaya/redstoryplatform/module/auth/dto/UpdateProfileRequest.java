package com.jayyaya.redstoryplatform.module.auth.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 更新个人档案请求。
 */
@Data
public class UpdateProfileRequest {

    @Size(max = 12, message = "昵称不能超过 12 个字符")
    private String nickname;

    @Size(max = 50, message = "签名不能超过 50 个字符")
    private String signature;
}
