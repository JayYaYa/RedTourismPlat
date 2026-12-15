package com.jayyaya.redstoryplatform.module.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D1 成长称号阈值配置。
 */
@Data
@TableName("growth_title_config")
public class GrowthTitleConfig {

    @TableId(type = IdType.INPUT)
    private Integer titleId;
    private String titleName;
    private Integer minSpark;
    private Integer sortOrder;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
