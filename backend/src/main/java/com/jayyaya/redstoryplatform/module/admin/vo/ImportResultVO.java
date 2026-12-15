package com.jayyaya.redstoryplatform.module.admin.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 批量导入结果视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportResultVO {

    private Boolean success;
    private Integer total;
    private Integer succeeded;
    private Integer failed;
    private List<RowError> rowErrors;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RowError {
        private Integer row;
        private String field;
        private String message;
    }
}
