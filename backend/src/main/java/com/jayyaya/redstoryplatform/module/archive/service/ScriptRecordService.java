package com.jayyaya.redstoryplatform.module.archive.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.module.archive.entity.UserScriptRecord;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserScriptRecordMapper;
import com.jayyaya.redstoryplatform.module.archive.vo.ScriptRecordVO;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.security.ActorContext;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 通关记录查询服务（按剧本版本隔离）。
 */
@Service
public class ScriptRecordService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserScriptRecordMapper scriptRecordMapper;
    private final StoryScriptMapper storyScriptMapper;

    public ScriptRecordService(UserScriptRecordMapper scriptRecordMapper,
                               StoryScriptMapper storyScriptMapper) {
        this.scriptRecordMapper = scriptRecordMapper;
        this.storyScriptMapper = storyScriptMapper;
    }

    /**
     * 分页查询当前用户的通关记录（按 script_version 隔离，不跨版本聚合）。
     */
    public PageResult<ScriptRecordVO> listRecords(ActorContext actor, long page, long size) {
        long safePage = Math.max(1L, page);
        long safeSize = Math.min(Math.max(1L, size), MAX_PAGE_SIZE);

        Page<UserScriptRecord> pageResult = scriptRecordMapper.selectPage(
                new Page<>(safePage, safeSize),
                new LambdaQueryWrapper<UserScriptRecord>()
                        .eq(UserScriptRecord::getActorType, actor.getActorType().getCode())
                        .eq(UserScriptRecord::getActorId, actor.getActorId())
                        .orderByDesc(UserScriptRecord::getLastClearedAt)
                        .orderByDesc(UserScriptRecord::getRecordId)
        );

        List<UserScriptRecord> records = pageResult.getRecords();
        if (records.isEmpty()) {
            return new PageResult<>(Collections.emptyList(), pageResult.getTotal(), safePage, safeSize);
        }

        Set<Long> scriptIds = records.stream()
                .map(UserScriptRecord::getScriptId)
                .collect(Collectors.toSet());
        Map<Long, String> scriptTitleMap = storyScriptMapper.selectBatchIds(scriptIds).stream()
                .collect(Collectors.toMap(StoryScript::getScriptId, StoryScript::getTitle, (a, b) -> a));

        List<ScriptRecordVO> items = records.stream()
                .map(r -> ScriptRecordVO.builder()
                        .recordId(r.getRecordId())
                        .scriptId(r.getScriptId())
                        .scriptTitle(scriptTitleMap.getOrDefault(r.getScriptId(), ""))
                        .scriptVersion(r.getScriptVersion())
                        .bestScore(r.getBestScore())
                        .bestFirstAccuracy(r.getBestFirstAccuracy())
                        .bestDurationSeconds(r.getBestDurationSeconds())
                        .bestRating(r.getBestRating())
                        .clearCount(r.getClearCount())
                        .firstClearedAt(r.getFirstClearedAt())
                        .lastClearedAt(r.getLastClearedAt())
                        .build())
                .toList();

        return new PageResult<>(items, pageResult.getTotal(), safePage, safeSize);
    }
}
