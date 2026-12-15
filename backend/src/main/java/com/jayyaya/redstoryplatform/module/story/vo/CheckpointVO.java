package com.jayyaya.redstoryplatform.module.story.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 闯关断点视图（对齐接口文档 7.6 节）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckpointVO {

    private Long checkpointId;
    private Long scriptId;
    private Integer scriptVersion;
    private Long currentNodeId;
    private Long checkpointNodeId;
    private Integer currentMorale;
    private Integer wrongCount;
    private String startedAt;
    private String updatedAt;
}
