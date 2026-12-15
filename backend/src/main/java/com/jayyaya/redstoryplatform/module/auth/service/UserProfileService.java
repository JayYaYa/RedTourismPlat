package com.jayyaya.redstoryplatform.module.auth.service;

import com.aliyun.oss.OSS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.config.OssConfig;
import com.jayyaya.redstoryplatform.module.archive.entity.CulturalRelic;
import com.jayyaya.redstoryplatform.module.archive.entity.UserRelicCollection;
import com.jayyaya.redstoryplatform.module.archive.entity.UserScriptRecord;
import com.jayyaya.redstoryplatform.module.archive.mapper.CulturalRelicMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserRelicCollectionMapper;
import com.jayyaya.redstoryplatform.module.archive.mapper.UserScriptRecordMapper;
import com.jayyaya.redstoryplatform.module.auth.dto.UpdateProfileRequest;
import com.jayyaya.redstoryplatform.module.auth.entity.GrowthTitleConfig;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.GrowthTitleConfigMapper;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.auth.vo.UserProfileVO;
import com.jayyaya.redstoryplatform.module.story.entity.NodeInteractionLog;
import com.jayyaya.redstoryplatform.module.story.entity.StoryScript;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeInteractionLogMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.StoryScriptMapper;
import com.jayyaya.redstoryplatform.security.ActorType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 个人档案与成长统计服务。
 */
@Service
public class UserProfileService {

    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");
    private static final long MAX_AVATAR_BYTES = 2 * 1024 * 1024L;
    private static final Set<String> ALLOWED_AVATAR_EXTS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_AVATAR_MIMES = Set.of("image/jpeg", "image/png", "image/webp");

    private final SysUserMapper sysUserMapper;
    private final GrowthTitleConfigMapper titleConfigMapper;
    private final StoryScriptMapper storyScriptMapper;
    private final UserScriptRecordMapper scriptRecordMapper;
    private final NodeInteractionLogMapper interactionLogMapper;
    private final UserRelicCollectionMapper relicCollectionMapper;
    private final CulturalRelicMapper culturalRelicMapper;
    private final OssConfig ossConfig;

    @Autowired(required = false)
    private OSS ossClient;

    public UserProfileService(SysUserMapper sysUserMapper,
                              GrowthTitleConfigMapper titleConfigMapper,
                              StoryScriptMapper storyScriptMapper,
                              UserScriptRecordMapper scriptRecordMapper,
                              NodeInteractionLogMapper interactionLogMapper,
                              UserRelicCollectionMapper relicCollectionMapper,
                              CulturalRelicMapper culturalRelicMapper,
                              OssConfig ossConfig) {
        this.sysUserMapper = sysUserMapper;
        this.titleConfigMapper = titleConfigMapper;
        this.storyScriptMapper = storyScriptMapper;
        this.scriptRecordMapper = scriptRecordMapper;
        this.interactionLogMapper = interactionLogMapper;
        this.relicCollectionMapper = relicCollectionMapper;
        this.culturalRelicMapper = culturalRelicMapper;
        this.ossConfig = ossConfig;
    }

    public UserProfileVO getProfile(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return buildProfile(user);
    }

    public UserProfileVO buildProfile(SysUser user) {
        List<GrowthTitleConfig> titles = titleConfigMapper.selectList(
                new LambdaQueryWrapper<GrowthTitleConfig>()
                        .eq(GrowthTitleConfig::getStatus, 1)
                        .orderByAsc(GrowthTitleConfig::getMinSpark)
        );

        GrowthTitleConfig currentTitle = titles.stream()
                .filter(t -> t.getTitleId().equals(user.getTitleId()))
                .findFirst()
                .orElseGet(() -> matchTitleBySpark(titles, user.getTotalSpark()));

        GrowthTitleConfig nextTitle = titles.stream()
                .filter(t -> t.getMinSpark() > user.getTotalSpark())
                .findFirst()
                .orElse(null);

        // 当前已上架且为当前版本的剧本集合
        List<StoryScript> publishedScripts = storyScriptMapper.selectList(
                new LambdaQueryWrapper<StoryScript>()
                        .eq(StoryScript::getIsCurrent, 1)
                        .eq(StoryScript::getStatus, 1)
                        .select(StoryScript::getScriptId)
        );
        Set<Long> publishedScriptIds = publishedScripts.stream()
                .map(StoryScript::getScriptId)
                .collect(Collectors.toSet());

        double clearRate = 0.0;
        if (!publishedScriptIds.isEmpty()) {
            long clearedCount = scriptRecordMapper.selectList(
                            new LambdaQueryWrapper<UserScriptRecord>()
                                    .eq(UserScriptRecord::getActorType, ActorType.USER.getCode())
                                    .eq(UserScriptRecord::getActorId, user.getUserId())
                                    .in(UserScriptRecord::getScriptId, publishedScriptIds)
                                    .gt(UserScriptRecord::getClearCount, 0)
                                    .select(UserScriptRecord::getScriptId)
                    ).stream()
                    .map(UserScriptRecord::getScriptId)
                    .distinct()
                    .count();
            clearRate = (double) clearedCount / publishedScriptIds.size();
        }

        // 首次准确率（仅 scene_type = 1）
        List<NodeInteractionLog> firstAttempts = interactionLogMapper.selectList(
                new LambdaQueryWrapper<NodeInteractionLog>()
                        .eq(NodeInteractionLog::getActorType, ActorType.USER.getCode())
                        .eq(NodeInteractionLog::getActorId, user.getUserId())
                        .eq(NodeInteractionLog::getSceneType, 1)
                        .eq(NodeInteractionLog::getIsFirstAttempt, 1)
                        .isNotNull(NodeInteractionLog::getIsCorrect)
                        .select(NodeInteractionLog::getIsCorrect)
        );
        double firstTryAccuracy = 0.0;
        if (!firstAttempts.isEmpty()) {
            long correctCount = firstAttempts.stream()
                    .filter(l -> Integer.valueOf(1).equals(l.getIsCorrect()))
                    .count();
            firstTryAccuracy = (double) correctCount / firstAttempts.size();
        }

        // 到达 ENDING 的总次数（仅 scene_type = 1）
        Long totalPlays = interactionLogMapper.selectCount(
                new LambdaQueryWrapper<NodeInteractionLog>()
                        .eq(NodeInteractionLog::getActorType, ActorType.USER.getCode())
                        .eq(NodeInteractionLog::getActorId, user.getUserId())
                        .eq(NodeInteractionLog::getSceneType, 1)
                        .eq(NodeInteractionLog::getNodeType, "ENDING")
        );

        // 连续学习天数（Asia/Shanghai）
        int streakDays = calculateStreakDays(user.getUserId());

        // 已解锁信物数与启用信物总数
        Long unlockedRelicCount = relicCollectionMapper.selectCount(
                new LambdaQueryWrapper<UserRelicCollection>()
                        .eq(UserRelicCollection::getActorType, ActorType.USER.getCode())
                        .eq(UserRelicCollection::getActorId, user.getUserId())
        );
        Long relicTotal = culturalRelicMapper.selectCount(
                new LambdaQueryWrapper<CulturalRelic>()
                        .eq(CulturalRelic::getIsEnabled, 1)
        );

        return UserProfileVO.builder()
                .userId(user.getUserId())
                .username(user.getUsername())
                .phone(SmsClientService.maskPhone(user.getPhone()))
                .nickname(user.getNickname())
                .avatarUrl(user.getAvatarUrl())
                .signature(user.getSignature())
                .role(user.getRole())
                .title(currentTitle == null ? null : new UserProfileVO.TitleVO(currentTitle.getTitleId(), currentTitle.getTitleName()))
                .nextTitle(nextTitle == null ? null : new UserProfileVO.NextTitleVO(nextTitle.getTitleId(), nextTitle.getTitleName(), nextTitle.getMinSpark()))
                .totalSpark(user.getTotalSpark())
                .clearRate(clearRate)
                .firstTryAccuracy(firstTryAccuracy)
                .totalPlays(totalPlays == null ? 0L : totalPlays)
                .streakDays(streakDays)
                .unlockedRelicCount(unlockedRelicCount == null ? 0L : unlockedRelicCount)
                .relicTotal(relicTotal == null ? 0L : relicTotal)
                .build();
    }

    public UserProfileVO updateProfile(Long userId, UpdateProfileRequest req) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (StringUtils.hasText(req.getNickname())) {
            user.setNickname(HtmlUtils.htmlEscape(req.getNickname().trim()));
        }
        if (req.getSignature() != null) {
            user.setSignature(HtmlUtils.htmlEscape(req.getSignature().trim()));
        }
        sysUserMapper.updateById(user);
        return buildProfile(user);
    }

    public String updateAvatar(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_AVATAR_BYTES) {
            throw new BusinessException(ErrorCode.AVATAR_INVALID);
        }
        String originalName = file.getOriginalFilename();
        String ext = extractExtension(originalName);
        String contentType = file.getContentType();
        if (!ALLOWED_AVATAR_EXTS.contains(ext) || contentType == null || !ALLOWED_AVATAR_MIMES.contains(contentType.toLowerCase())) {
            throw new BusinessException(ErrorCode.AVATAR_INVALID);
        }
        if (ossClient == null || !StringUtils.hasText(ossConfig.getBucket())) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "对象存储 OSS 尚未配置，暂无法上传头像");
        }

        String objectKey = "avatars/" + userId + "/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            ossClient.putObject(ossConfig.getBucket(), objectKey, file.getInputStream());
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "头像上传失败");
        }

        String baseUrl = StringUtils.hasText(ossConfig.getDomain())
                ? ossConfig.getDomain().replaceAll("/+$", "")
                : "https://" + ossConfig.getBucket() + "." + ossConfig.getEndpoint();
        String avatarUrl = baseUrl + "/" + objectKey;

        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setAvatarUrl(avatarUrl);
        sysUserMapper.updateById(update);
        return avatarUrl;
    }

    public void recalculateTitle(SysUser user) {
        List<GrowthTitleConfig> titles = titleConfigMapper.selectList(
                new LambdaQueryWrapper<GrowthTitleConfig>()
                        .eq(GrowthTitleConfig::getStatus, 1)
                        .orderByAsc(GrowthTitleConfig::getMinSpark)
        );
        GrowthTitleConfig matched = matchTitleBySpark(titles, user.getTotalSpark());
        if (matched != null && !matched.getTitleId().equals(user.getTitleId())) {
            user.setTitleId(matched.getTitleId());
            SysUser update = new SysUser();
            update.setUserId(user.getUserId());
            update.setTitleId(matched.getTitleId());
            sysUserMapper.updateById(update);
        }
    }

    private GrowthTitleConfig matchTitleBySpark(List<GrowthTitleConfig> titles, int totalSpark) {
        return titles.stream()
                .filter(t -> t.getMinSpark() <= totalSpark)
                .max(Comparator.comparingInt(GrowthTitleConfig::getMinSpark))
                .orElse(titles.isEmpty() ? null : titles.get(0));
    }

    private int calculateStreakDays(Long userId) {
        List<NodeInteractionLog> logs = interactionLogMapper.selectList(
                new LambdaQueryWrapper<NodeInteractionLog>()
                        .eq(NodeInteractionLog::getActorType, ActorType.USER.getCode())
                        .eq(NodeInteractionLog::getActorId, userId)
                        .eq(NodeInteractionLog::getSceneType, 1)
                        .select(NodeInteractionLog::getCreatedAt)
        );
        if (logs.isEmpty()) {
            return 0;
        }
        Set<LocalDate> activeDates = logs.stream()
                .map(l -> l.getCreatedAt().atZone(SHANGHAI_ZONE).toLocalDate())
                .collect(Collectors.toSet());

        LocalDate today = LocalDate.now(SHANGHAI_ZONE);
        LocalDate cursor = activeDates.contains(today) ? today : today.minusDays(1);
        if (!activeDates.contains(cursor)) {
            return 0;
        }
        int streak = 0;
        while (activeDates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private String extractExtension(String filename) {
        if (!StringUtils.hasText(filename) || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }
}
