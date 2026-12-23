# 成员 D — 数据初始化与前后端开发项目指南

> **一句话看懂你的任务**：你负责把基础内容（剧本、信物、素材）填进数据库，定好前后端交互的接口规范，并把手机学习端、电脑管理端和后端业务逻辑写出来，还要配合安全测试修漏洞。

---

## 一、需要了解的核心内容（大白话 + 关键词，可直接背诵）

1. **往库里初始化了多少内容**：
   - 目前数据库 `redstoriesdata` 里已经录好 **5 个历史时期**、**15 件历史信物**、**20 部正式剧本**、**153 个剧情节点**，以及托管在阿里云 OSS 的 **72 张视觉素材**。

2. **数据库落库为什么有严格顺序（断点强一致）**（见 [PlayEngineService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/PlayEngineService.java)）：
   - 玩家每推进一幕剧情或答完一道题，后端严格按照“**先同步写进 MySQL `user_script_checkpoint` 断点表 → 事务提交成功后再更新 Redis 缓存 → 最后才返回下一节点给前端**”的顺序执行，保证哪怕缓存挂了，数据库里的真实进度也绝对不会丢。

3. **三大核心防作弊与规范机制**（见 [api接口文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/api%E6%8E%A5%E5%8F%A3%E6%96%87%E6%A1%A3.md) 与 [PlayEngineService.java](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/src/main/java/com/jayyaya/redstoryplatform/module/story/service/PlayEngineService.java)）：
   - **答案零下发**：前端拉取题目时，后端只给题干和选项，绝不把 `answerConfigJson`、`isCorrect` 或史实解析传过去，防止玩家按 F12 抓包偷看答案；
   - **错题重演隔离**：正常闯关记为 `scene_type=1`，错题本重做记为 `scene_type=2`；重做只练手改“已掌握”状态，不改正常进度断点、不加星火、也不计入运营统计；
   - **剧本上架前 DAG 校验**：管理员点发布剧本时，后端自动跑一遍有向图检查——确保只有 1 个 `START` 起点、每条路都能走到 `ENDING` 终点、没有断头路或非法死循环。

---

## 二、相关文件直链

- [开发文档/api接口文档.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/api%E6%8E%A5%E5%8F%A3%E6%96%87%E6%A1%A3.md)
- [backend/](https://github.com/JayYaYa/RedTourismPlat/tree/main/backend)（后端工程源码，核心入口 [backend/pom.xml](https://github.com/JayYaYa/RedTourismPlat/blob/main/backend/pom.xml)）
- [frontend/](https://github.com/JayYaYa/RedTourismPlat/tree/main/frontend)（前端工程源码，含 [src/views/h5/](https://github.com/JayYaYa/RedTourismPlat/tree/main/frontend/src/views/h5) 与 [src/views/admin/](https://github.com/JayYaYa/RedTourismPlat/tree/main/frontend/src/views/admin)）

---

## 三、全员通用答辩速记（应对随机抽查）

如果老师突然问到数据库设计环节，直接用下面这几句大白话兜底：
- **全局定位**：这是一个“互动剧情 + 闯关答题”红色党史学习平台，有手机 H5 学习端和电脑 PC 管理端，共 5 个时期、20 部剧本、15 件信物。
- **成员 A（DFD）**：0 层图看 3 类人（游客、学习者、管理员）与系统的边界；1 层图拆成 `P1~P9` 九个流程；全用单向箭头，带 `*` 号是为了防止连线交叉的重复副本。
- **成员 B（E-R 图）**：把业务抽象成 16 个核心实体分三大板块，用标准陈氏画法；概念图阶段不画外键，图里的虚线专门用来表示游客和注册用户共用同一套学习记录。
- **成员 C（关系模式与物理库）**：一共转出 17 张表，11 张满足 BCNF，6 张为了减少多表 `JOIN`、隔离历史版本或幂等防重，特意保留了少量冗余停留在 2NF；核心表都用 `actor_type + actor_id` 区分游客和正式用户。
