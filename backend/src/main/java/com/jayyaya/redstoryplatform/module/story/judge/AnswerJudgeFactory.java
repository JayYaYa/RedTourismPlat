package com.jayyaya.redstoryplatform.module.story.judge;

import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 判分策略工厂。
 */
@Component
public class AnswerJudgeFactory {

    private final Map<String, AnswerJudgeStrategy> strategyMap;

    public AnswerJudgeFactory(List<AnswerJudgeStrategy> strategies) {
        this.strategyMap = strategies.stream()
                .collect(Collectors.toMap(s -> s.questionType().toUpperCase(), Function.identity()));
    }

    public AnswerJudgeStrategy getStrategy(String questionType) {
        if (questionType == null) {
            throw new BusinessException(ErrorCode.NODE_ACTION_MISMATCH);
        }
        AnswerJudgeStrategy strategy = strategyMap.get(questionType.toUpperCase());
        if (strategy == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "不支持的题型: " + questionType);
        }
        return strategy;
    }
}
