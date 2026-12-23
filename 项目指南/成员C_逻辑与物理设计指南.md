# 成员 C — 逻辑与物理设计项目指南

> **角色定位**：负责推导 17 个关系模式并完成范式判定，设计 MySQL 表结构、索引及 Redis 运行态结构，编写建库脚本并完成建库。

---

## 一、需要了解的核心内容（可直接按此作答）

1. **E-R 图到 17 个关系模式的转换结果**（见 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md) 与 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)）：
   - 16 个实体各对应 1 张基础关系表；
   - `1:1` 与 `1:N` 联系将一端主键并入多端作外键；
   - `script_node` 与 `media_asset` 的 `M:N` 联系单独拆成第 17 张关系表 `node_media_rel`。

2. **范式判定结果**（见 [关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md)）：
   - **11 张表达到 BCNF（巴斯-科德范式）**：`growth_title_config`、`sys_audit_log`、`history_chapter`、`cultural_relic`、`story_script`、`script_node`、`node_option`、`node_answer_config`、`media_asset`、`node_media_rel`、`user_relic_collection`；
   - **6 张表保留反范式冗余停留在 2NF**：`sys_user`、`user_script_checkpoint`、`user_wrong_book`、`user_script_record`、`spark_ledger`、`node_interaction_log`。

3. **物理实现与缓存分工**（见 [schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)）：
   - **MySQL 8.0**：存持久化状态与流水，核心业务表带 `(actor_type, actor_id)` 防止游客雪花 ID 与注册用户 ID 碰撞，`sys_user.phone` 建唯一索引 `uk_phone` 保证一机一号；
   - **Redis 8.0**：存周/总排行榜（`ZSet`）、限流与 `X-Request-Id` 幂等锁、JWT 版本号吊销及星火每日上限热配置。

---

## 二、答辩高频追问与参考答案

- **问 1：哪些表没有达到 3NF/BCNF？为什么故意保留冗余？**
  - **答**：共有 6 张表停留在 2NF，均是出于工程性能、版本隔离或幂等防重考虑刻意保留的有限反范式冗余：
    1. `sys_user` 冗余 `title_id`：存在 `user_id -> total_spark -> title_id` 传递依赖，避免个人页和排行榜高频按区间计算称号；
    2. `user_script_checkpoint` 与 `user_script_record` 冗余 `script_version`：恢复断点或展示成绩时直接校验/隔离版本，减少多表 `JOIN`；
    3. `user_wrong_book` 冗余 `script_id`、`script_version`（及历史快照字段）：加速按剧本筛选错题并隔离版本；
    4. `spark_ledger` 冗余 `biz_unique_key`：通过单列唯一索引 `uk_biz_key` 高效防止星火重复发放；
    5. `node_interaction_log` 冗余 `node_type`、`script_version`：支撑后台运营看板单表高效聚合统计。
  - **对应文件定位**：[关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md) → 第 2、12、13、14、16、17 条的「范式判断」与「理由」。

- **问 2：为什么核心状态表和流水表都要用 `(actor_type, actor_id)` 联合字段，而不是只用 `user_id`？**
  - **答**：系统支持游客免登录试玩，游客使用雪花算法生成临时 ID，注册用户也有自己的主键 ID，两者数值范围可能碰撞。通过 `(actor_type, actor_id)` 联合检索与建索引，能彻底隔离双轨主体数据并避免查询串号。
  - **对应文件定位**：[schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql) 中 `user_script_checkpoint`、`spark_ledger` 等表的 `actor_type`、`actor_id` 字段及联合索引定义。

- **问 3：MySQL 和 Redis 在系统里怎么分工？为什么排行榜放 Redis？**
  - **答**：MySQL 负责所有核心状态、剧本内容与流水的强一致持久化；Redis 负责高频读写的运行态数据（如 `ZSet` 周榜/总榜、登录防爆破计数、接口限流、`X-Request-Id` 幂等锁、JWT 版本号吊销及星火每日上限热配置）。排行榜放在 Redis `ZSet` 中可以 `O(log N)` 完成实时排名和同分按达标时间排序，避免直接对 MySQL 流水表做全表聚合拖慢响应。
  - **对应文件定位**：[LeaderboardService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/archive/service/LeaderboardService.java) · [SparkRewardService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/SparkRewardService.java)。

---

## 三、相关文件直链

- [开发文档/数据库设计/关系模式设计文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/%E5%85%B3%E7%B3%BB%E6%A8%A1%E5%BC%8F%E8%AE%BE%E8%AE%A1%E6%96%87%E6%A1%A3.md)
- [开发文档/数据库设计/schema.sql](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/schema.sql)

---

## 四、全员通用答辩速记（应对随机抽查）

若被老师追问到其他成员负责的环节，可先按以下核心结论作答：
- **全局定位**：本项目是“互动剧情 + 闯关答题”红色学习平台，包含 H5 学习端与 PC 管理端，共 5 个时期、20 部剧本、15 件信物。
- **成员 A（DFD）**：0 层图看 3 类外部实体与系统边界，1 层图拆成 `P1~P9` 九个流程；全用单向箭头，带 `*` 号是为了避免交叉的重复副本。
- **成员 B（E-R 图）**：共 16 个核心实体分三大业务域，采用标准陈氏画法；概念层不画外键，虚线用来表示游客与注册用户共用的双轨学习记录。
- **成员 D / E（开发与安全）**：题目答案绝不下发前端，断点先写 MySQL 再写 Redis，核心写接口用 `X-Request-Id` 防重提交；管理端独立校验权限与审计日志。
