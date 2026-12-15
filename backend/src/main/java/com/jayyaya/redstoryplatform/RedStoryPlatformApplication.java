package com.jayyaya.redstoryplatform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 红色故事沉浸式答题闯关平台后端启动类。
 */
@EnableAsync
@EnableScheduling
@SpringBootApplication
public class RedStoryPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(RedStoryPlatformApplication.class, args);
    }
}
