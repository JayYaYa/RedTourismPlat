# 成员 C — 逻辑与物理设计项目指南

> **一句话看懂你的任务**：你负责把成员 B 画好的 E-R 图“翻译”成数据库里真正能建表的 **17 个关系模式**，判断每张表符合第几范式（**11 张 BCNF + 6 张 2NF**），然后确定 MySQL 字段、索引以及 Redis 缓存怎么存，并写出 `schema.sql` 完成建库。

---

## 一、需要了解的核心内容（大白话 + 关键词，可直接背诵）

1. **16 个实体怎么变成 17 张表（关系模式转换结果）**（见 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md) 与 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)）：
   - 16 个概念实体直接变成 16 张基础表；
   - 所有的 `1:1` 和 `1:N` 联系，把“1 那一端的主键”放进“N 那一端”当外键就行（不新增表）；
   - 只有 `script_node`（剧本节点）和 `media_asset`（素材）是 `M:N` 多对多联系，必须单独拆出一张关联表，这就是第 17 张表：**`node_media_rel`**。

2. **范式判定结果（核心必考：11 张 BCNF + 6 张 2NF）**（见 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md)）：
   - **11 张表达到 BCNF（巴斯-科德范式，结构最规范、无冗余）**：`growth_title_config`、`sys_audit_log`、`history_chapter`、`cultural_relic`、`story_script`、`script_node`、`node_option`、`node_answer_config`、`media_asset`、`node_media_rel`、`user_relic_collection`。
   - **6 张表故意保留反范式冗余，停留在 2NF（为了跑得快、版本不串台、防重复加分）**：`sys_user`、`user_script_checkpoint`、`user_wrong_book`、`user_script_record`、`spark_ledger`、`node_interaction_log`。

3. **物理设计：MySQL 和 Redis 各管什么？**（见 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)）：
   - **MySQL 8.0（稳妥存长期数据）**：存账号、剧本、进度断点、错题和积分流水。所有核心学习表都带 `(actor_type, actor_id)` 联合定位，防止游客雪花 ID 和正式用户 ID 撞号；`sys_user.phone` 建唯一索引 `uk_phone` 保证一个手机号只能绑一个号。
   - **Redis 8.0（高速处理热点数据）**：存周/总排行榜（`ZSet`）、接口限流和 `X-Request-Id` 幂等锁、JWT 令牌版本号吊销，以及每日星火上限热配置。

---

## 二、答辩高频追问与参考答案

- **问 1：哪些表没有达到 3NF/BCNF？为什么故意保留冗余？**
  - **答**：一共有 6 张表停留在 2NF，都是为了实际工程里的**查询速度、多版本隔离或防重复加分**特意留的反范式冗余：
    1. `sys_user` 多存了一个 `title_id`：本来靠 `total_spark` 就能算出称号（存在传递依赖 `user_id -> total_spark -> title_id`），但每次打开个人页和排行榜都现算太慢，直接存下来最快；
    2. `user_script_checkpoint`（断点表）和 `user_script_record`（成绩表）多存了 `script_version`：因为剧本可以更新版本，冗余版本号能直接校验是不是同一版，不用每次都去 `JOIN` 剧本表；
    3. `user_wrong_book`（错题本）多存了 `script_id`、`script_version`（以及历史题干/解析快照）：方便按剧本筛选错题，且老错题不会被新改的剧本覆盖；
    4. `spark_ledger`（星火流水）多存了 `biz_unique_key`：把主体和业务键拼成一列并建唯一索引 `uk_biz_key`，防止网络卡顿重复发积分；
    5. `node_interaction_log`（交互流水）多存了 `node_type`、`script_version`：让后台统计大屏直接单表汇总，不用多表关联。
  - **在图与表上怎么看**：打开 [ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio)（[在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio)）第 1 页中左下角的 6 张双轨学习表与左上角 `sys_user`（可看到冗余的 `title_id` 对应 `growth_title_config`）；对应的逐条范式判定与理由见 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md) 第 2、12、13、14、16、17 条。

- **问 2：为什么核心状态表和流水表都要用 `(actor_type, actor_id)` 联合字段，而不是只用 `user_id`？**
  - **答**：因为平台允许游客免登录试玩，游客用的是雪花算法生成的临时 ID，而注册用户也有自己的主键 ID，万一两套 ID 的数值刚好撞车就会查串数据。加上 `actor_type`（1=正式用户，2=游客）做联合字段和索引，就能彻底把两类人的数据隔离开。
  - **在图与表上怎么看**：在 [ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio) 第 4 页「04-双轨学习与星火流水域」中，所有双轨表都通过**虚线**连向 `sys_user` 并携带 `actor_type`、`actor_id` 属性；在物理建库脚本 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql) 中，这些表不建外键约束而改建 `(actor_type, actor_id)` 联合索引。

- **问 3：MySQL 和 Redis 在系统里怎么分工？为什么排行榜放 Redis？**
  - **答**：MySQL 管“账本和档案”，保证数据落盘不丢；Redis 管“高并发现场”，负责排行榜（`ZSet`）、防爆破计数、接口限流、`X-Request-Id` 幂等锁、JWT 版本号吊销和星火热配置。排行榜放 Redis `ZSet` 是因为它可以 `O(log N)` 毫秒级排序（甚至支持同分按先达标时间排前面），如果每次打开排行榜都去 MySQL 流水表里现场求和排序，数据库会被拖垮。
  - **对应文件定位**：[LeaderboardService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/archive/service/LeaderboardService.java) · [SparkRewardService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/SparkRewardService.java)。

---

## 三、相关文件直链

- [开发文档/数据库设计/关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md)
- [开发文档/数据库设计/schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)

---

## 四、全员通用答辩速记（应对随机抽查）

如果老师突然问到其他组员负责的部分，直接用下面这几句大白话兜底：
- **全局定位**：这是一个“互动剧情 + 闯关答题”红色党史学习平台，有手机 H5 学习端和电脑 PC 管理端，共 5 个时期、20 部剧本、15 件信物。
- **成员 A（DFD）**：0 层图看 3 类人（游客、学习者、管理员）与系统的边界；1 层图拆成 `P1~P9` 九个流程；全用单向箭头，带 `*` 号是为了防止连线交叉的重复副本。
- **成员 B（E-R 图）**：把业务抽象成 16 个核心实体分三大板块，用标准陈氏画法；概念图阶段不画外键，图里的虚线专门用来表示游客和注册用户共用同一套学习记录。
- **成员 D / E（开发与安全）**：题目答案绝不发给前端，进度断点先写 MySQL 再更新 Redis，关键写接口用 `X-Request-Id` 防连点重复提交；后台管理独立校验权限并记录审计日志。
