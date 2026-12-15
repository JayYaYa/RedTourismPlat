package com.jayyaya.redstoryplatform.module.auth.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 游客会话响应。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GuestSessionVO {

    private Long guestId;
    private String expiresAt;
}
