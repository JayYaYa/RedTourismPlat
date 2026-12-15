package com.jayyaya.redstoryplatform.module.archive.vo;

import com.jayyaya.redstoryplatform.module.story.vo.NodeVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 错题详情与重演上下文视图（不含 targetNodeId 与标准答案）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WrongBookDetailVO {

    private Long wrongId;
    private Long scriptId;
    private String scriptTitle;
    private Long nodeId;
    private String questionSummary;
    private String chapterName;
    private Integer wrongCount;
    private LocalDateTime lastWrongAt;
    private Boolean isMastered;
    private String lastWrongAnswer;
    private String analysisSnapshot;
    private NodeVO replayContext;
}
