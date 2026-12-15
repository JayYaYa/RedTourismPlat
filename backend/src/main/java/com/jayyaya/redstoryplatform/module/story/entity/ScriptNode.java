package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D2 剧本节点。
 */
@Data
@TableName("script_node")
public class ScriptNode {

    @TableId(type = IdType.ASSIGN_ID)
    private Long nodeId;
    private Long scriptId;
    private String nodeType;
    private String speakerName;
    private String content;
    private String questionType;
    private Long defaultNextNodeId;
    private Long counterfactualNodeId;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
