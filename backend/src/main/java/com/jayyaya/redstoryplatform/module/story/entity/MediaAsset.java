package com.jayyaya.redstoryplatform.module.story.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * D3 多媒体素材元数据。
 */
@Data
@TableName("media_asset")
public class MediaAsset {

    @TableId(type = IdType.ASSIGN_ID)
    private Long assetId;
    private String assetType;
    private String assetName;
    private String ossUrl;
    private String fileHash;
    private String mimeType;
    private String fileFormat;
    private Integer fileSize;
    private Integer status;
    private LocalDateTime createdAt;
}
