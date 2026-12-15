package com.jayyaya.redstoryplatform.module.story.judge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.story.vo.NodeVO;
import lombok.Data;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * CLUE 节点 content JSON 解析器（对齐接口文档 4.8 节）。
 */
@Component
public class ClueConfigParser {

    private final ObjectMapper objectMapper;

    public ClueConfigParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ClueNodeConfig parse(String contentJson) {
        if (!StringUtils.hasText(contentJson)) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "CLUE 节点缺少配置");
        }
        try {
            JsonNode root = objectMapper.readTree(contentJson);
            ClueNodeConfig config = new ClueNodeConfig();
            config.setText(root.has("text") ? root.get("text").asText("") : "");

            List<ClueItem> clues = new ArrayList<>();
            Set<String> allIds = new LinkedHashSet<>();
            if (root.has("clues") && root.get("clues").isArray()) {
                for (JsonNode c : root.get("clues")) {
                    ClueItem item = new ClueItem();
                    item.setClueId(c.path("clueId").asText(""));
                    item.setLabel(c.path("label").asText(""));
                    item.setX(c.path("x").asDouble(0.0));
                    item.setY(c.path("y").asDouble(0.0));
                    item.setWidth(c.path("width").asDouble(0.1));
                    item.setHeight(c.path("height").asDouble(0.1));
                    item.setHint(c.path("hint").asText(""));
                    item.setFoundText(c.path("foundText").asText(""));
                    if (StringUtils.hasText(item.getClueId())) {
                        clues.add(item);
                        allIds.add(item.getClueId());
                    }
                }
            }
            config.setClues(clues);

            List<String> required = new ArrayList<>();
            if (root.has("requiredClueIds") && root.get("requiredClueIds").isArray() && !root.get("requiredClueIds").isEmpty()) {
                for (JsonNode r : root.get("requiredClueIds")) {
                    if (r.isTextual() && StringUtils.hasText(r.asText())) {
                        required.add(r.asText());
                    }
                }
            } else {
                required.addAll(allIds);
            }
            config.setRequiredClueIds(required);
            return config;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "CLUE 节点 JSON 解析失败");
        }
    }

    public List<NodeVO.ClueVO> toClueVOs(ClueNodeConfig config, Set<String> collectedIds) {
        List<NodeVO.ClueVO> list = new ArrayList<>(config.getClues().size());
        for (ClueItem item : config.getClues()) {
            boolean found = collectedIds.contains(item.getClueId());
            list.add(NodeVO.ClueVO.builder()
                    .clueId(item.getClueId())
                    .label(item.getLabel())
                    .x(item.getX())
                    .y(item.getY())
                    .width(item.getWidth())
                    .height(item.getHeight())
                    .hint(item.getHint())
                    .found(found)
                    // 仅在 found=true 时返回 foundText
                    .foundText(found ? item.getFoundText() : null)
                    .build());
        }
        return list;
    }

    @Data
    public static class ClueNodeConfig {
        private String text;
        private List<String> requiredClueIds;
        private List<ClueItem> clues;
    }

    @Data
    public static class ClueItem {
        private String clueId;
        private String label;
        private Double x;
        private Double y;
        private Double width;
        private Double height;
        private String hint;
        private String foundText;
    }
}
