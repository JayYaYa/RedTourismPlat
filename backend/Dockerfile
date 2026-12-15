# 基于 Eclipse Temurin JDK 21 JRE (Ubuntu 24.04 Noble) 的轻量运行镜像
FROM eclipse-temurin:21-jre-noble

# 设置时区为 Asia/Shanghai（与系统自然日/自然周统计规则保持一致）
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

# 安装 tzdata 与 curl（用于容器健康检查），并清理缓存减小镜像体积
RUN apt-get update && \
    apt-get install -y --no-install-recommends tzdata curl && \
    ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && \
    echo $TZ > /etc/timezone && \
    rm -rf /var/lib/apt/lists/*

# 创建非 root 运行用户，提升容器安全性
RUN groupadd -r appgroup && useradd -r -g appgroup appuser

WORKDIR /app

# 复制已打包的 Spring Boot 可执行 Jar
COPY target/red-story-platform-0.0.1-SNAPSHOT.jar /app/app.jar

RUN chown -R appuser:appgroup /app
USER appuser

EXPOSE 8080

# 健康检查：探测后端 /api/health 接口
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD curl -fsS http://localhost:8080/api/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
