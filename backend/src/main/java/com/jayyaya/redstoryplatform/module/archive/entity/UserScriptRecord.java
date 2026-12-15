package com.jayyaya.redstoryplatform.module.archive.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * D6 双轨剧本最佳成绩。
 */
@Data
@TableName("user_script_record")
public class UserScriptRecord {

    @TableId(type = IdType.ASSIGN_ID)
    private Long recordId;
    private Integer actorType;
    private Long actorId;
    private Long scriptId;
    private Integer scriptVersion;
    private Integer bestScore;
    private BigDecimal bestFirstAccuracy;
    private Integer bestDurationSeconds;
    private String bestRating;
    private Integer clearCount;
    private LocalDateTime firstClearedAt;
    private LocalDateTime lastClearedAt;
}
