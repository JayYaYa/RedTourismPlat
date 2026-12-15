package com.jayyaya.redstoryplatform.module.story.judge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.module.story.vo.NodeVO;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ClueConfigParserTest {

    private final ClueConfigParser parser = new ClueConfigParser(new ObjectMapper());

    @Test
    void shouldHideFoundTextUntilCollected() {
        String json = """
                {
                  "text": "点击画面寻找线索",
                  "requiredClueIds": ["clue_01", "clue_02"],
                  "clues": [
                    {"clueId": "clue_01", "label": "木箱", "x": 0.1, "y": 0.2, "width": 0.1, "height": 0.1, "hint": "左侧", "foundText": "发现半条被子"},
                    {"clueId": "clue_02", "label": "煤油灯", "x": 0.5, "y": 0.5, "width": 0.1, "height": 0.1, "hint": "桌上", "foundText": "发现留言条"}
                  ]
                }
                """;
        ClueConfigParser.ClueNodeConfig cfg = parser.parse(json);
        List<NodeVO.ClueVO> vos = parser.toClueVOs(cfg, Set.of("clue_01"));

        assertEquals(2, vos.size());
        assertTrue(vos.get(0).getFound());
        assertEquals("发现半条被子", vos.get(0).getFoundText());
        assertFalse(vos.get(1).getFound());
        assertNull(vos.get(1).getFoundText());
    }
}
