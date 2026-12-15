package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D2 节点标准答案与解析（仅 P4 判分与管理端可读）。
 */
@Data
@TableName("node_answer_config")
public class NodeAnswerConfig {

    @TableId(type = IdType.ASSIGN_ID)
    private Long answerId;
    private Long nodeId;
    private String answerConfigJson;
    private String answerAliasesJson;
    private Integer moralePenalty;
    private String historicalAnalysis;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
