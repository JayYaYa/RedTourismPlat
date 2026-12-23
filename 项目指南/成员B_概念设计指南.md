# 成员 B — 概念设计（E-R 图）项目指南

> **一句话看懂你的任务**：你负责画数据库设计的“概念草图”（标准陈氏 E-R 图），搞清楚系统里一共有哪 **16 个核心数据对象（实体）**、它们各自有哪些**基本属性**，以及它们之间是怎么**连起来（联系）**的。

---

## 一、需要了解的核心内容（大白话 + 关键词，可直接背诵）

1. **16 个核心实体分在 3 个板块里（先按板块记，一点都不难背）**（见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第二章与 [ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio)）：
   - **第一块：人是谁 & 管理员干了啥（用户与审计域，3 个实体）**
     - 成长称号配置（`growth_title_config`）：不同星火积分对应的等级称号；
     - 用户与管理员（`sys_user`）：注册学习者和管理员的基本信息；
     - 操作审计日志（`sys_audit_log`）：管理员在后台改了什么东西的留痕记录。
   - **第二块：舞台上有什么内容（剧本与素材域，7 个实体）**
     - 历史时期（`history_chapter`）→ 下面挂着 历史信物（`cultural_relic`）和 互动剧本（`story_script`）；
     - 互动剧本里拆成一幕幕的 剧本节点（`script_node`）；
     - 题目节点下面挂着 决策选项（`node_option`），以及专门拆出来防泄题的 节点答案配置（`node_answer_config`）；
     - 背景图、人物立绘等统一放在 多媒体素材（`media_asset`）。
   - **第三块：玩家闯关留下了什么记录（双轨学习与星火域，6 个实体）**
     - 打到哪一关了：双轨闯关断点（`user_script_checkpoint`）；
     - 做错了哪些题：双轨错题本（`user_wrong_book`）；
     - 通关最好成绩：双轨最佳成绩（`user_script_record`）；
     - 集齐了哪些信物：双轨信物点亮（`user_relic_collection`）；
     - 积分怎么加的：双轨星火流水（`spark_ledger`）；
     - 每一步点了啥：双轨节点交互流水（`node_interaction_log`）。

2. **看图先认标准陈氏 E-R 符号**（见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第一章）：
   - **矩形** = 实体（存哪类东西）；
   - **带下划线的椭圆** = 主键（唯一身份证号，如 `user_id`）；
   - **普通椭圆** = 普通属性；
   - **菱形** = 联系（两个实体之间是什么关系）；
   - **`1 / N / M`** = 联系基数（一对一、一对多、多对多）。

3. **图里最关键的 3 个设计亮点（老师最爱问）**（见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第三章）：
   - **概念层不画外键**：E-R 图就像建筑草图，只画实体和联系（菱形），不把 `script_id` 这种外键属性画进椭圆里，外键是在下一步逻辑设计才推出来的；
   - **实线 vs 虚线**：实线是正常的实体物理关联（共 15 组 `1:1` 与 `1:N`）；**虚线**（6 组）专门用来表示“游客也能和注册用户一样共用这套学习记录”，因为游客没有存在 `sys_user` 表里，只能做逻辑关联；
   - **`M:N` 多对多联系**：一个剧本节点可以用多张图（背景+立绘），一张背景图也能给多个节点用，所以 `script_node` 和 `media_asset` 是 `M:N` 联系，而且这个菱形联系上还挂了 `usage_slot`（放左立绘还是背景）和 `created_at` 属性。

---

## 二、答辩高频追问与参考答案

- **问 1：为什么 E-R 图里看不到 `chapter_id`、`script_id` 等外键字段？**
  - **答**：我们严格按数据库设计的标准流程来：先做概念设计（E-R 图），再做逻辑设计（关系模式推导）。概念层只关注“有哪些对象”以及“对象之间是什么业务联系（用菱形表示）”，外键是在逻辑设计阶段按照 `1:N` 或 `M:N` 规则推导出来的，这样概念模型和物理表才不会混在一起。
  - **在图上怎么看（[ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio) · [在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio)）**：打开第 1 页总图（或第 3 页「03-剧本节点与信物素材域」）看右侧的内容制作区，每个矩形周围的椭圆里**只画自己的主键（带下划线）和固有属性**（比如 `互动剧本` 只有 `<u>script_id</u>` 和剧本名、简介等），看不到任何 `chapter_id` 椭圆——它们是通过 `历史时期 (1) —〈包含剧本〉— (N) 互动剧本` 这条**实线菱形联系**来表达从属关系的（图解详见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第三章第 2 条）。

- **问 2：游客和注册用户怎么在 E-R 图里共用同一套闯关记录与星火流水？**
  - **答**：游客没有存进 `sys_user` 用户表，但照样能试玩闯关、攒积分。为了把“游客和正式用户共用一套记录表”画出来，我们在图里用**虚线**把 `sys_user` 和 6 个学习记录实体连起来（代表逻辑归属）；到了建表阶段，就用 `actor_type`（1=注册用户，2=游客）+ `actor_id` 来精确区分是谁的数据。
  - **在图上怎么看（[ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio) · [在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio)）**：打开第 1 页总图（或第 4 页「04-双轨学习与星火流水域」），从左上角的 `用户与管理员` 矩形往下看中左下角的 6 张学习记录矩形（断点、错题本、最佳成绩、信物点亮、星火流水、交互流水），它们之间全部是用**虚线**而非实线连接的，而且这 6 个矩形周围都能看到 `actor_type` 和 `actor_id` 两个属性椭圆（图解详见 [ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md) 第二章第 3 节与第三章第 1 条）。

---

## 三、相关文件直链

- [开发文档/数据库设计/ER图.drawio](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE.drawio)（[在线浏览](https://viewer.diagrams.net/#Uhttps%3A%2F%2Fraw.githubusercontent.com%2FJayYaYa%2FRedTourismPlat%2Fmain%2F%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3%2F%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1%2FER%E5%9B%BE.drawio)）
- [开发文档/数据库设计/ER图图解指南.md](https://github.com/JayYaYa/RedTourismPlat/blob/main/%E5%BC%80%E5%8F%91%E6%96%87%E6%A1%A3/%E6%95%B0%E6%8D%AE%E5%BA%93%E8%AE%BE%E8%AE%A1/ER%E5%9B%BE%E5%9B%BE%E8%A7%A3%E6%8C%87%E5%8D%97.md)

---

## 四、全员通用答辩速记（应对随机抽查）

如果老师突然问到其他组员负责的部分，直接用下面这几句大白话兜底：
- **全局定位**：这是一个“互动剧情 + 闯关答题”红色党史学习平台，有手机 H5 学习端和电脑 PC 管理端，共 5 个时期、20 部剧本、15 件信物。
- **成员 A（DFD）**：0 层图看 3 类人（游客、学习者、管理员）与系统的边界；1 层图拆成 `P1~P9` 九个流程；全用单向箭头，带 `*` 号是为了防止连线交叉的重复副本。
- **成员 C（关系模式与物理库）**：一共转出 17 张表，11 张满足 BCNF，6 张为了减少多表 `JOIN`、隔离历史版本或幂等防重，特意保留了少量冗余停留在 2NF；核心表都用 `actor_type + actor_id` 区分游客和正式用户。
- **成员 D / E（开发与安全）**：题目答案绝不发给前端，进度断点先写 MySQL 再更新 Redis，关键写接口用 `X-Request-Id` 防连点重复提交；后台管理独立校验权限并记录审计日志。
