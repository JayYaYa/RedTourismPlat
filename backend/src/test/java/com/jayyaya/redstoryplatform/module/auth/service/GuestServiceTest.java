package com.jayyaya.redstoryplatform.module.auth.service;

import com.jayyaya.redstoryplatform.module.archive.mapper.SparkLedgerMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserRelicCollectionMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserScriptRecordMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserWrongBookMapper;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.auth.vo.GuestMergeVO;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.UserScriptCheckpointMapper;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GuestServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private TransactionTemplate transactionTemplate;
    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private UserProfileService userProfileService;
    @Mock
    private UserScriptCheckpointMapper checkpointMapper;
    @Mock
    private UserScriptRecordMapper scriptRecordMapper;
    @Mock
    private UserWrongBookMapper wrongBookMapper;
    @Mock
    private UserRelicCollectionMapper relicCollectionMapper;
    @Mock
    private NodeInteractionLogMapper interactionLogMapper;
    @Mock
    private SparkLedgerMapper sparkLedgerMapper;

    private GuestService guestService;

    @BeforeEach
    void setUp() {
        GuestTokenResolver resolver = new GuestTokenResolver(stringRedisTemplate);
        guestService = new GuestService(
                resolver,
                stringRedisTemplate,
                transactionTemplate,
                sysUserMapper,
                userProfileService,
                checkpointMapper,
                scriptRecordMapper,
                wrongBookMapper,
                relicCollectionMapper,
                interactionLogMapper,
                sparkLedgerMapper
        );
    }

    @Test
    void shouldStripActorPrefixForSparkDeduplication() {
        assertEquals("FIRST_ANSWER:3103", GuestService.stripActorPrefix("2:900001:FIRST_ANSWER:3103"));
        assertEquals("FIRST_CLEAR:3001", GuestService.stripActorPrefix("1:10001:FIRST_CLEAR:3001"));
        assertEquals("PERFECT_CLEAR:3001", GuestService.stripActorPrefix("2:900001:PERFECT_CLEAR:3001"));
    }

    @Test
    void shouldReturnAlreadyMergedWhenGuestTokenIsArchived() {
        String guestToken = "550e8400-e29b-41d4-a716-446655440000";
        when(stringRedisTemplate.hasKey(GuestTokenResolver.GUEST_ARCHIVED_KEY_PREFIX + guestToken)).thenReturn(true);

        GuestMergeVO vo = guestService.mergeGuestAssets(10001L, guestToken);
        assertTrue(vo.isMerged());
        assertTrue(vo.isAlreadyMerged());
        assertEquals(0, vo.getSparkTransferred());
        verifyNoInteractions(transactionTemplate);
    }
}
