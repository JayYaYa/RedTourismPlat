package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 剧本发布/DAG 校验结果视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublishResultVO {

    private Boolean valid;
    private List<ValidationError> errors;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidationError {
        private Long nodeId;
        private String field;
        private String message;
    }
}
