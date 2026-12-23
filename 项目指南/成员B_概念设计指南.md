# 成员 B — 概念设计（E-R 图）项目指南

> **角色定位**：负责从业务中抽象出 16 个核心实体、固有属性与联系，绘制标准陈氏 E-R 总图及分域详图。

---

## 一、需要了解的核心内容（可直接按此作答）

1. **16 个核心实体与三大业务域**（见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第二章与 [ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio)）：
   - **用户与审计域（3 个）**：成长称号配置（`growth_title_config`）、用户与管理员（`sys_user`）、操作审计日志（`sys_audit_log`）；
   - **剧本与素材域（7 个）**：历史时期（`history_chapter`）、历史信物（`cultural_relic`）、互动剧本（`story_script`）、剧本节点（`script_node`）、决策选项（`node_option`）、节点答案配置（`node_answer_config`）、多媒体素材（`media_asset`）；
   - **双轨学习与星火域（6 个）**：双轨闯关断点（`user_script_checkpoint`）、双轨错题本（`user_wrong_book`）、双轨最佳成绩（`user_script_record`）、双轨信物点亮（`user_relic_collection`）、双轨星火流水（`spark_ledger`）、双轨节点交互流水（`node_interaction_log`）。

2. **标准陈氏 E-R 符号**（见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第一章）：
   - 矩形代表实体、带下划线的椭圆代表主键、普通椭圆代表属性、菱形代表联系、`1 / N / M` 标注联系基数。

3. **三大设计原则**（见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第三章）：
   - **概念层不画外键属性**：只通过菱形联系体现实体关联；
   - **实线与虚线区分**：实线对应物理外键联系（共 15 组 `1:1` 与 `1:N`），虚线对应双轨主体共用学习记录的逻辑关联（6 组）；
   - **`M:N` 联系表达**：节点与素材的多对多联系用带属性（`usage_slot`、`created_at`）的菱形联系表示。

---

## 二、答辩高频追问与参考答案

- **问 1：为什么 E-R 图里看不到 `chapter_id`、`script_id` 等外键字段？**
  - **答**：本项目严格遵循“先概念结构设计、后逻辑结构推导”的原则。概念层 E-R 图只描述实体自身的固有属性和实体间的业务联系（菱形），外键是在逻辑设计阶段根据 `1:N` 或 `M:N` 转换规则推导出来的，这样能避免概念模型和物理表结构混为一谈。
  - **对应文件定位**：[ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) →「三、看懂图里的 3 个关键设计」。

- **问 2：游客和注册用户怎么在 E-R 图里共用同一套闯关记录与星火流水？**
  - **答**：由于游客没有独立的 `sys_user` 持久化账号记录，概念层使用**虚线**将学习记录/星火流水与用户主体关联，表示“双轨主体（游客或注册用户）均可产生这些学习记录”；在后续逻辑与物理设计阶段，统一落地为 `actor_type`（1=注册用户，2=游客）+ `actor_id` 的联合标识。
  - **对应文件定位**：[ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) →「二、图面三大板块」第 3 节及「三、看懂图里的 3 个关键设计」；[ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio) 第 1 页总图与第 4 页「04-双轨学习与星火流水域」。

---

## 三、相关文件直链

- [开发文档/数据库设计/ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio)（[在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio)）
- [开发文档/数据库设计/ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md)

---

## 四、全员通用答辩速记（应对随机抽查）

若被老师追问到其他成员负责的环节，可先按以下核心结论作答：
- **全局定位**：本项目是“互动剧情 + 闯关答题”红色学习平台，包含 H5 学习端与 PC 管理端，共 5 个时期、20 部剧本、15 件信物。
- **成员 A（DFD）**：0 层图看 3 类外部实体与系统边界，1 层图拆成 `P1~P9` 九个流程；全用单向箭头，带 `*` 号是为了避免交叉的重复副本。
- **成员 C（关系模式与物理库）**：共推导 17 张表，11 张满足 BCNF，6 张为减少 `JOIN`、实现版本隔离或幂等防重刻意保留冗余停留在 2NF；核心业务表均带 `actor_type + actor_id` 区分游客与正式用户。
- **成员 D / E（开发与安全）**：题目答案绝不下发前端，断点先写 MySQL 再写 Redis，核心写接口用 `X-Request-Id` 防重提交；管理端独立校验权限与审计日志。
