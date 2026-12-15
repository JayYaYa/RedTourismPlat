package com.jayyaya.redstoryplatform.module.archive.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 信物图鉴列表项视图（未解锁不返回高清图 imageUrl）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelicVO {

    private Long relicId;
    private String relicName;
    private Long chapterId;
    private String chapterName;
    private String era;
    private String imageUrl;
    private Boolean unlocked;
    private String unlockHint;
    private Integer sortOrder;
}
