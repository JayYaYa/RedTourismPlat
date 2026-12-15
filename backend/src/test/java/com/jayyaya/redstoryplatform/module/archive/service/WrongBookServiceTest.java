package com.jayyaya.redstoryplatform.module.archive.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.archive.entity.UserWrongBook;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserWrongBookMapper;
import com.jayyaya.redstoryplatform.module.archive.vo.ReplayResultVO;
import com.jayyaya.redstoryplatform.module.story.dto.AnswerRequest;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeInteractionLog;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.judge.AnswerJudgeFactory;
import com.jayyaya.redstoryplatform.module.story.judge.AnswerJudgeStrategy;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.module.story.service.PlayEngineService;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.ActorType;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WrongBookServiceTest {

    @Mock
    private UserWrongBookMapper wrongBookMapper;
    @Mock
    private StoryScriptMapper storyScriptMapper;
    @Mock
    private HistoryChapterMapper historyChapterMapper;
    @Mock
    private ScriptNodeMapper scriptNodeMapper;
    @Mock
    private NodeAnswerConfigMapper answerConfigMapper;
    @Mock
    private NodeInteractionLogMapper interactionLogMapper;
    @Mock
    private AnswerJudgeFactory answerJudgeFactory;
    @Mock
    private AnswerJudgeStrategy judgeStrategy;
    @Mock
    private PlayEngineService playEngineService;

    private WrongBookService wrongBookService;

    @BeforeEach
    void setUp() {
        MybatisConfiguration cfg = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), UserWrongBook.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), NodeInteractionLog.class);
        wrongBookService = new WrongBookService(
                wrongBookMapper,
                storyScriptMapper,
                historyChapterMapper,
                scriptNodeMapper,
                answerConfigMapper,
                interactionLogMapper,
                answerJudgeFactory,
                playEngineService,
                new ObjectMapper()
        );
    }

    @Test
    void shouldReplayWithSceneType2AndMarkMasteredWhenCorrect() {
        ActorContext user = new ActorContext(ActorType.USER, 10001L, "learner", "ROLE_USER");
        UserWrongBook wrong = buildWrongBook(6001L, 1, 0);
        ScriptNode node = buildQuizNode(3103L);
        NodeAnswerConfig cfg = new NodeAnswerConfig();
        cfg.setHistoricalAnalysis("史实依据");

        when(wrongBookMapper.selectOne(any())).thenReturn(wrong);
        when(scriptNodeMapper.selectById(3103L)).thenReturn(node);
        when(answerConfigMapper.selectOne(any())).thenReturn(cfg);
        when(answerJudgeFactory.getStrategy("SINGLE")).thenReturn(judgeStrategy);
        when(judgeStrategy.judge(any(), any())).thenReturn(true);

        AnswerRequest req = new AnswerRequest();
        AnswerRequest.AnswerPayload payload = new AnswerRequest.AnswerPayload();
        payload.setOptionKey("B");
        req.setAnswer(payload);

        ReplayResultVO res = wrongBookService.replay(user, 6001L, req, "req-123");

        assertTrue(res.getCorrect());
        assertTrue(res.getIsMastered());
        assertEquals(1, res.getWrongCount());

        ArgumentCaptor<NodeInteractionLog> logCaptor = ArgumentCaptor.forClass(NodeInteractionLog.class);
        verify(interactionLogMapper).insert(logCaptor.capture());
        NodeInteractionLog insertedLog = logCaptor.getValue();
        assertEquals(WrongBookService.REPLAY_SCENE_TYPE, insertedLog.getSceneType());
        assertEquals(1, insertedLog.getIsCorrect());
    }

    @Test
    void shouldIncrementWrongCountWhenReplayWrong() {
        ActorContext user = new ActorContext(ActorType.USER, 10001L, "learner", "ROLE_USER");
        UserWrongBook wrong = buildWrongBook(6001L, 2, 1);
        ScriptNode node = buildQuizNode(3103L);
        NodeAnswerConfig cfg = new NodeAnswerConfig();

        when(wrongBookMapper.selectOne(any())).thenReturn(wrong);
        when(scriptNodeMapper.selectById(3103L)).thenReturn(node);
        when(answerConfigMapper.selectOne(any())).thenReturn(cfg);
        when(answerJudgeFactory.getStrategy("SINGLE")).thenReturn(judgeStrategy);
        when(judgeStrategy.judge(any(), any())).thenReturn(false);

        AnswerRequest req = new AnswerRequest();
        req.setAnswer(new AnswerRequest.AnswerPayload());

        ReplayResultVO res = wrongBookService.replay(user, 6001L, req, "req-456");

        assertFalse(res.getCorrect());
        assertFalse(res.getIsMastered());
        assertEquals(3, res.getWrongCount());
    }

    @Test
    void shouldRejectMasteredTrueWhenLatestReplayNotPassed() {
        ActorContext user = new ActorContext(ActorType.USER, 10001L, "learner", "ROLE_USER");
        UserWrongBook wrong = buildWrongBook(6001L, 1, 0);
        NodeInteractionLog latestFail = new NodeInteractionLog();
        latestFail.setIsCorrect(0);

        when(wrongBookMapper.selectOne(any())).thenReturn(wrong);
        when(interactionLogMapper.selectOne(any())).thenReturn(latestFail);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> wrongBookService.updateMastered(user, 6001L, true));
        assertEquals(ErrorCode.REPLAY_NOT_PASSED.getCode(), ex.getCode());
    }

    private UserWrongBook buildWrongBook(Long wrongId, int wrongCount, int mastered) {
        UserWrongBook w = new UserWrongBook();
        w.setWrongId(wrongId);
        w.setActorType(1);
        w.setActorId(10001L);
        w.setScriptId(3001L);
        w.setScriptVersion(1);
        w.setNodeId(3103L);
        w.setWrongCount(wrongCount);
        w.setIsMastered(mastered);
        return w;
    }

    private ScriptNode buildQuizNode(Long nodeId) {
        ScriptNode node = new ScriptNode();
        node.setNodeId(nodeId);
        node.setNodeType("QUIZ");
        node.setQuestionType("SINGLE");
        return node;
    }
}
