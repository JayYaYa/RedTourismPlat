package com.jayyaya.redstoryplatform.module.story.judge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnswerJudgeStrategyTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldJudgeSingleChoice() {
        SingleChoiceJudgeStrategy strategy = new SingleChoiceJudgeStrategy(objectMapper);
        NodeAnswerConfig cfg = new NodeAnswerConfig();
        cfg.setAnswerConfigJson("{\"correctOptionKeys\":[\"B\"]}");

        AnswerRequest.AnswerPayload right = new AnswerRequest.AnswerPayload();
        right.setOptionKey("b");
        assertTrue(strategy.judge(right, cfg));

        AnswerRequest.AnswerPayload wrong = new AnswerRequest.AnswerPayload();
        wrong.setOptionKey("A");
        assertFalse(strategy.judge(wrong, cfg));
    }

    @Test
    void shouldJudgeMultiChoiceStrictly() {
        MultiChoiceJudgeStrategy strategy = new MultiChoiceJudgeStrategy(objectMapper);
        NodeAnswerConfig cfg = new NodeAnswerConfig();
        cfg.setAnswerConfigJson("{\"correctOptionKeys\":[\"A\",\"C\"]}");

        AnswerRequest.AnswerPayload exact = new AnswerRequest.AnswerPayload();
        exact.setOptionKeys(List.of("C", "a"));
        assertTrue(strategy.judge(exact, cfg));

        AnswerRequest.AnswerPayload partial = new AnswerRequest.AnswerPayload();
        partial.setOptionKeys(List.of("A"));
        assertFalse(strategy.judge(partial, cfg));
    }

    @Test
    void shouldJudgeSortOrderStrictly() {
        SortOrderJudgeStrategy strategy = new SortOrderJudgeStrategy(objectMapper);
        NodeAnswerConfig cfg = new NodeAnswerConfig();
        cfg.setAnswerConfigJson("{\"orderedOptionKeys\":[\"B\",\"A\",\"C\"]}");

        AnswerRequest.AnswerPayload exact = new AnswerRequest.AnswerPayload();
        exact.setOrderedOptionKeys(List.of("B", "A", "C"));
        assertTrue(strategy.judge(exact, cfg));

        AnswerRequest.AnswerPayload wrongOrder = new AnswerRequest.AnswerPayload();
        wrongOrder.setOrderedOptionKeys(List.of("A", "B", "C"));
        assertFalse(strategy.judge(wrongOrder, cfg));
    }

    @Test
    void shouldJudgeCipherWithNormalizationAndAliases() {
        CipherTextJudgeStrategy strategy = new CipherTextJudgeStrategy(objectMapper);
        NodeAnswerConfig cfg = new NodeAnswerConfig();
        cfg.setAnswerConfigJson("{\"answer\":\"永不消逝的电波\"}");
        cfg.setAnswerAliasesJson("[\"Red Radio\", \"电波\"]");

        AnswerRequest.AnswerPayload fullWidth = new AnswerRequest.AnswerPayload();
        fullWidth.setText("　ｒｅｄ　ｒａｄｉｏ ");
        // 全角空格转为半角空格
        assertTrue(strategy.judge(fullWidth, cfg));

        AnswerRequest.AnswerPayload alias = new AnswerRequest.AnswerPayload();
        alias.setText(" 电波 ");
        assertTrue(strategy.judge(alias, cfg));
    }
}
