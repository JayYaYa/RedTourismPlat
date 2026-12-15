package com.jayyaya.redstoryplatform.module.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D1 用户与管理员。
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.ASSIGN_ID)
    private Long userId;
    private String username;
    private String phone;
    private String passwordHash;
    private String nickname;
    private String avatarUrl;
    private String signature;
    private String role;
    private Integer status;
    private Integer totalSpark;
    private Integer titleId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
