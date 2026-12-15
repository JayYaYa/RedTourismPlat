package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D4 双轨闯关断点。
 */
@Data
@TableName("user_script_checkpoint")
public class UserScriptCheckpoint {

    @TableId(type = IdType.ASSIGN_ID)
    private Long checkpointId;
    private Integer actorType;
    private Long actorId;
    private Long scriptId;
    private Long currentNodeId;
    private Long checkpointNodeId;
    private Integer currentMorale;
    private String collectedClues;
    private String answeredNodeIds;
    private String playedNodeIds;
    private Integer wrongCount;
    private Integer scriptVersion;
    private LocalDateTime startedAt;
    private LocalDateTime updatedAt;
}
