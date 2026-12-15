package com.jayyaya.redstoryplatform.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import lombok.Data;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云 OSS 配置（通过环境变量注入凭证，未配置时不强制初始化客户端）。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "app.oss")
public class OssConfig {

    private String endpoint;
    private String bucket;
    private String accessKeyId;
    private String accessKeySecret;
    private String domain;

    @Bean(destroyMethod = "shutdown")
    @ConditionalOnExpression("!'${app.oss.endpoint:}'.isEmpty() && !'${app.oss.access-key-id:}'.isEmpty()")
    public OSS ossClient() {
        return new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
    }
}
