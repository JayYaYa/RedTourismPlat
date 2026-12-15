package com.jayyaya.redstoryplatform.module.archive.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * D7 双轨星火流水。
 */
@Data
@TableName("spark_ledger")
public class SparkLedger {

    @TableId(type = IdType.ASSIGN_ID)
    private Long ledgerId;
    private Integer actorType;
    private Long actorId;
    private String sourceType;
    private String bizUniqueKey;
    private Long scriptId;
    private Long nodeId;
    private Integer deltaSpark;
    private Integer balanceAfter;
    private LocalDate recordDate;
    private LocalDateTime createdAt;
}
