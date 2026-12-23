# 成员 D — 数据初始化与前后端开发项目指南

> **角色定位**：负责内容初始化、API 接口契约设计、前后端核心功能开发与单元测试，并根据安全测试反馈持续修复加固。

---

## 一、需要了解的核心内容（可直接按此作答）

1. **数据初始化规模**：
   - 已向 MySQL `redstoriesdata` 库录入 **5 个历史时期**、**15 件历史信物**、**20 部正式剧本**、**153 个剧情节点**及 **72 张云端 OSS 视觉素材**。

2. **数据库强一致落库顺序**（见 [PlayEngineService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/PlayEngineService.java)）：
   - 每次节点交互导致断点变更时，必须严格按“**先同步写入 MySQL `user_script_checkpoint` → 事务提交后再更新 Redis 缓存 → 最后向前端返回下一节点**”执行，防止缓存与数据库不一致。

3. **错题重演隔离与防作弊**（见 [api接口文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/api%E6%8E%A5%E5%8F%A3%E6%96%87%E6%A1%A3.md) 与 [PlayEngineService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/PlayEngineService.java)）：
   - **答案零下发**：拉取题目节点时绝不下发 `answerConfigJson`、`isCorrect` 与史实解析，仅在服务端判分后随结果返回；
   - **重演隔离**：正常闯关 `scene_type=1`，错题重演 `scene_type=2`；重演不改断点与士气、不计星火、不进运营统计；
   - **后台 DAG 校验**：剧本上架前自动检查是否存在唯一 `START` 节点、是否全部可达 `ENDING`、是否存在非法死循环。

---

## 二、相关文件直链

- [开发文档/api接口文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/api%E6%8E%A5%E5%8F%A3%E6%96%87%E6%A1%A3.md)
- [backend/](https://github.com/JayYaYa/RedTourismPlat/tree/main/backend)（后端工程源码，核心入口 [backend/pom.xml](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/pom.xml)）
- [frontend/](https://github.com/JayYaYa/RedTourismPlat/tree/main/frontend)（前端工程源码，含 [src/views/h5/](https://github.com/JayYaYa/RedTourismPlat/tree/main/frontend/src/views/h5) 与 [src/views/admin/](https://github.com/JayYaYa/RedTourismPlat/tree/main/frontend/src/views/admin)）

---

## 三、全员通用答辩速记（应对随机抽查）

若被老师追问到数据库设计环节，可先按以下核心结论作答：
- **全局定位**：本项目是“互动剧情 + 闯关答题”红色学习平台，包含 H5 学习端与 PC 管理端，共 5 个时期、20 部剧本、15 件信物。
- **成员 A（DFD）**：0 层图看 3 类外部实体与系统边界，1 层图拆成 `P1~P9` 九个流程；全用单向箭头，带 `*` 号是为了避免交叉的重复副本。
- **成员 B（E-R 图）**：共 16 个核心实体分三大业务域，采用标准陈氏画法；概念层不画外键，虚线用来表示游客与注册用户共用的双轨学习记录。
- **成员 C（关系模式与物理库）**：共推导 17 张表，11 张满足 BCNF，6 张为减少 `JOIN`、实现版本隔离或幂等防重刻意保留冗余停留在 2NF；核心业务表均带 `actor_type + actor_id` 区分游客与正式用户。
