package com.jayyaya.redstoryplatform.module.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.module.admin.vo.DashboardOverviewVO;
import com.jayyaya.redstoryplatform.module.admin.vo.ScriptFunnelVO;
import com.jayyaya.redstoryplatform.module.admin.vo.TopWrongVO;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.story.entity.NodeInteractionLog;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.security.ActorType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 后台运营看板服务（严格仅统计 scene_type = 1 的正常推演流水）。
 */
@Service
public class AdminDashboardService {

    private static final int NORMAL_SCENE_TYPE = 1;
    private static final int TOP_WRONG_MIN_SAMPLE = 10;
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final SysUserMapper sysUserMapper;
    private final NodeInteractionLogMapper interactionLogMapper;
    private final StoryScriptMapper storyScriptMapper;

    public AdminDashboardService(SysUserMapper sysUserMapper,
                                 NodeInteractionLogMapper interactionLogMapper,
                                 StoryScriptMapper storyScriptMapper) {
        this.sysUserMapper = sysUserMapper;
        this.interactionLogMapper = interactionLogMapper;
        this.storyScriptMapper = storyScriptMapper;
    }

    public DashboardOverviewVO getOverview(LocalDate from, LocalDate to) {
        Long registeredUsers = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getStatus, 1)
        );

        LocalDate today = LocalDate.now(SHANGHAI_ZONE);
        LocalDate effectiveFrom = from != null ? from : today;
        LocalDate effectiveTo = to != null ? to : today;
        List<NodeInteractionLog> logs = loadNormalLogs(effectiveFrom, effectiveTo);

        Set<Long> dauRegSet = new HashSet<>();
        Set<Long> dauGuestSet = new HashSet<>();
        long totalPlays = 0L;
        long firstAttemptTotal = 0L;
        long firstAttemptCorrect = 0L;

        for (NodeInteractionLog log : logs) {
            if (Integer.valueOf(ActorType.USER.getCode()).equals(log.getActorType())) {
                dauRegSet.add(log.getActorId());
            } else if (Integer.valueOf(ActorType.GUEST.getCode()).equals(log.getActorType())) {
                dauGuestSet.add(log.getActorId());
            }
            if ("ENDING".equals(log.getNodeType())) {
                totalPlays++;
            }
            if (Integer.valueOf(1).equals(log.getIsFirstAttempt()) && log.getIsCorrect() != null) {
                firstAttemptTotal++;
                if (Integer.valueOf(1).equals(log.getIsCorrect())) {
                    firstAttemptCorrect++;
                }
            }
        }

        BigDecimal accuracy = firstAttemptTotal == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(firstAttemptCorrect).divide(BigDecimal.valueOf(firstAttemptTotal), 4, RoundingMode.HALF_UP);

        return DashboardOverviewVO.builder()
                .registeredUsers(registeredUsers == null ? 0L : registeredUsers)
                .dauRegistered((long) dauRegSet.size())
                .dauGuest((long) dauGuestSet.size())
                .totalPlays(totalPlays)
                .firstTryAccuracy(accuracy)
                .build();
    }

    public List<ScriptFunnelVO> getScriptFunnel(LocalDate from, LocalDate to, Long scriptId) {
        List<NodeInteractionLog> logs = loadNormalLogs(from, to);
        if (scriptId != null) {
            logs = logs.stream().filter(l -> scriptId.equals(l.getScriptId())).toList();
        }
        if (logs.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, Set<String>> startActorsByScript = new HashMap<>();
        Map<Long, Set<String>> endingActorsByScript = new HashMap<>();
        for (NodeInteractionLog log : logs) {
            String actorKey = log.getActorType() + ":" + log.getActorId();
            if ("START".equals(log.getNodeType())) {
                startActorsByScript.computeIfAbsent(log.getScriptId(), k -> new HashSet<>()).add(actorKey);
            } else if ("ENDING".equals(log.getNodeType())) {
                endingActorsByScript.computeIfAbsent(log.getScriptId(), k -> new HashSet<>()).add(actorKey);
            }
        }

        Set<Long> scriptIds = new HashSet<>();
        scriptIds.addAll(startActorsByScript.keySet());
        scriptIds.addAll(endingActorsByScript.keySet());
        if (scriptIds.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, String> titleMap = storyScriptMapper.selectBatchIds(scriptIds).stream()
                .collect(Collectors.toMap(StoryScript::getScriptId, StoryScript::getTitle, (a, b) -> a));

        List<ScriptFunnelVO> result = new ArrayList<>();
        for (Long sid : scriptIds) {
            long entered = startActorsByScript.getOrDefault(sid, Collections.emptySet()).size();
            long cleared = endingActorsByScript.getOrDefault(sid, Collections.emptySet()).size();
            BigDecimal rate = entered == 0
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(cleared).divide(BigDecimal.valueOf(entered), 4, RoundingMode.HALF_UP);
            result.add(ScriptFunnelVO.builder()
                    .scriptId(sid)
                    .scriptTitle(titleMap.getOrDefault(sid, ""))
                    .enteredUsers(entered)
                    .clearedUsers(cleared)
                    .completionRate(rate)
                    .build());
        }
        result.sort(Comparator.comparingLong(ScriptFunnelVO::getEnteredUsers).reversed());
        return result;
    }

    public List<TopWrongVO> getTopWrongNodes(LocalDate from, LocalDate to, int limit) {
        int safeLimit = Math.min(Math.max(1, limit), 100);
        List<NodeInteractionLog> logs = loadNormalLogs(from, to).stream()
                .filter(l -> Integer.valueOf(1).equals(l.getIsFirstAttempt()) && l.getIsCorrect() != null)
                .toList();
        if (logs.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, Long> totalByNode = new HashMap<>();
        Map<Long, Long> wrongByNode = new HashMap<>();
        Map<Long, Long> scriptByNode = new HashMap<>();
        for (NodeInteractionLog log : logs) {
            Long nid = log.getNodeId();
            totalByNode.merge(nid, 1L, Long::sum);
            scriptByNode.putIfAbsent(nid, log.getScriptId());
            if (Integer.valueOf(0).equals(log.getIsCorrect())) {
                wrongByNode.merge(nid, 1L, Long::sum);
            }
        }

        Set<Long> scriptIds = new HashSet<>(scriptByNode.values());
        Map<Long, String> titleMap = scriptIds.isEmpty() ? Collections.emptyMap()
                : storyScriptMapper.selectBatchIds(scriptIds).stream()
                .collect(Collectors.toMap(StoryScript::getScriptId, StoryScript::getTitle, (a, b) -> a));

        return totalByNode.entrySet().stream()
                .filter(e -> e.getValue() >= TOP_WRONG_MIN_SAMPLE)
                .map(e -> {
                    Long nid = e.getKey();
                    long sample = e.getValue();
                    long wrong = wrongByNode.getOrDefault(nid, 0L);
                    BigDecimal errRate = BigDecimal.valueOf(wrong).divide(BigDecimal.valueOf(sample), 4, RoundingMode.HALF_UP);
                    Long sid = scriptByNode.get(nid);
                    return TopWrongVO.builder()
                            .nodeId(nid)
                            .scriptId(sid)
                            .scriptTitle(titleMap.getOrDefault(sid, ""))
                            .errorRate(errRate)
                            .sampleSize(sample)
                            .build();
                })
                .sorted(Comparator.comparing(TopWrongVO::getErrorRate).reversed())
                .limit(safeLimit)
                .toList();
    }

    private List<NodeInteractionLog> loadNormalLogs(LocalDate from, LocalDate to) {
        LambdaQueryWrapper<NodeInteractionLog> wrapper = new LambdaQueryWrapper<NodeInteractionLog>()
                .eq(NodeInteractionLog::getSceneType, NORMAL_SCENE_TYPE);
        if (from != null) {
            wrapper.ge(NodeInteractionLog::getCreatedAt, from.atStartOfDay());
        }
        if (to != null) {
            wrapper.le(NodeInteractionLog::getCreatedAt, to.plusDays(1).atStartOfDay().minusNanos(1));
        }
        return interactionLogMapper.selectList(wrapper);
    }
}
