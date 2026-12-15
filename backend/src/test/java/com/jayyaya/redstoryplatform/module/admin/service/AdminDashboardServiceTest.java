package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.jayyaya.redstoryplatform.module.admin.vo.TopWrongVO;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.story.entity.NodeInteractionLog;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceTest {

    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private NodeInteractionLogMapper interactionLogMapper;
    @Mock
    private StoryScriptMapper storyScriptMapper;

    private AdminDashboardService dashboardService;

    @BeforeEach
    void setUp() {
        MybatisConfiguration cfg = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), NodeInteractionLog.class);
        dashboardService = new AdminDashboardService(
                sysUserMapper,
                interactionLogMapper,
                storyScriptMapper
        );
    }

    @Test
    void shouldFilterNodesWithSampleSizeUnder10InTopWrong() {
        List<NodeInteractionLog> logs = new ArrayList<>();
        // 节点 3101：样本 5 次（< 10，应被过滤）
        for (int i = 0; i < 5; i++) {
            logs.add(buildFirstAttemptLog(3101L, 3001L, 0));
        }
        // 节点 3102：样本 10 次，错误 6 次（60%）
        for (int i = 0; i < 10; i++) {
            logs.add(buildFirstAttemptLog(3102L, 3001L, i < 6 ? 0 : 1));
        }
        when(interactionLogMapper.selectList(any())).thenReturn(logs);

        StoryScript s = new StoryScript();
        s.setScriptId(3001L);
        s.setTitle("半条被子");
        when(storyScriptMapper.selectBatchIds(any())).thenReturn(List.of(s));

        List<TopWrongVO> top = dashboardService.getTopWrongNodes(null, null, 10);

        assertEquals(1, top.size());
        assertEquals(3102L, top.get(0).getNodeId());
        assertEquals(new BigDecimal("0.6000"), top.get(0).getErrorRate());
        assertEquals(10L, top.get(0).getSampleSize());
    }

    private NodeInteractionLog buildFirstAttemptLog(Long nodeId, Long scriptId, int isCorrect) {
        NodeInteractionLog l = new NodeInteractionLog();
        l.setNodeId(nodeId);
        l.setScriptId(scriptId);
        l.setSceneType(1);
        l.setIsFirstAttempt(1);
        l.setIsCorrect(isCorrect);
        return l;
    }
}
