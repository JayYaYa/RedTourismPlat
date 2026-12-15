package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D2 互动剧本（含奖励与版本字段）。
 */
@Data
@TableName("story_script")
public class StoryScript {

    @TableId(type = IdType.ASSIGN_ID)
    private Long scriptId;
    private Long chapterId;
    private Long scriptGroupId;
    private Integer version;
    private Integer isCurrent;
    private String title;
    private Integer sortOrder;
    private String summary;
    private String eraBackground;
    private String roleBriefing;
    private String taskGoal;
    private Integer estimatedMinutes;
    private Integer initMorale;
    private Integer isFreeTrial;
    private Long rewardRelicId;
    private Integer firstClearSpark;
    private Integer perfectClearSpark;
    private String closingQuote;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
