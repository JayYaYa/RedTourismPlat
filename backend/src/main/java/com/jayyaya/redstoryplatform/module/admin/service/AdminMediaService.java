package com.jayyaya.redstoryplatform.module.admin.service;

import com.aliyun.oss.OSS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.common.PageResult;
import com.jayyaya.redstoryplatform.config.OssConfig;
import com.jayyaya.redstoryplatform.module.story.entity.MediaAsset;
import com.jayyaya.redstoryplatform.module.story.entity.NodeMediaRel;
import com.jayyaya.redstoryplatform.module.story.mapper.MediaAssetMapper;
import com.jayyaya.redstoryplatform.module.story.mapper.NodeMediaRelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

/**
 * 后台多媒体素材管理服务（图片 JPG/PNG/WebP ≤ 2MB；音效 MP3 ≤ 5MB）。
 */
@Service
public class AdminMediaService {

    private static final long MAX_IMAGE_BYTES = 2L * 1024 * 1024;
    private static final long MAX_AUDIO_BYTES = 5L * 1024 * 1024;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> IMAGE_EXTS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> AUDIO_EXTS = Set.of("mp3");
    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");

    private final MediaAssetMapper mediaAssetMapper;
    private final NodeMediaRelMapper nodeMediaRelMapper;
    private final OssConfig ossConfig;

    @Autowired(required = false)
    private OSS ossClient;

    public AdminMediaService(MediaAssetMapper mediaAssetMapper,
                             NodeMediaRelMapper nodeMediaRelMapper,
                             OssConfig ossConfig) {
        this.mediaAssetMapper = mediaAssetMapper;
        this.nodeMediaRelMapper = nodeMediaRelMapper;
        this.ossConfig = ossConfig;
    }

    public PageResult<MediaAsset> listMedia(String type, String keyword, long page, long size) {
        long safePage = Math.max(1L, page);
        long safeSize = Math.min(Math.max(1L, size), MAX_PAGE_SIZE);

        LambdaQueryWrapper<MediaAsset> wrapper = new LambdaQueryWrapper<MediaAsset>()
                .orderByDesc(MediaAsset::getCreatedAt)
                .orderByDesc(MediaAsset::getAssetId);
        if (StringUtils.hasText(type)) {
            wrapper.eq(MediaAsset::getAssetType, type.trim().toUpperCase());
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(MediaAsset::getAssetName, keyword.trim());
        }

        Page<MediaAsset> pageResult = mediaAssetMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), safePage, safeSize);
    }

    @Transactional(rollbackFor = Exception.class)
    public MediaAsset upload(MultipartFile file, String assetName) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "上传文件不能为空");
        }
        String originalFilename = file.getOriginalFilename();
        String ext = extractExtension(originalFilename);

        String assetType;
        long maxBytes;
        if (IMAGE_EXTS.contains(ext)) {
            assetType = "IMAGE";
            maxBytes = MAX_IMAGE_BYTES;
        } else if (AUDIO_EXTS.contains(ext)) {
            assetType = "AUDIO";
            maxBytes = MAX_AUDIO_BYTES;
        } else {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "仅支持 JPG/PNG/WebP 图片或 MP3 音效");
        }

        if (file.getSize() > maxBytes) {
            throw new BusinessException(ErrorCode.PARAM_INVALID,
                    "IMAGE".equals(assetType) ? "图片大小不能超过 2MB" : "音效大小不能超过 5MB");
        }

        if (ossClient == null || !StringUtils.hasText(ossConfig.getBucket())) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "对象存储 OSS 尚未配置，暂无法上传素材");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "读取上传文件失败");
        }

        String fileHash = sha256Hex(bytes);
        String objectKey = "media/" + assetType.toLowerCase() + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + ext;
        ossClient.putObject(ossConfig.getBucket(), objectKey, new ByteArrayInputStream(bytes));

        String baseUrl = StringUtils.hasText(ossConfig.getDomain())
                ? ossConfig.getDomain().replaceAll("/+$", "")
                : "https://" + ossConfig.getBucket() + "." + ossConfig.getEndpoint();
        String ossUrl = baseUrl + "/" + objectKey;

        MediaAsset asset = new MediaAsset();
        asset.setAssetType(assetType);
        asset.setAssetName(StringUtils.hasText(assetName) ? assetName.trim() : originalFilename);
        asset.setOssUrl(ossUrl);
        asset.setFileHash(fileHash);
        asset.setMimeType(file.getContentType());
        asset.setFileFormat(ext.toUpperCase());
        asset.setFileSize((int) file.getSize());
        asset.setStatus(1);
        asset.setCreatedAt(LocalDateTime.now(SHANGHAI_ZONE));
        mediaAssetMapper.insert(asset);
        return asset;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long assetId) {
        MediaAsset asset = mediaAssetMapper.selectById(assetId);
        if (asset == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "素材不存在");
        }
        Long refCount = nodeMediaRelMapper.selectCount(
                new LambdaQueryWrapper<NodeMediaRel>().eq(NodeMediaRel::getAssetId, assetId)
        );
        if (refCount != null && refCount > 0) {
            throw new BusinessException(ErrorCode.MEDIA_IN_USE);
        }
        mediaAssetMapper.deleteById(assetId);
    }

    private String extractExtension(String filename) {
        if (!StringUtils.hasText(filename) || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).trim().toLowerCase();
    }

    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }
}
