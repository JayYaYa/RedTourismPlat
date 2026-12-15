package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D2 决策选项与分支跳转。
 */
@Data
@TableName("node_option")
public class NodeOption {

    @TableId(type = IdType.ASSIGN_ID)
    private Long optionId;
    private Long nodeId;
    private String optionKey;
    private String optionText;
    private Long targetNodeId;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
