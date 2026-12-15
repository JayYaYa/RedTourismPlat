package com.jayyaya.redstoryplatform.security;

import lombok.Getter;

/**
 * 双轨主体类型枚举：1 = 注册用户，2 = 游客。
 */
@Getter
public enum ActorType {

    USER(1),
    GUEST(2);

    private final int code;

    ActorType(int code) {
        this.code = code;
    }
}
