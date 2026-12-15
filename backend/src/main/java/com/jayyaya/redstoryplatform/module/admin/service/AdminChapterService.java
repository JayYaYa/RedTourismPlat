package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.module.admin.dto.AdminChapterSaveRequest;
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
 * 后台历史时期管理服务。
 */
@Service
public class AdminChapterService {

    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final HistoryChapterMapper historyChapterMapper;
    private final StoryScriptMapper storyScriptMapper;

    public AdminChapterService(HistoryChapterMapper historyChapterMapper,
                               StoryScriptMapper storyScriptMapper) {
        this.historyChapterMapper = historyChapterMapper;
        this.storyScriptMapper = storyScriptMapper;
    }

    public List<HistoryChapter> listAll() {
        return historyChapterMapper.selectList(
                new LambdaQueryWrapper<HistoryChapter>()
                        .orderByAsc(HistoryChapter::getSortOrder)
                        .orderByAsc(HistoryChapter::getChapterId)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public HistoryChapter create(AdminChapterSaveRequest req) {
        LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
        HistoryChapter chapter = new HistoryChapter();
        chapter.setChapterName(req.getChapterName().trim());
        chapter.setDescription(req.getDescription());
        chapter.setSortOrder(req.getSortOrder());
        chapter.setStatus(req.getStatus() != null ? req.getStatus() : 1);
        chapter.setCreatedAt(now);
        chapter.setUpdatedAt(now);
        historyChapterMapper.insert(chapter);
        return chapter;
    }

    @Transactional(rollbackFor = Exception.class)
    public HistoryChapter update(Long chapterId, AdminChapterSaveRequest req) {
        HistoryChapter chapter = historyChapterMapper.selectById(chapterId);
        if (chapter == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "历史时期不存在");
        }
        chapter.setChapterName(req.getChapterName().trim());
        chapter.setDescription(req.getDescription());
        chapter.setSortOrder(req.getSortOrder());
        if (req.getStatus() != null) {
            chapter.setStatus(req.getStatus());
        }
        chapter.setUpdatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        historyChapterMapper.updateById(chapter);
        return chapter;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long chapterId) {
        HistoryChapter chapter = historyChapterMapper.selectById(chapterId);
        if (chapter == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "历史时期不存在");
        }
        Long scriptCount = storyScriptMapper.selectCount(
                new LambdaQueryWrapper<StoryScript>().eq(StoryScript::getChapterId, chapterId)
        );
        if (scriptCount != null && scriptCount > 0) {
            throw new BusinessException(ErrorCode.CHAPTER_HAS_SCRIPTS);
        }
        historyChapterMapper.deleteById(chapterId);
    }
}
