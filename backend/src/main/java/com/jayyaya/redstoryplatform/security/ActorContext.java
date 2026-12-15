package com.jayyaya.redstoryplatform.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前请求的双轨主体上下文（必须同时携带 actorType 与 actorId）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActorContext {

    private ActorType actorType;
    private Long actorId;
    private String username;
    private String role;

    public boolean isRegisteredUser() {
        return actorType == ActorType.USER;
    }

    public boolean isGuest() {
        return actorType == ActorType.GUEST;
    }
}
