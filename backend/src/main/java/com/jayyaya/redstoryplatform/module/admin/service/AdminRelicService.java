package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminRelicSaveRequest;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.story.entity.HistoryChapter;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.HistoryChapterMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 后台历史信物管理服务。
 */
@Service
public class AdminRelicService {

    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final CulturalRelicMapper culturalRelicMapper;
    private final HistoryChapterMapper historyChapterMapper;
    private final StoryScriptMapper storyScriptMapper;

    public AdminRelicService(CulturalRelicMapper culturalRelicMapper,
                             HistoryChapterMapper historyChapterMapper,
                             StoryScriptMapper storyScriptMapper) {
        this.culturalRelicMapper = culturalRelicMapper;
        this.historyChapterMapper = historyChapterMapper;
        this.storyScriptMapper = storyScriptMapper;
    }

    public List<CulturalRelic> listAll() {
        return culturalRelicMapper.selectList(
                new LambdaQueryWrapper<CulturalRelic>()
                        .orderByAsc(CulturalRelic::getSortOrder)
                        .orderByAsc(CulturalRelic::getRelicId)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public CulturalRelic create(AdminRelicSaveRequest req) {
        validateChapterExists(req.getChapterId());
        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        CulturalRelic relic = new CulturalRelic();
        relic.setChapterId(req.getChapterId());
        relic.setRelicName(req.getRelicName().trim());
        relic.setEra(req.getEra());
        relic.setImageUrl(req.getImageUrl().trim());
        relic.setHistoricalStory(req.getHistoricalStory());
        relic.setUnlockHint(req.getUnlockHint());
        relic.setIsEnabled(req.getIsEnabled() != null ? req.getIsEnabled() : 1);
        relic.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        relic.setCreatedAt(now);
        relic.setUpdatedAt(now);
        culturalRelicMapper.insert(relic);
        return relic;
    }

    @Transactional(rollbackFor = Exception.class)
    public CulturalRelic update(Long relicId, AdminRelicSaveRequest req) {
        CulturalRelic relic = culturalRelicMapper.selectById(relicId);
        if (relic == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "信物不存在");
        }
        validateChapterExists(req.getChapterId());
        relic.setChapterId(req.getChapterId());
        relic.setRelicName(req.getRelicName().trim());
        relic.setEra(req.getEra());
        relic.setImageUrl(req.getImageUrl().trim());
        relic.setHistoricalStory(req.getHistoricalStory());
        relic.setUnlockHint(req.getUnlockHint());
        if (req.getIsEnabled() != null) {
            relic.setIsEnabled(req.getIsEnabled());
        }
        if (req.getSortOrder() != null) {
            relic.setSortOrder(req.getSortOrder());
        }
        relic.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        culturalRelicMapper.updateById(relic);
        return relic;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long relicId) {
        CulturalRelic relic = culturalRelicMapper.selectById(relicId);
        if (relic == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "信物不存在");
        }
        Long refCount = storyScriptMapper.selectCount(
                new LambdaQueryWrapper<StoryScript>().eq(StoryScript::getRewardRelicId, relicId)
        );
        if (refCount != null && refCount > 0) {
            throw new BusinessException(ErrorCode.RELIC_IN_USE);
        }
        culturalRelicMapper.deleteById(relicId);
    }

    private void validateChapterExists(Long chapterId) {
        HistoryChapter chapter = historyChapterMapper.selectById(chapterId);
        if (chapter == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "关联历史时期不存在");
        }
    }
}
