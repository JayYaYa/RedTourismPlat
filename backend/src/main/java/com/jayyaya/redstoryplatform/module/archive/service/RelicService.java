package com.jayyaya.redstoryplatform.module.archive.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.archive.entity.UserRelicCollection;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserRelicCollectionMapper;
import com.jayyaya.redstoryplatform.module.archive.vo.RelicDetailVO;
import com.jayyaya.redstoryplatform.module.archive.vo.RelicVO;
import com.jayyaya.redstoryplatform.module.story.entity.HistoryChapter;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.security.ActorContext;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 历史信物图鉴服务（支持注册用户与游客双轨查询）。
 */
@Service
public class RelicService {

    private static final int MAX_PAGE_SIZE = 100;

    private final CulturalRelicMapper culturalRelicMapper;
    private final UserRelicCollectionMapper relicCollectionMapper;
    private final StoryScriptMapper storyScriptMapper;
    private final HistoryChapterMapper historyChapterMapper;

    public RelicService(CulturalRelicMapper culturalRelicMapper,
                        UserRelicCollectionMapper relicCollectionMapper,
                        StoryScriptMapper storyScriptMapper,
                        HistoryChapterMapper historyChapterMapper) {
        this.culturalRelicMapper = culturalRelicMapper;
        this.relicCollectionMapper = relicCollectionMapper;
        this.storyScriptMapper = storyScriptMapper;
        this.historyChapterMapper = historyChapterMapper;
    }

    /**
     * 分页查询信物图鉴（仅返回启用且至少绑定 1 个剧本的信物；未解锁项隐藏高清图）。
     */
    public PageResult<RelicVO> listRelics(ActorContext actor, Long chapterId, long page, long size) {
        long safePage = Math.max(1L, page);
        long safeSize = Math.min(Math.max(1L, size), MAX_PAGE_SIZE);

        List<StoryScript> boundScripts = storyScriptMapper.selectList(
                new LambdaQueryWrapper<StoryScript>().isNotNull(StoryScript::getRewardRelicId)
        );
        Set<Long> boundRelicIds = boundScripts.stream()
                .map(StoryScript::getRewardRelicId)
                .collect(Collectors.toSet());
        if (boundRelicIds.isEmpty()) {
            return PageResult.empty(safePage, safeSize);
        }

        LambdaQueryWrapper<CulturalRelic> wrapper = new LambdaQueryWrapper<CulturalRelic>()
                .eq(CulturalRelic::getIsEnabled, 1)
                .in(CulturalRelic::getRelicId, boundRelicIds)
                .orderByAsc(CulturalRelic::getSortOrder)
                .orderByAsc(CulturalRelic::getRelicId);
        if (chapterId != null) {
            wrapper.eq(CulturalRelic::getChapterId, chapterId);
        }

        Page<CulturalRelic> pageResult = culturalRelicMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<CulturalRelic> relics = pageResult.getRecords();
        if (relics.isEmpty()) {
            return new PageResult<>(Collections.emptyList(), pageResult.getTotal(), safePage, safeSize);
        }

        Set<Long> unlockedRelicIds = loadUnlockedRelicIds(actor);
        Map<Long, String> chapterNameMap = loadChapterNameMap(relics);

        List<RelicVO> records = relics.stream().map(relic -> {
            boolean unlocked = unlockedRelicIds.contains(relic.getRelicId());
            return RelicVO.builder()
                    .relicId(relic.getRelicId())
                    .relicName(relic.getRelicName())
                    .chapterId(relic.getChapterId())
                    .chapterName(chapterNameMap.getOrDefault(relic.getChapterId(), ""))
                    .era(relic.getEra())
                    // 未解锁项仅返回剪影标记与获取提示，绝不下发高清图
                    .imageUrl(unlocked ? relic.getImageUrl() : null)
                    .unlocked(unlocked)
                    .unlockHint(relic.getUnlockHint())
                    .sortOrder(relic.getSortOrder())
                    .build();
        }).toList();

        return new PageResult<>(records, pageResult.getTotal(), safePage, safeSize);
    }

    /**
     * 查询信物详情（未解锁返回 30002 并携带获取提示）。
     */
    public RelicDetailVO getRelicDetail(ActorContext actor, Long relicId) {
        CulturalRelic relic = culturalRelicMapper.selectById(relicId);
        if (relic == null || !Integer.valueOf(1).equals(relic.getIsEnabled())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "信物不存在或未启用");
        }

        Long count = relicCollectionMapper.selectCount(
                new LambdaQueryWrapper<UserRelicCollection>()
                        .eq(UserRelicCollection::getActorType, actor.getActorType().getCode())
                        .eq(UserRelicCollection::getActorId, actor.getActorId())
                        .eq(UserRelicCollection::getRelicId, relicId)
        );
        if (count == null || count == 0) {
            String hint = relic.getUnlockHint() != null && !relic.getUnlockHint().isBlank()
                    ? relic.getUnlockHint()
                    : ErrorCode.RELIC_LOCKED.getMessage();
            throw new BusinessException(ErrorCode.RELIC_LOCKED, hint);
        }

        HistoryChapter chapter = relic.getChapterId() == null ? null : historyChapterMapper.selectById(relic.getChapterId());
        String chapterName = chapter == null ? "" : chapter.getChapterName();

        List<StoryScript> scripts = storyScriptMapper.selectList(
                new LambdaQueryWrapper<StoryScript>()
                        .eq(StoryScript::getRewardRelicId, relicId)
                        .eq(StoryScript::getIsCurrent, 1)
                        .orderByAsc(StoryScript::getSortOrder)
        );
        List<RelicDetailVO.RelatedScriptVO> relatedScripts = scripts.stream()
                .map(s -> new RelicDetailVO.RelatedScriptVO(s.getScriptId(), s.getTitle()))
                .toList();

        return RelicDetailVO.builder()
                .relicId(relic.getRelicId())
                .relicName(relic.getRelicName())
                .chapterId(relic.getChapterId())
                .chapterName(chapterName)
                .era(relic.getEra())
                .imageUrl(relic.getImageUrl())
                .historicalStory(relic.getHistoricalStory())
                .unlocked(true)
                .relatedScripts(relatedScripts)
                .build();
    }

    private Set<Long> loadUnlockedRelicIds(ActorContext actor) {
        return relicCollectionMapper.selectList(
                        new LambdaQueryWrapper<UserRelicCollection>()
                                .eq(UserRelicCollection::getActorType, actor.getActorType().getCode())
                                .eq(UserRelicCollection::getActorId, actor.getActorId())
                ).stream()
                .map(UserRelicCollection::getRelicId)
                .collect(Collectors.toSet());
    }

    private Map<Long, String> loadChapterNameMap(List<CulturalRelic> relics) {
        Set<Long> chapterIds = relics.stream()
                .map(CulturalRelic::getChapterId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        if (chapterIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return historyChapterMapper.selectBatchIds(chapterIds).stream()
                .collect(Collectors.toMap(HistoryChapter::getChapterId, HistoryChapter::getChapterName, (a, b) -> a));
    }
}
