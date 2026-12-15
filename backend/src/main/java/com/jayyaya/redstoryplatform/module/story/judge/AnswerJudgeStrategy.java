package com.jayyaya.redstoryplatform.module.story.judge;

import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;

/**
 * 题型判分策略接口。
 */
public interface AnswerJudgeStrategy {

    String questionType();

    boolean judge(AnswerRequest.AnswerPayload submitted, NodeAnswerConfig answerConfig);
}
