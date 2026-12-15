package com.jayyaya.redstoryplatform.module.story.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.jayyaya.redstoryplatform.module.archive.entity.SparkLedger;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.jayyaya.redstoryplatform.module.archive.mapper.SparkLedgerMapper;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.auth.service.UserProfileService;
import com.jayyaya.redstoryplatform.module.story.vo.AnswerResultVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.ActorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SparkRewardServiceTest {

    @Mock
    private SparkLedgerMapper sparkLedgerMapper;
    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private UserProfileService userProfileService;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ZSetOperations<String, String> zSetOps;
    @Mock
    private HashOperations<String, Object, Object> hashOps;

    private SparkRewardService sparkRewardService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), SparkLedger.class);
        lenient().when(stringRedisTemplate.opsForZSet()).thenReturn(zSetOps);
        lenient().when(stringRedisTemplate.opsForHash()).thenReturn(hashOps);
        sparkRewardService = new SparkRewardService(
                sparkLedgerMapper,
                sysUserMapper,
                userProfileService,
                stringRedisTemplate
        );
    }

    @Test
    void shouldEnforceDailyCapOf200() {
        ActorContext userActor = new ActorContext(ActorType.USER, 10001L, "learner01", "ROLE_USER");

        SparkLedger prev = new SparkLedger();
        prev.setDeltaSpark(195);
        when(sparkLedgerMapper.selectCount(any())).thenReturn(0L);
        when(sparkLedgerMapper.selectList(any())).thenReturn(List.of(prev));

        SysUser user = new SysUser();
        user.setUserId(10001L);
        user.setTotalSpark(195);
        when(sysUserMapper.selectById(10001L)).thenReturn(user);

        AnswerResultVO.StarChangeVO result = sparkRewardService.awardSpark(
                userActor, "FIRST_ANSWER", "3103", 10, 3001L, 3103L
        );

        assertEquals(5, result.getDelta());
        assertEquals(200, result.getTodayTotal());
        assertTrue(result.getCapReached());
        verify(sparkLedgerMapper).insert(any(SparkLedger.class));
    }

    @Test
    void shouldUseConfiguredDailyCapAndFirstAnswerSpark() {
        when(hashOps.get(SparkRewardService.SPARK_CONFIG_KEY, "dailySparkCap")).thenReturn("300");
        when(hashOps.get(SparkRewardService.SPARK_CONFIG_KEY, "firstAnswerSpark")).thenReturn("15");

        assertEquals(300, sparkRewardService.getDailySparkCap());
        assertEquals(15, sparkRewardService.getFirstAnswerSpark());

        sparkRewardService.updateSparkConfig(250, 12);
        verify(hashOps).put(SparkRewardService.SPARK_CONFIG_KEY, "dailySparkCap", "250");
        verify(hashOps).put(SparkRewardService.SPARK_CONFIG_KEY, "firstAnswerSpark", "12");
    }
}
