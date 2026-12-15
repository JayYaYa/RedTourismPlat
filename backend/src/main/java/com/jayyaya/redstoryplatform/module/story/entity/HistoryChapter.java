package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D2 历史时期。
 */
@Data
@TableName("history_chapter")
public class HistoryChapter {

    @TableId(type = IdType.ASSIGN_ID)
    private Long chapterId;
    private String chapterName;
    private String description;
    private Integer sortOrder;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
