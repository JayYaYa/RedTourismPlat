package com.jayyaya.redstoryplatform.module.archive.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.jayyaya.redstoryplatform.module.archive.vo.LeaderboardVO;
import com.jayyaya.redstoryplatform.module.auth.entity.GrowthTitleConfig;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.GrowthTitleConfigMapper;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.ActorType;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.DefaultTypedTuple;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaderboardServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ZSetOperations<String, String> zSetOps;
    @Mock
    private HashOperations<String, Object, Object> hashOps;
    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private GrowthTitleConfigMapper titleConfigMapper;

    private LeaderboardService leaderboardService;

    @BeforeEach
    void setUp() {
        MybatisConfiguration cfg = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), SysUser.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(cfg, ""), GrowthTitleConfig.class);
        when(stringRedisTemplate.opsForZSet()).thenReturn(zSetOps);
        when(stringRedisTemplate.opsForHash()).thenReturn(hashOps);
        leaderboardService = new LeaderboardService(stringRedisTemplate, sysUserMapper, titleConfigMapper);
    }

    @Test
    void shouldSortTieScoresByEarlierReachedAt() {
        ActorContext self = new ActorContext(ActorType.USER, 10002L, "u2", "ROLE_USER");

        Set<ZSetOperations.TypedTuple<String>> tuples = new LinkedHashSet<>();
        tuples.add(new DefaultTypedTuple<>("10001", 100.0));
        tuples.add(new DefaultTypedTuple<>("10002", 100.0));
        tuples.add(new DefaultTypedTuple<>("10003", 120.0));
        when(zSetOps.reverseRangeWithScores(anyString(), eq(0L), eq(-1L))).thenReturn(tuples);

        // 10002 比 10001 更早达到 100 分
        when(hashOps.entries(anyString())).thenReturn(Map.of(
                "10003", "1700000000000",
                "10002", "1700000001000",
                "10001", "1700000005000"
        ));

        SysUser u1 = new SysUser();
        u1.setUserId(10001L);
        u1.setNickname("学员一");
        u1.setTitleId(1);
        SysUser u2 = new SysUser();
        u2.setUserId(10002L);
        u2.setNickname("学员二");
        u2.setTitleId(1);
        SysUser u3 = new SysUser();
        u3.setUserId(10003L);
        u3.setNickname("学员三");
        u3.setTitleId(2);
        when(sysUserMapper.selectBatchIds(any())).thenReturn(List.of(u1, u2, u3));

        GrowthTitleConfig t1 = new GrowthTitleConfig();
        t1.setTitleId(1);
        t1.setTitleName("星火学徒");
        GrowthTitleConfig t2 = new GrowthTitleConfig();
        t2.setTitleId(2);
        t2.setTitleName("红色交通员");
        when(titleConfigMapper.selectList(any())).thenReturn(List.of(t1, t2));

        LeaderboardVO vo = leaderboardService.getLeaderboard(self, "week", 50);

        assertEquals(3, vo.getItems().size());
        assertEquals(10003L, vo.getItems().get(0).getUserId());
        assertEquals(10002L, vo.getItems().get(1).getUserId());
        assertEquals(10001L, vo.getItems().get(2).getUserId());
        assertEquals(2, vo.getSelf().getRank());
        assertEquals(20, vo.getSelf().getGapToPrevious());
    }
}
