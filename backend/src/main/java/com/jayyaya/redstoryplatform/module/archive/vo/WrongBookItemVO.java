package com.jayyaya.redstoryplatform.module.archive.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 错题本列表项视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WrongBookItemVO {

    private Long wrongId;
    private Long scriptId;
    private String scriptTitle;
    private Long nodeId;
    private String questionSummary;
    private String chapterName;
    private Integer wrongCount;
    private LocalDateTime lastWrongAt;
    private Boolean isMastered;
}
