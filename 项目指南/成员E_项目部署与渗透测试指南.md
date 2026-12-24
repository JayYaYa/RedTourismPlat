# 成员 E — 项目部署与渗透测试项目指南

> **一句话看懂你的任务**：你负责把做好的前后端和数据库用容器跑起来部署上线，然后站在黑客的角度去“找茬”（渗透测试），把安全隐患测出来并推动加固。

---

## 一、需要了解的核心内容（大白话 + 关键词，可直接背诵）

1. **项目是怎么打包跑起来的（容器化部署结构）**（见 [docker-compose.yml](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/docker-compose.yml) 与 [nginx.conf](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/nginx.conf)）：
   - 用 `Docker Compose` 一键拉起 4 个容器：**MySQL 8.0**（存数据）、**Redis 8.0**（做缓存和锁）、**Spring Boot 后端（Java 21）**（跑业务）和 **Nginx 1.27 网关**（当总门卫）；
   - Nginx 负责把前端网页和图片直接发给用户浏览器（支持 SPA 刷新不 404），遇到 `/api/` 开头的接口请求就转发给后端 `8080` 端口。

2. **渗透测试重点查了哪些安全漏洞（以及怎么防住的）**（对应 [README.md 第四节「安全核心代码」](https://github.com/JayYaYa/RedTourismPlat/blob/main/README.md#%E5%9B%9B%E5%AE%89%E5%85%A8%E6%A0%B8%E5%BF%83%E4%BB%A3%E7%A0%81)）：
   - **怕抓包偷看答案**：后端拉取题目接口严格做到“答案零下发”，解析和正确答案只在交卷判分后返回；
   - **怕普通用户越权进管理后台**：`/api/admin/**` 接口强制校验 `ROLE_ADMIN` 角色，且管理端令牌绑定浏览器 `User-Agent` 指纹，防止令牌被盗后异地重放；
   - **怕并发连点重复加分**：答题交卷等写接口强制要求请求头带 `X-Request-Id`，后台用 Redis 分布式幂等锁拦截重复请求；
   - **怕脚本注入和报错泄密**：全局 `XssFilter` 过滤恶意脚本输入，`GlobalExceptionHandler` 统一兜底异常，不把 SQL 语句或代码堆栈暴露给前端；
   - **怕暴力破解密码和令牌泄露**：密码连错 5 次锁定 15 分钟，登出/改密/重置密码时通过 Redis 版本号立即吊销旧 JWT 令牌。

---

## 二、相关文件直链

- [deploy/](https://github.com/JayYaYa/RedTourismPlat/tree/main/deploy)（部署配置总目录）
- [deploy/docker-compose.yml](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/docker-compose.yml)
- [deploy/nginx.conf](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/nginx.conf)
- [deploy/README.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/README.md)

---

## 三、全员通用答辩速记（应对随机抽查）

> 若老师随机抽查并问到数据库设计部分或整个项目设计过程，请直接查看：[全员通用答辩速记（完整数据库设计过程）](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E9%A1%B9%E7%9B%AE%E6%8C%87%E5%8D%97/%E5%85%A8%E5%91%98%E9%80%9A%E7%94%A8%E7%AD%94%E8%BE%A9%E9%80%9F%E8%AE%B0.md)
