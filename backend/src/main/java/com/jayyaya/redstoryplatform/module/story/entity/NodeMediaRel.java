package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D3 节点与多媒体素材关联。
 */
@Data
@TableName("node_media_rel")
public class NodeMediaRel {

    @TableId(type = IdType.ASSIGN_ID)
    private Long relId;
    private Long nodeId;
    private Long assetId;
    private String usageSlot;
    private LocalDateTime createdAt;
}
