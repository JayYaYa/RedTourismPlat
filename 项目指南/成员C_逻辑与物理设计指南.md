# 成员 C — 逻辑与物理设计项目指南

> **一句话看懂你的任务**：你负责把成员 B 画好的 E-R 图“翻译”成数据库里真正能建表的 **17 个关系模式**，判断每张表符合第几范式（**11 张 BCNF + 6 张 2NF**），然后确定 MySQL 字段、索引以及 Redis 缓存怎么存，并写出 `schema.sql` 完成建库。

---

## 一、需要了解的核心内容（大白话 + 关键词，可直接背诵）

1. **16 个实体怎么变成 17 张表（关系模式转换结果）**（对照 [ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio) · [在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio) 第 1 页，及 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md) / [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)）：
   - 16 个概念实体直接变成 16 张基础表；
   - 所有的 `1:1` 和 `1:N` 实线联系，把“1 那一端的主键”放进“N 那一端”当外键就行（不新增表）；
   - 只有右侧图面上 `script_node`（剧本节点）和 `media_asset`（素材）之间的 `M:N` 菱形联系，必须单独拆出一张关联表，这就是第 17 张表：**`node_media_rel`**。

2. **范式判定结果（核心必考：11 张 BCNF + 6 张 2NF）**（见 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md)）：
   - **11 张表达到 BCNF（巴斯-科德范式，结构最规范、无冗余）**：`growth_title_config`、`sys_audit_log`、`history_chapter`、`cultural_relic`、`story_script`、`script_node`、`node_option`、`node_answer_config`、`media_asset`、`node_media_rel`、`user_relic_collection`。
   - **6 张表故意保留“反范式冗余”，停留在 2NF**：`sys_user`、`user_script_checkpoint`、`user_wrong_book`、`user_script_record`、`spark_ledger`、`node_interaction_log`。
   - **啥叫“反范式冗余”？**：就是故意**多存一两个本来能算出来或查到的字段**，少关联几张表，让查询更快、系统更稳。

3. **物理设计：MySQL 和 Redis 各管什么？**（见 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)）：
   - **MySQL 8.0（稳妥存长期数据）**：存账号、剧本、进度断点、错题和积分流水。所有核心学习表都带 `(actor_type, actor_id)` 联合定位，防止游客雪花 ID 和正式用户 ID 撞号；`sys_user.phone` 建唯一索引 `uk_phone` 保证一个手机号只能绑一个号。
   - **Redis 8.0（高速处理热点数据）**：存周/总排行榜（`ZSet`）、接口限流和 `X-Request-Id` 幂等锁、JWT 令牌版本号吊销，以及**每日星火上限热配置**（比如每天最多拿 200 星火、首答 +10 这类规则存在 Redis 里，管理员在后台改了就能立刻生效、不用重启服务器）。

4. **视图与核心索引设计（`schema.sql` 里建了什么、建在哪些字段上）**（见 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)）：
   - **关于视图（`VIEW`）**：本库未创建视图（`CREATE VIEW`），统计查询直接走原表索引，避免视图嵌套影响性能。
   - **主键索引（`PRIMARY KEY`，聚簇索引）**：17 张表均以各自 ID 为主键（如 `sys_user(user_id)`、`story_script(script_id)`），按主键检索最快。
   - **唯一索引（`UNIQUE KEY`，既加速查询又强制字段组合不重复）**：
     - `sys_user`：`uk_username(username)`、`uk_phone(phone)` —— 保证用户名与手机号全局唯一（一机一号）；
     - `story_script`：`uk_group_version(script_group_id, version)` —— 保证同一部剧本的版本号不重复；
     - `user_script_checkpoint` / `user_script_record`：`uk_actor_script(actor_type, actor_id, script_id)` —— 保证同一个人同一部剧本只有一条断点/成绩；
     - `spark_ledger`：`uk_biz_key(biz_unique_key)` 与 `node_interaction_log`：`uk_request_node_scene(request_id, node_id, scene_type)` —— 靠数据库唯一约束拦住连点或重发，防止重复发积分、重复记流水。
   - **联合普通索引（`KEY`，按高频查询条件建组合索引，避免全表扫描）**：
     - `story_script`：`idx_chapter_current(chapter_id, is_current, status, sort_order)` —— 首页按历史时期拉取“当前已上架剧本”时直接命中；
     - `user_wrong_book`：`idx_actor_mastered(actor_type, actor_id, is_mastered, last_wrong_at)` —— 错题本按人筛“未掌握”错题并按时间排序；
     - `spark_ledger`：`idx_actor_date(actor_type, actor_id, record_date)` —— 按人按天快速汇总当日星火，判断是否达到每日 200 上限；
     - `node_interaction_log`：`idx_scene_created_actor(scene_type, created_at, actor_type, actor_id)` 等 —— 后台看板只筛正常闯关（`scene_type=1`）的数据算日活与通过率，不用扫整张流水表。

---

## 二、答辩高频追问与参考答案

- **问 1：哪些表没有达到 3NF/BCNF？为什么故意保留冗余？**
  - **答**：有 6 张表停留在 2NF，说白了就是为了**省事提速、版本不乱、不重复发分**，故意多存了一两个字段：
    1. `sys_user` 多存 `title_id`：本来靠总积分（`total_spark`）就能算出称号（属于传递依赖），但每次打开个人主页都现算太慢，直接把称号存下来最快；
    2. `user_script_checkpoint` 和 `user_script_record` 多存 `script_version`：剧本以后可能会改版，直接存下版本号就能区分新老版本，不用再去查剧本表（少一次 `JOIN`）；
    3. `user_wrong_book` 多存 `script_id`、`script_version` 和题目快照：既方便按剧本筛错题，又能“留住当时的原题”，万一以后题库改了，老错题也不会变样；
    4. `spark_ledger` 多存 `biz_unique_key`：把“谁+哪关+哪种奖”拼成一条唯一编号并加唯一索引（`uk_biz_key`），哪怕玩家网速慢狂点按钮，数据库也能直接拦住，绝不重复发积分；
    5. `node_interaction_log` 多存 `node_type`、`script_version`：让后台统计大屏只查这一张流水表就能出数据，不用把好几张表拼在一起查。
  - **在图与表上怎么看**：打开 [ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio)（[在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio)）第 1 页中左下角的 6 张双轨学习表与左上角 `sys_user`（可看到冗余的 `title_id` 对应 `growth_title_config`）；对应的逐条范式判定与理由见 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md) 第 2、12、13、14、16、17 条。

- **问 2：为什么核心状态表和流水表都要用 `(actor_type, actor_id)` 联合字段，而不是只用 `user_id`？**
  - **答**：因为平台允许游客免登录试玩，游客用的是雪花算法生成的临时 ID，而注册用户也有自己的主键 ID，万一两套 ID 的数值刚好撞车就会查串数据。加上 `actor_type`（1=正式用户，2=游客）做联合字段和索引，就能彻底把两类人的数据隔离开。
  - **在图与表上怎么看**：在 [ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio) 第 4 页「04-双轨学习与星火流水域」中，所有双轨表都通过**虚线**连向 `sys_user` 并携带 `actor_type`、`actor_id` 属性；在物理建库脚本 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql) 中，这些表不建外键约束而改建 `(actor_type, actor_id)` 联合索引。

- **问 3：MySQL 和 Redis 在系统里怎么分工？为什么排行榜放 Redis？**
  - **答**：MySQL 管“账本和档案”，保证数据落盘不丢；Redis 管“高并发现场”，负责排行榜（`ZSet`）、防爆破计数、接口限流、`X-Request-Id` 幂等锁、JWT 版本号吊销，以及每日星火上限热配置（放 Redis 里方便后台随时修改、改完立刻生效且不用重启后端）。排行榜放 Redis `ZSet` 是因为它可以 `O(log N)` 毫秒级排序（甚至支持同分按先达标时间排前面），如果每次打开排行榜都去 MySQL 流水表里现场求和排序，数据库会被拖垮。
  - **对应文件定位**：[LeaderboardService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/archive/service/LeaderboardService.java) · [SparkRewardService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/SparkRewardService.java)。

---

## 三、相关文件直链

- [开发文档/数据库设计/关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md)
- [开发文档/数据库设计/schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)

---

## 四、全员通用答辩速记（应对随机抽查）

> 若老师随机抽查并问到其他成员负责的部分或整个数据库设计过程，请直接查看：[全员通用答辩速记（完整数据库设计过程）](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E9%A1%B9%E7%9B%AE%E6%8C%87%E5%8D%97/%E5%85%A8%E5%91%98%E9%80%9A%E7%94%A8%E7%AD%94%E8%BE%A9%E9%80%9F%E8%AE%B0.md)
