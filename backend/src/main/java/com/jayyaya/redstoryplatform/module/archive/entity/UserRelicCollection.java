package com.jayyaya.redstoryplatform.module.archive.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D6 双轨信物点亮记录。
 */
@Data
@TableName("user_relic_collection")
public class UserRelicCollection {

    @TableId(type = IdType.ASSIGN_ID)
    private Long collectionId;
    private Integer actorType;
    private Long actorId;
    private Long relicId;
    private Long sourceScriptId;
    private LocalDateTime unlockedAt;
}
