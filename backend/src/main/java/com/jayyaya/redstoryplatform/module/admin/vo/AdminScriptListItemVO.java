package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 管理端剧本列表项视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminScriptListItemVO {

    private Long scriptId;
    private Long scriptGroupId;
    private Integer version;
    private Boolean isCurrent;
    private String title;
    private Long chapterId;
    private String chapterName;
    private Integer status;
    private Boolean isFreeTrial;
    private Integer sortOrder;
    private LocalDateTime updatedAt;
}
