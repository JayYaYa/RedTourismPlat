package com.jayyaya.redstoryplatform.module.archive.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.archive.entity.UserRelicCollection;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserRelicCollectionMapper;
import com.jayyaya.redstoryplatform.module.archive.vo.RelicVO;
import com.jayyaya.redstoryplatform.module.story.entity.HistoryChapter;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.ActorType;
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
class RelicServiceTest {

    @Mock
    private CulturalRelicMapper culturalRelicMapper;
    @Mock
    private UserRelicCollectionMapper relicCollectionMapper;
    @Mock
    private StoryScriptMapper storyScriptMapper;
    @Mock
    private HistoryChapterMapper historyChapterMapper;

    private RelicService relicService;

    @BeforeEach
    void setUp() {
        MybatisConfiguration cfg = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), CulturalRelic.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), UserRelicCollection.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), StoryScript.class);
        relicService = new RelicService(
                culturalRelicMapper,
                relicCollectionMapper,
                storyScriptMapper,
                historyChapterMapper
        );
    }

    @Test
    void shouldHideImageUrlForLockedRelics() {
        ActorContext guest = new ActorContext(ActorType.GUEST, 9001L, "guest_9001", "ROLE_GUEST");

        StoryScript s1 = new StoryScript();
        s1.setScriptId(3001L);
        s1.setRewardRelicId(2001L);
        StoryScript s2 = new StoryScript();
        s2.setScriptId(3002L);
        s2.setRewardRelicId(2002L);
        when(storyScriptMapper.selectList(any())).thenReturn(List.of(s1, s2));

        CulturalRelic unlockedRelic = new CulturalRelic();
        unlockedRelic.setRelicId(2001L);
        unlockedRelic.setChapterId(1002L);
        unlockedRelic.setRelicName("半条被子");
        unlockedRelic.setImageUrl("https://oss.example.com/2001.png");
        unlockedRelic.setUnlockHint("通关《半条被子》解锁");
        unlockedRelic.setIsEnabled(1);

        CulturalRelic lockedRelic = new CulturalRelic();
        lockedRelic.setRelicId(2002L);
        lockedRelic.setChapterId(1002L);
        lockedRelic.setRelicName("草鞋");
        lockedRelic.setImageUrl("https://oss.example.com/2002.png");
        lockedRelic.setUnlockHint("通关《飞夺泸定桥》解锁");
        lockedRelic.setIsEnabled(1);

        Page<CulturalRelic> page = new Page<>(1, 20);
        page.setRecords(List.of(unlockedRelic, lockedRelic));
        page.setTotal(2);
        when(culturalRelicMapper.selectPage(any(), any())).thenReturn(page);

        UserRelicCollection owned = new UserRelicCollection();
        owned.setRelicId(2001L);
        when(relicCollectionMapper.selectList(any())).thenReturn(List.of(owned));

        HistoryChapter ch = new HistoryChapter();
        ch.setChapterId(1002L);
        ch.setChapterName("万里长征");
        when(historyChapterMapper.selectBatchIds(any())).thenReturn(List.of(ch));

        PageResult<RelicVO> res = relicService.listRelics(guest, null, 1, 20);

        assertEquals(2, res.getRecords().size());
        assertTrue(res.getRecords().get(0).getUnlocked());
        assertEquals("https://oss.example.com/2001.png", res.getRecords().get(0).getImageUrl());
        assertFalse(res.getRecords().get(1).getUnlocked());
        assertNull(res.getRecords().get(1).getImageUrl());
        assertEquals("通关《飞夺泸定桥》解锁", res.getRecords().get(1).getUnlockHint());
    }

    @Test
    void shouldThrow30002WhenRelicLockedInDetail() {
        ActorContext user = new ActorContext(ActorType.USER, 10001L, "learner", "ROLE_USER");
        CulturalRelic relic = new CulturalRelic();
        relic.setRelicId(2002L);
        relic.setIsEnabled(1);
        relic.setUnlockHint("需通关前置剧本");
        when(culturalRelicMapper.selectById(2002L)).thenReturn(relic);
        when(relicCollectionMapper.selectCount(any())).thenReturn(0L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> relicService.getRelicDetail(user, 2002L));
        assertEquals(ErrorCode.RELIC_LOCKED.getCode(), ex.getCode());
        assertEquals("需通关前置剧本", ex.getMessage());
    }
}
