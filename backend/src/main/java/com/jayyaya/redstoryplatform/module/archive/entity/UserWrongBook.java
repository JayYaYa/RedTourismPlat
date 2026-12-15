package com.jayyaya.redstoryplatform.module.archive.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D5 双轨错题本。
 */
@Data
@TableName("user_wrong_book")
public class UserWrongBook {

    @TableId(type = IdType.ASSIGN_ID)
    private Long wrongId;
    private Integer actorType;
    private Long actorId;
    private Long scriptId;
    private Long nodeId;
    private Integer scriptVersion;
    private String questionSnapshot;
    private String lastWrongAnswer;
    private String analysisSnapshot;
    private Integer wrongCount;
    private Integer isMastered;
    private LocalDateTime lastWrongAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
