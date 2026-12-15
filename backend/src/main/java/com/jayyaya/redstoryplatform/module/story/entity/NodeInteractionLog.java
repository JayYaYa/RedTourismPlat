package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D8 双轨节点交互与作答流水。
 */
@Data
@TableName("node_interaction_log")
public class NodeInteractionLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long interactionId;
    private Integer actorType;
    private Long actorId;
    private Long scriptId;
    private Integer scriptVersion;
    private Long nodeId;
    private String nodeType;
    private Integer sceneType;
    private String submittedAnswer;
    private Integer isFirstAttempt;
    private Integer isCorrect;
    private Integer isPlayedComplete;
    private Integer costSeconds;
    private String requestId;
    private LocalDateTime createdAt;
}
