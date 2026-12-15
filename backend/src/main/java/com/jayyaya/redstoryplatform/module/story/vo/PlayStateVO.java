package com.jayyaya.redstoryplatform.module.story.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 开始/恢复闯关、查询断点、重整响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlayStateVO {

    private CheckpointVO checkpoint;
    private NodeVO node;
    private NoticeVO notice;
    private Boolean advanced;
}
