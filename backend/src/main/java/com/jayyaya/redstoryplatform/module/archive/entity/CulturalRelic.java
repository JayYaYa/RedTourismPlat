package com.jayyaya.redstoryplatform.module.archive.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D3 历史信物图鉴。
 */
@Data
@TableName("cultural_relic")
public class CulturalRelic {

    @TableId(type = IdType.ASSIGN_ID)
    private Long relicId;
    private Long chapterId;
    private String relicName;
    private String era;
    private String imageUrl;
    private String historicalStory;
    private String unlockHint;
    private Integer isEnabled;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
