package com.jayyaya.redstoryplatform.module.auth.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 游客资产合并响应（对齐接口文档 3.6 节）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuestMergeVO {

    private boolean merged;
    private boolean alreadyMerged;
    private int scriptsMerged;
    private int relicsMerged;
    private int sparkTransferred;
}
