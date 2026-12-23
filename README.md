# 红色故事沉浸式答题闯关平台 — 项目介绍与小组分工

## 一、项目介绍

本平台是一个**“互动剧情 + 闯关答题”**的红色党史学习平台，包含**手机学习端**与**电脑管理端**：

- **手机学习端**：免登录试玩、剧情对话、场景找线索、多题型答题、错选推演分支、错题复盘、信物收集、星火排行榜及手札海报生成（共 5 个时期、20 部剧本、15 件信物）。
- **电脑管理端**：剧本节点可视化编排、发布前流程校验、批量导入题目、云端素材管理（72 张图）及运营数据看板。
- **技术栈**：后端 Java 21 + Spring Boot + MySQL + Redis；前端 Vue 3 + Tailwind CSS。

---

## 二、项目架构

本项目采用前后端分离的分层架构，通过 Nginx 统一接入并分发静态资源与后端 API，后端基于 Java 21 虚拟线程与 Spring Boot 3.x 构建，结合 MySQL、Redis 及阿里云云服务支撑双轨学习与后台编排业务：

```mermaid
flowchart TB
    Client["用户端<br/>H5 学习端  |  PC 管理端"]
    Nginx["Nginx 网关<br/>静态托管 & /api 反向代理"]

    subgraph Backend["Spring Boot 后端服务（Java 21）"]
        direction LR
        Security["安全与鉴权<br/>双轨认证 / 限流 / 审计"]
        Core["核心业务引擎<br/>剧本状态机 / 判分 / 档案 / 后台编排"]
    end

    subgraph Data["数据与云服务"]
        direction LR
        MySQL[("MySQL 8.0<br/>核心业务库")]
        Redis[("Redis 8.0<br/>缓存 / 排行榜 / 锁")]
        Aliyun["阿里云服务<br/>OSS 存储 / 短信 & 图形验证"]
    end

    Client -->|"HTTPS / HTTP"| Nginx
    Nginx --> Security --> Core
    Core --> MySQL
    Core --> Redis
    Core --> Aliyun
```

### 架构核心设计说明
- **统一入口与前后端分离**：手机学习端与电脑管理端的所有访问先经过 Nginx 网关，网页界面等静态资源由 Nginx 直接返回，涉及登录、答题、管理等业务请求则转发给后端服务处理。
- **双轨身份与安全防线**：系统支持“游客免登录试玩”和“账号/短信登录”两种模式，游客注册登录后可自动合并之前的学习记录；所有请求先经过安全层拦截校验，普通用户与管理员权限严格隔离，同时限制频繁刷接口，防止恶意攻击。
- **核心业务与防作弊**：剧情推进和答题判分全部在后端完成，题目答案不会提前发给前端；只有经过后端校验，才能按剧情路线推进或记录错题，避免抓包看答案或连点重复加分。
- **数据存储与云服务分工**：学习进度、剧本、信物等长期数据保存在 MySQL 数据库中；排行榜、防重复提交锁等需要快速响应的数据放在 Redis 缓存中；图片素材、短信验证码和滑块人机验证则直接交由阿里云服务处理。

---

## 三、安全核心代码

以下为核心安全与防作弊功能的简要说明及对应源码入口：

1. **权限控制与双轨身份识别**
   - 区分普通用户、免登录游客与管理员权限，管理端接口（`/api/admin/**`）仅允许管理员访问；前台同时兼容游客凭证与正式用户登录态。
   - 代码链接：[SecurityConfig.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/config/SecurityConfig.java) · [GuestTokenResolver.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/security/GuestTokenResolver.java)

2. **令牌防盗用与即时吊销**
   - 每次请求校验 JWT 令牌，登出、改密或重置密码后立即通过 Redis 版本号作废历史令牌；针对管理端额外校验浏览器 `User-Agent` 指纹，防止管理员令牌被异地/跨端重放盗用。
   - 代码链接：[JwtTokenProvider.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/security/JwtTokenProvider.java) · [JwtAuthFilter.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/security/JwtAuthFilter.java)

3. **账号防爆破与人机短信防刷**
   - 同一账号与 IP 连续输错密码 5 次自动锁定 15 分钟，且模糊提示防止枚举账号；发送短信验证码前强制通过阿里云图形滑块二次验签，并限制发送冷却时间与每日上限。
   - 代码链接：[AuthService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/auth/service/AuthService.java) · [CaptchaClientService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/auth/service/CaptchaClientService.java) · [SmsClientService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/auth/service/SmsClientService.java)

4. **接口限流与防重提交**
   - 基于 Redis 对登录、注册等敏感接口做频率限制，防止恶意刷接口；答题交卷等关键写操作强制校验请求唯一标识（`X-Request-Id`）加分布式幂等锁，避免双击或并发连点导致重复扣血或重复加分。
   - 代码链接：[RateLimitAspect.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/security/RateLimitAspect.java) · [IdempotentLock.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/common/IdempotentLock.java)

5. **注入防护与异常信息脱敏**
   - 全局过滤请求中的恶意脚本字符（XSS），并统一拦截系统异常，向前端隐藏数据库结构、SQL 报错和代码堆栈等敏感细节。
   - 代码链接：[XssFilter.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/common/XssFilter.java) · [GlobalExceptionHandler.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/common/GlobalExceptionHandler.java)

6. **闯关防作弊与后台操作审计**
   - 剧情与题目接口绝不提前下发正确答案和解析，答题耗时与进度流转全部以服务端为准，断点先写入数据库再更新缓存；管理员的所有增删改与上下架操作均异步记录审计日志以便追溯。
   - 代码链接：[PlayEngineService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/PlayEngineService.java) · [AuditLogAspect.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/admin/audit/AuditLogAspect.java)

7. **前端请求拦截与路由守卫**
   - 前端自动为请求挂载身份凭证与防重唯一标识，令牌过期时无感刷新；并在页面跳转前校验用户角色，拦截未授权访问后台页面的行为。
   - 代码链接：[request.js](https://github.com/JayYaYa/RedTourismPlat/blob/main/frontend/src/api/request.js) · [index.js](https://github.com/JayYaYa/RedTourismPlat/blob/main/frontend/src/router/index.js)

---

## 四、小组分工（5 人）

| 成员 | 负责环节 | 核心工作 |
| :--- | :--- | :--- |
| **成员 A** | 数据流分析（DFD） | 梳理系统业务边界与数据流向，绘制 0 层与 1 层数据流图（DFD）及说明文档。 |
| **成员 B** | 概念设计（E-R 图） | 抽象 16 个核心实体、固有属性与联系，绘制标准陈氏 E-R 总图及分域详图。 |
| **成员 C** | 逻辑与物理设计 | 推导 17 个关系模式并完成范式判定；设计表结构与索引，编写 `schema.sql` 并完成 MySQL 建库。 |
| **成员 D** | 数据初始化与前后端 | 完成内容导入、接口文档设计、前后端开发及单元测试，并根据测试反馈修复安全问题。 |
| **成员 E** | 项目部署与渗透测试 | 负责将做好的项目部署上线，开展渗透测试排查安全问题并反馈给成员 D 改进。 |

---

## 五、项目实施

### 1. 成员 A — 数据流分析（DFD）
- **具体任务**：
  1. 梳理谁会使用系统（游客、注册学习者、管理员），以及他们各自向系统输入什么数据、系统返回什么结果；
  2. 把系统内部的核心业务流程（如登录、闯关判分、错题复盘、后台管理）和数据存放位置画成“顶层”和“一层”两张数据流图；
  3. 编写配套的图解说明，方便大家快速看懂数据是怎么在系统里流转的。
- **相关文件地址**：
  - [开发文档/数据库设计/数据流图.drawio](开发文档/数据库设计/数据流图.drawio)（[在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2F%E6%95%B0%E6%8D%AE%E6%B5%81%E5%9B%BE.drawio)）
  - [开发文档/数据库设计/数据流图图解指南.md](开发文档/数据库设计/数据流图图解指南.md)

### 2. 成员 B — 概念设计（E-R 图）
- **具体任务**：
  1. 从业务里抽象出 16 个核心数据对象（如用户、剧本、题目节点、信物、错题本等），梳理每个对象有哪些基本属性；
  2. 理清对象之间的联系（比如一个时期包含多部剧本、一个节点对应多份素材），并用虚线标出“游客”与“注册用户”共用的学习记录；
  3. 画出完整的全库 E-R 总图和 3 张分模块详图，并编写图解指南。
- **相关文件地址**：
  - [开发文档/数据库设计/ER图.drawio](开发文档/数据库设计/ER图.drawio)（[在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio)）
  - [开发文档/数据库设计/ER图图解指南.md](开发文档/数据库设计/ER图图解指南.md)

### 3. 成员 C — 逻辑与物理设计
- **具体任务**：
  1. 把 E-R 图转换成 17 张关系表结构，标清每张表的主键和外键，并检查是否符合数据库范式要求（11 张表满足 BCNF，6 张表为提升查询速度保留少量冗余）；
  2. 确定 MySQL 里每个字段的具体类型、长度和加速查询的索引，并设计好 Redis 缓存（如排行榜、防重提交锁）的存放格式；
  3. 编写建库和初始化脚本，并在本地 MySQL 中实际建好 `redstoriesdata` 数据库和 17 张表。
- **相关文件地址**：
  - [开发文档/数据库设计/关系模式设计文档.md](开发文档/数据库设计/关系模式设计文档.md)
  - [开发文档/数据库设计/schema.sql](开发文档/数据库设计/schema.sql)
  - MySQL `redstoriesdata` 数据库（完成表结构创建）

### 4. 成员 D — 数据初始化与前后端开发
- **具体任务**：
  1. 往建好的数据库里录入基础内容（管理员账号、5 个历史时期、15 件信物、20 部剧本和 153 个剧情节点）；
  2. 定好前后端之间的数据交互规范（每个接口怎么传参、返回什么字段、报错怎么提示）；
  3. 编写后端程序，实现游客免登录试玩、手机短信和图形滑块登录、游客数据合并、闯关判分、错题重做、排行榜以及后台流程校验；
  4. 编写手机端和管理端网页，实现场景点击找线索、生成“星火手札”海报、后台拖拉编排剧本以及云端图片绑定；
  5. 编写 41 个后端单元测试并完成前端打包检查，根据成员 E 的安全测试反馈持续改进修复安全问题。
- **相关文件地址**：
  - [开发文档/api接口文档.md](开发文档/api接口文档.md)
  - [backend/](backend/)（后端工程源码与单元测试，核心入口 [backend/pom.xml](backend/pom.xml)）
  - [frontend/](frontend/)（前端工程源码，含 [src/views/h5/](frontend/src/views/h5/) 与 [src/views/admin/](frontend/src/views/admin/)）

### 5. 成员 E — 项目部署与渗透测试
- **具体任务**：
  1. 负责把做好的前后端项目部署运行起来（配好生产环境变量和域名代理），确保手机端和管理端都能正常访问；
  2. 项目部署后模拟真实攻击开展渗透测试，重点排查“能否抓包提前看到题目答案、普通用户能否越权调用管理后台接口、并发连点会不会重复加分、是否存在脚本注入（XSS）或令牌盗用风险”等安全问题；
  3. 整理排查出的安全漏洞与复现步骤，反馈给成员 D 进行代码改进和加固。
- **相关文件地址**：
  - [deploy/](deploy/)（部署配置目录）
