package com.jayyaya.redstoryplatform.module.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 后台节点素材槽位绑定请求。
 */
@Data
public class AdminNodeMediaRequest {

    @NotNull(message = "items 不能为空")
    private List<MediaSlotItem> items;

    @Data
    public static class MediaSlotItem {
        @NotNull(message = "assetId 不能为空")
        private Long assetId;

        @NotBlank(message = "usageSlot 不能为空")
        private String usageSlot;

        private Integer sortOrder = 0;
    }
}
