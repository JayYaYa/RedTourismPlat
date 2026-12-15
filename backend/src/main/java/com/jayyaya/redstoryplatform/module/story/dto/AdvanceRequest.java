package com.jayyaya.redstoryplatform.module.story.dto;

import lombok.Data;

/**
 * 剧情/搜证节点推进请求。
 */
@Data
public class AdvanceRequest {

    private String clueId;
    private Boolean skip;
}
