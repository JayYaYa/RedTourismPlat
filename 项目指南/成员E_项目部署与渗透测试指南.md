# 成员 E — 项目部署与渗透测试项目指南

> **角色定位**：负责项目容器化部署上线、生产环境代理配置，并模拟真实攻击开展渗透测试以排查安全漏洞。

---

## 一、需要了解的核心内容（可直接按此作答）

1. **容器化部署结构**（见 [docker-compose.yml](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/docker-compose.yml) 与 [nginx.conf](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/nginx.conf)）：
   - 基于 `Docker Compose` 统一编排 **MySQL 8.0**、**Redis 8.0**、**Spring Boot 后端（Java 21）** 与 **Nginx 1.27 网关**；
   - Nginx 负责托管前端静态资源（`/`、`/assets/`、`/sdk/`）与 SPA 路由兜底，并将 `/api/` 请求反向代理至后端 `8080` 端口。

2. **安全排查重点与防护落地**（对应 [README.md 第四节「安全核心代码」](https://github.com/JayYaYa/RedTourismPlat/blob/main/README.md#%E5%9B%9B%E5%AE%89%E5%85%A8%E6%A0%B8%E5%BF%83%E4%BB%A3%E7%A0%81)）：
   - **抓包看答案**：后端节点拉取接口零下发答案与解析；
   - **越权访问后台**：`/api/admin/**` 强制校验 `ROLE_ADMIN`，并校验管理员 `User-Agent` 指纹；
   - **并发连点重复加分**：答题交卷强制校验 `X-Request-Id` 配合 Redis 分布式幂等锁；
   - **XSS 注入与异常泄露**：全局 `XssFilter` 过滤恶意脚本，`GlobalExceptionHandler` 统一屏蔽底层 SQL/堆栈细节；
   - **防爆破与即时吊销**：连续 5 次密码错误锁定 15 分钟，改密/登出通过 Redis 版本号立即作废历史 JWT。

---

## 二、相关文件直链

- [deploy/](https://github.com/JayYaYa/RedTourismPlat/tree/main/deploy)（部署配置总目录）
- [deploy/docker-compose.yml](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/docker-compose.yml)
- [deploy/nginx.conf](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/nginx.conf)
- [deploy/README.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/deploy/README.md)

---

## 三、全员通用答辩速记（应对随机抽查）

若被老师追问到数据库设计环节，可先按以下核心结论作答：
- **全局定位**：本项目是“互动剧情 + 闯关答题”红色学习平台，包含 H5 学习端与 PC 管理端，共 5 个时期、20 部剧本、15 件信物。
- **成员 A（DFD）**：0 层图看 3 类外部实体与系统边界，1 层图拆成 `P1~P9` 九个流程；全用单向箭头，带 `*` 号是为了避免交叉的重复副本。
- **成员 B（E-R 图）**：共 16 个核心实体分三大业务域，采用标准陈氏画法；概念层不画外键，虚线用来表示游客与注册用户共用的双轨学习记录。
- **成员 C（关系模式与物理库）**：共推导 17 张表，11 张满足 BCNF，6 张为减少 `JOIN`、实现版本隔离或幂等防重刻意保留冗余停留在 2NF；核心业务表均带 `actor_type + actor_id` 区分游客与正式用户。
