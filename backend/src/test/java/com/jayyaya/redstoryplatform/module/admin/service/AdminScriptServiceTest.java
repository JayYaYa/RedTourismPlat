package com.jayyaya.redstoryplatform.module.admin.service;

import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminNodeSaveRequest;
import com.jayyaya.redstoryplatform.module.story.entity.ScriptNode;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.MediaAssetMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeAnswerConfigMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeMediaRelMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeOptionMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.ScriptNodeMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminScriptServiceTest {

    @Mock
    private StoryScriptMapper storyScriptMapper;
    @Mock
    private HistoryChapterMapper historyChapterMapper;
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
    private ScriptDagValidator dagValidator;

    private AdminScriptService adminScriptService;

    @BeforeEach
    void setUp() {
        adminScriptService = new AdminScriptService(
                storyScriptMapper,
                historyChapterMapper,
                scriptNodeMapper,
                optionMapper,
                answerConfigMapper,
                mediaRelMapper,
                mediaAssetMapper,
                dagValidator
        );
    }

    @Test
    void shouldRejectStructureChangeOnPublishedScriptWith40005() {
        ScriptNode node = new ScriptNode();
        node.setNodeId(3101L);
        node.setScriptId(3001L);
        node.setNodeType("STORY");
        node.setDefaultNextNodeId(3102L);

        StoryScript published = new StoryScript();
        published.setScriptId(3001L);
        published.setStatus(AdminScriptService.STATUS_PUBLISHED);

        when(scriptNodeMapper.selectById(3101L)).thenReturn(node);
        when(storyScriptMapper.selectById(3001L)).thenReturn(published);

        AdminNodeSaveRequest req = new AdminNodeSaveRequest();
        req.setNodeType("QUIZ");
        req.setContent("修改结构");
        req.setDefaultNextNodeId(3102L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminScriptService.updateNode(3101L, req));
        assertEquals(ErrorCode.SCRIPT_ALREADY_PUBLISHED.getCode(), ex.getCode());
    }

    @Test
    void shouldRejectUnpublishLastTrialScript() {
        StoryScript publishedTrial = new StoryScript();
        publishedTrial.setScriptId(3001L);
        publishedTrial.setStatus(AdminScriptService.STATUS_PUBLISHED);
        publishedTrial.setIsFreeTrial(1);

        when(storyScriptMapper.selectById(3001L)).thenReturn(publishedTrial);
        when(storyScriptMapper.selectCount(any())).thenReturn(0L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminScriptService.unpublishScript(3001L));
        assertEquals(ErrorCode.PUBLISH_DAG_INVALID.getCode(), ex.getCode());
    }
}
