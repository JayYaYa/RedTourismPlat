package com.jayyaya.redstoryplatform.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 已登录用户通过绑定手机短信验证码修改密码请求。
 */
@Data
public class ChangePasswordRequest {

    @NotBlank(message = "验证码不能为空")
    @Pattern(regexp = "^\\d{6}$", message = "请输入 6 位数字验证码")
    private String code;

    @NotBlank(message = "新密码不能为空")
    private String newPassword;
}
