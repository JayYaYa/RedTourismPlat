package com.jayyaya.redstoryplatform.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务与系统错误码枚举（对齐接口文档 1.9 节）。
 */
@Getter
public enum ErrorCode {

    SUCCESS(0, HttpStatus.OK, "ok"),

    // 通用与协议错误码
    PARAM_INVALID(40000, HttpStatus.OK, "参数校验失败"),
    UNAUTHORIZED(40100, HttpStatus.UNAUTHORIZED, "未登录或缺少认证凭证"),
    ACCESS_TOKEN_INVALID(40101, HttpStatus.UNAUTHORIZED, "Access Token 无效或过期"),
    REFRESH_TOKEN_INVALID(40102, HttpStatus.UNAUTHORIZED, "Refresh Token 无效或过期"),
    FORBIDDEN(40300, HttpStatus.FORBIDDEN, "无权限"),
    NOT_FOUND(40400, HttpStatus.NOT_FOUND, "路由或资源不存在"),
    DUPLICATE_REQUEST(40901, HttpStatus.OK, "重复请求，请勿重复提交"),
    TOO_MANY_REQUESTS(42900, HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试"),
    SYSTEM_ERROR(50000, HttpStatus.INTERNAL_SERVER_ERROR, "系统繁忙，请稍后重试"),

    // 1xxxx 认证、游客与用户
    USERNAME_EXISTS(10001, HttpStatus.OK, "用户名已存在"),
    INVALID_CREDENTIALS(10002, HttpStatus.OK, "账号或密码错误，请稍后重试"),
    PASSWORD_POLICY_VIOLATION(10004, HttpStatus.OK, "密码需为 8~20 位且同时包含字母和数字"),
    GUEST_TOKEN_INVALID(10005, HttpStatus.OK, "游客凭证无效"),
    GUEST_ALREADY_ARCHIVED(10006, HttpStatus.OK, "游客会话已归档"),
    AVATAR_INVALID(10007, HttpStatus.OK, "头像格式或大小不合规"),
    SMS_SEND_FAILED(10008, HttpStatus.OK, "短信验证码发送失败，请稍后重试"),
    SMS_CODE_INVALID(10009, HttpStatus.OK, "短信验证码错误或已过期"),
    SMS_COOLDOWN(10010, HttpStatus.OK, "验证码发送过于频繁，请稍后再试"),
    PHONE_ALREADY_BOUND(10011, HttpStatus.OK, "该手机号已绑定其他账号"),
    PHONE_NOT_REGISTERED(10012, HttpStatus.OK, "该手机号尚未注册，请先前往注册"),
    CAPTCHA_INVALID(10013, HttpStatus.OK, "图形人机验证未通过，请重试"),

    // 2xxxx 沙盘与闯关
    SCRIPT_NOT_AVAILABLE(20001, HttpStatus.OK, "剧本不存在或未上架"),
    SCRIPT_LOCKED(20002, HttpStatus.OK, "剧本未解锁"),
    SCRIPT_VERSION_UPDATED(20003, HttpStatus.OK, "剧本版本已更新，需重新开始"),
    NODE_NOT_CURRENT(20004, HttpStatus.OK, "节点不存在或不是当前节点"),
    NODE_ACTION_MISMATCH(20005, HttpStatus.OK, "操作类型与节点类型不匹配"),
    MORALE_NOT_ZERO(20006, HttpStatus.OK, "当前士气未归零，无需重整"),
    NODE_NOT_FULLY_PLAYED(20007, HttpStatus.OK, "该节点未完整播放，不能跳过"),
    CHECKPOINT_NOT_FOUND(20008, HttpStatus.OK, "断点不存在或已过期"),
    SCRIPT_OFFLINE_NO_CHECKPOINT(20009, HttpStatus.OK, "剧本已下架且无可用断点"),

    // 3xxxx 档案与复盘
    WRONG_RECORD_NOT_FOUND(30001, HttpStatus.OK, "错题记录不存在"),
    RELIC_LOCKED(30002, HttpStatus.OK, "信物未解锁"),
    REPLAY_NOT_PASSED(30003, HttpStatus.OK, "尚未完成正确重演，不能标记已掌握"),

    // 4xxxx 后台管理
    PUBLISH_DAG_INVALID(40001, HttpStatus.OK, "剧本发布校验失败"),
    IMPORT_VALIDATION_FAILED(40002, HttpStatus.OK, "批量导入校验失败"),
    MEDIA_IN_USE(40003, HttpStatus.OK, "素材被节点引用，不能删除"),
    RELIC_IN_USE(40004, HttpStatus.OK, "信物被剧本引用，不能删除"),
    SCRIPT_ALREADY_PUBLISHED(40005, HttpStatus.OK, "已上架剧本需先下架并生成新版本"),
    CHAPTER_HAS_SCRIPTS(40006, HttpStatus.OK, "历史时期下存在剧本，不能删除");

    private final int code;
    private final HttpStatus httpStatus;
    private final String message;

    ErrorCode(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
