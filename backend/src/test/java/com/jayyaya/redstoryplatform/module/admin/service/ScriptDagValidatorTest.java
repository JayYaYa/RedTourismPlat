package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.module.admin.vo.PublishResultVO;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.story.entity.NodeAnswerConfig;
import com.jayyaya.redstoryplatform.module.story.entity.NodeOption;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.MediaAssetMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeMediaRelMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeOptionMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScriptDagValidatorTest {

    @Mock
    private ScriptNodeMapper scriptNodeMapper;
    @Mock
    private NodeOptionMapper optionMapper;
    @Mock
    private NodeAnswerConfigMapper answerConfigMapper;
    @Mock
    private NodeMediaRelMapper mediaRelMapper;
    @Mock
    private MediaAssetMapper mediaAssetMapper;
    @Mock
    private CulturalRelicMapper culturalRelicMapper;
    @Mock
    private StoryScriptMapper storyScriptMapper;

    private ScriptDagValidator validator;

    @BeforeEach
    void setUp() {
        MybatisConfiguration cfg = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), StoryScript.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), ScriptNode.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), NodeOption.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), NodeAnswerConfig.class);
        validator = new ScriptDagValidator(
                scriptNodeMapper,
                optionMapper,
                answerConfigMapper,
                mediaRelMapper,
                mediaAssetMapper,
                culturalRelicMapper,
                storyScriptMapper,
                new ObjectMapper()
        );
    }

    @Test
    void shouldPassValidScriptWithControlledCounterfactualLoop() {
        StoryScript script = buildScript(3001L);

        ScriptNode start = buildNode(1L, "START", null, 2L, null);
        ScriptNode quiz = buildNode(2L, "QUIZ", "SINGLE", null, null);
        ScriptNode cf = buildNode(3L, "COUNTERFACTUAL", null, 2L, null);
        ScriptNode ending = buildNode(4L, "ENDING", null, null, null);

        NodeOption optA = buildOption(11L, 2L, "A", 3L);
        NodeOption optB = buildOption(12L, 2L, "B", 4L);
        NodeAnswerConfig ans = new NodeAnswerConfig();
        ans.setNodeId(2L);
        ans.setAnswerConfigJson("{\"correctOptionKey\":\"B\"}");

        when(storyScriptMapper.selectCount(any())).thenReturn(0L);
        when(scriptNodeMapper.selectList(any())).thenReturn(List.of(start, quiz, cf, ending));
        when(optionMapper.selectList(any())).thenReturn(List.of(optA, optB));
        when(answerConfigMapper.selectList(any())).thenReturn(List.of(ans));
        when(mediaRelMapper.selectList(any())).thenReturn(List.of());

        PublishResultVO res = validator.validate(script);

        assertTrue(res.getValid(), () -> "Unexpected errors: " + res.getErrors());
        assertTrue(res.getErrors().isEmpty());
    }

    @Test
    void shouldRejectIllegalCycleBetweenStoryNodes() {
        StoryScript script = buildScript(3001L);

        ScriptNode start = buildNode(1L, "START", null, 2L, null);
        ScriptNode s1 = buildNode(2L, "STORY", null, 3L, null);
        ScriptNode s2 = buildNode(3L, "STORY", null, 2L, null);
        ScriptNode ending = buildNode(4L, "ENDING", null, null, null);

        when(storyScriptMapper.selectCount(any())).thenReturn(0L);
        when(scriptNodeMapper.selectList(any())).thenReturn(List.of(start, s1, s2, ending));
        when(optionMapper.selectList(any())).thenReturn(List.of());
        when(answerConfigMapper.selectList(any())).thenReturn(List.of());
        when(mediaRelMapper.selectList(any())).thenReturn(List.of());

        PublishResultVO res = validator.validate(script);

        assertFalse(res.getValid());
        assertTrue(res.getErrors().stream().anyMatch(e -> "cycle".equals(e.getField())));
    }

    @Test
    void shouldPassCipherNodeWithoutOptions() {
        StoryScript script = buildScript(3001L);

        ScriptNode start = buildNode(1L, "START", null, 2L, null);
        ScriptNode cipher = buildNode(2L, "QUIZ", "CIPHER", 4L, 3L);
        ScriptNode cf = buildNode(3L, "COUNTERFACTUAL", null, 2L, null);
        ScriptNode ending = buildNode(4L, "ENDING", null, null, null);

        NodeAnswerConfig ans = new NodeAnswerConfig();
        ans.setNodeId(2L);
        ans.setAnswerConfigJson("{\"answers\":[\"红军\"]}");

        when(storyScriptMapper.selectCount(any())).thenReturn(0L);
        when(scriptNodeMapper.selectList(any())).thenReturn(List.of(start, cipher, cf, ending));
        when(optionMapper.selectList(any())).thenReturn(List.of());
        when(answerConfigMapper.selectList(any())).thenReturn(List.of(ans));
        when(mediaRelMapper.selectList(any())).thenReturn(List.of());

        PublishResultVO res = validator.validate(script);

        assertTrue(res.getValid(), () -> "Unexpected errors: " + res.getErrors());
    }

    private StoryScript buildScript(Long scriptId) {
        StoryScript s = new StoryScript();
        s.setScriptId(scriptId);
        s.setScriptGroupId(scriptId);
        s.setChapterId(1002L);
        s.setSortOrder(1);
        s.setIsFreeTrial(1);
        return s;
    }

    private ScriptNode buildNode(Long id, String type, String qType, Long nextId, Long cfId) {
        ScriptNode n = new ScriptNode();
        n.setNodeId(id);
        n.setScriptId(3001L);
        n.setNodeType(type);
        n.setQuestionType(qType);
        n.setDefaultNextNodeId(nextId);
        n.setCounterfactualNodeId(cfId);
        return n;
    }

    private NodeOption buildOption(Long id, Long nodeId, String key, Long targetId) {
        NodeOption o = new NodeOption();
        o.setOptionId(id);
        o.setNodeId(nodeId);
        o.setOptionKey(key);
        o.setOptionText("选项" + key);
        o.setTargetNodeId(targetId);
        return o;
    }
}
