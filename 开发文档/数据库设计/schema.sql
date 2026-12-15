-- ============================================================
-- 红色故事沉浸式答题闯关平台 — redstoriesData 建库脚本
-- 版本：v3（与《ER图设计说明文档》v3 对齐）
-- 数据库：MySQL 8.0+ / InnoDB / utf8mb4
-- 表数量：18 张（严禁新增第 19 张；严禁 ALTER TABLE 或修改已有字段定义）
--
-- 执行方式：
--   mysql -u <user> -p < schema.sql
--   mysql -u <user> -p redstoriesData < seed.sql
--
-- 说明：
--   1. 本脚本只创建数据库与表，不删除、不修改任何已有结构。
--   2. 如需变更表结构，必须先更新设计文档并重建库，禁止直接 ALTER。
--   3. 所有业务主键为应用侧生成的雪花 ID，不使用 AUTO_INCREMENT。
-- ============================================================

CREATE DATABASE IF NOT EXISTS `redstoriesData`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `redstoriesData`;

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 1. D1 成长称号阈值配置
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `growth_title_config` (
  `title_id` INT NOT NULL COMMENT '称号ID',
  `title_name` VARCHAR(32) NOT NULL COMMENT '称号名称',
  `min_spark` INT NOT NULL COMMENT '晋升所需最低星火',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序序号',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`title_id`),
  UNIQUE KEY `uk_title_name` (`title_name`),
  UNIQUE KEY `uk_min_spark` (`min_spark`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D1 成长称号阈值配置';

-- ------------------------------------------------------------
-- 2. D1 用户与管理员
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user` (
  `user_id` BIGINT NOT NULL COMMENT '用户ID(雪花)',
  `username` VARCHAR(32) NOT NULL COMMENT '登录账号',
  `phone` VARCHAR(20) NULL DEFAULT NULL COMMENT '手机号(可空唯一)',
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt密码密文',
  `nickname` VARCHAR(32) NOT NULL DEFAULT '' COMMENT '昵称',
  `avatar_url` VARCHAR(255) NOT NULL DEFAULT '' COMMENT '头像URL',
  `signature` VARCHAR(100) NOT NULL DEFAULT '' COMMENT '个人签名',
  `role` VARCHAR(20) NOT NULL DEFAULT 'ROLE_USER' COMMENT 'ROLE_USER/ROLE_ADMIN',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
  `total_spark` INT NOT NULL DEFAULT 0 COMMENT '累计星火(冗余,由流水对账)',
  `title_id` INT NOT NULL DEFAULT 1 COMMENT '当前成长称号ID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_phone` (`phone`),
  KEY `idx_role_status` (`role`,`status`),
  KEY `idx_title_id` (`title_id`),
  CONSTRAINT `fk_sys_user_title` FOREIGN KEY (`title_id`) REFERENCES `growth_title_config` (`title_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D1 用户与管理员';

-- ------------------------------------------------------------
-- 3. D2 历史时期
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `history_chapter` (
  `chapter_id` BIGINT NOT NULL COMMENT '历史时期ID(雪花)',
  `chapter_name` VARCHAR(64) NOT NULL COMMENT '时期名称',
  `description` TEXT NULL COMMENT '时期简介',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序序号',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1上架 0下架',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`chapter_id`),
  KEY `idx_status_sort` (`status`,`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D2 历史时期';

-- ------------------------------------------------------------
-- 4. D3 历史信物
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `cultural_relic` (
  `relic_id` BIGINT NOT NULL COMMENT '信物ID(雪花)',
  `chapter_id` BIGINT NOT NULL COMMENT '所属历史时期ID',
  `relic_name` VARCHAR(64) NOT NULL COMMENT '信物名称',
  `era` VARCHAR(64) NULL COMMENT '年代',
  `image_url` VARCHAR(255) NULL COMMENT '信物高清图OSS地址',
  `historical_story` TEXT NULL COMMENT '信物历史背景介绍',
  `unlock_hint` VARCHAR(255) NULL COMMENT '未解锁获取提示',
  `is_enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0未启用',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '图鉴排序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`relic_id`),
  KEY `idx_chapter_enabled` (`chapter_id`,`is_enabled`,`sort_order`),
  CONSTRAINT `fk_relic_chapter` FOREIGN KEY (`chapter_id`) REFERENCES `history_chapter` (`chapter_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D3 历史信物图鉴';

-- ------------------------------------------------------------
-- 5. D2 互动剧本（含奖励与版本字段）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `story_script` (
  `script_id` BIGINT NOT NULL COMMENT '剧本ID(雪花,每个版本独立)',
  `chapter_id` BIGINT NOT NULL COMMENT '所属历史时期ID',
  `script_group_id` BIGINT NOT NULL COMMENT '版本组ID(首版=script_id)',
  `version` INT NOT NULL DEFAULT 1 COMMENT '版本号',
  `is_current` TINYINT NOT NULL DEFAULT 1 COMMENT '是否当前版本(1是 0否)',
  `title` VARCHAR(64) NOT NULL COMMENT '剧本标题',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '时期内排序',
  `summary` TEXT NULL COMMENT '剧本简介',
  `era_background` VARCHAR(100) NULL COMMENT '时代背景时间',
  `role_briefing` TEXT NULL COMMENT '角色身份卡文案',
  `task_goal` TEXT NULL COMMENT '任务目标',
  `estimated_minutes` INT NOT NULL DEFAULT 3 COMMENT '预计耗时(分钟)',
  `init_morale` INT NOT NULL DEFAULT 3 COMMENT '初始士气值',
  `is_free_trial` TINYINT NOT NULL DEFAULT 0 COMMENT '是否游客试玩(1是 0否)',
  `reward_relic_id` BIGINT NULL COMMENT '通关奖励信物ID(可空)',
  `first_clear_spark` INT NOT NULL DEFAULT 100 COMMENT '首通星火(默认100)',
  `perfect_clear_spark` INT NOT NULL DEFAULT 20 COMMENT '满分额外星火(默认20)',
  `closing_quote` VARCHAR(255) NULL COMMENT '结算名言',
  `status` TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1上架 2下架',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `current_group_key` BIGINT GENERATED ALWAYS AS (IF(`is_current` = 1, `script_group_id`, NULL)) STORED COMMENT '当前版本组唯一键',
  `chapter_sort_key` VARCHAR(64) GENERATED ALWAYS AS (IF(`is_current` = 1, CONCAT(`chapter_id`, ':', `sort_order`), NULL)) STORED COMMENT '当前版本序号唯一键',
  PRIMARY KEY (`script_id`),
  UNIQUE KEY `uk_group_version` (`script_group_id`,`version`),
  UNIQUE KEY `uk_current_group` (`current_group_key`),
  UNIQUE KEY `uk_chapter_sort` (`chapter_sort_key`),
  KEY `idx_chapter_current` (`chapter_id`,`is_current`,`status`,`sort_order`),
  KEY `idx_reward_relic` (`reward_relic_id`),
  CONSTRAINT `fk_script_chapter` FOREIGN KEY (`chapter_id`) REFERENCES `history_chapter` (`chapter_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_script_relic` FOREIGN KEY (`reward_relic_id`) REFERENCES `cultural_relic` (`relic_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D2 互动剧本（含奖励与版本）';

-- ------------------------------------------------------------
-- 6. D2 剧本节点
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `script_node` (
  `node_id` BIGINT NOT NULL COMMENT '节点ID(雪花)',
  `script_id` BIGINT NOT NULL COMMENT '所属剧本ID',
  `node_type` VARCHAR(20) NOT NULL COMMENT 'START/STORY/CLUE/QUIZ/COUNTERFACTUAL/ENDING',
  `speaker_name` VARCHAR(32) NULL COMMENT '对话角色名',
  `content` TEXT NULL COMMENT '剧情文案/题干；CLUE节点为JSON配置',
  `question_type` VARCHAR(20) NULL COMMENT 'SINGLE/MULTI/SORT/CIPHER,非QUIZ为空',
  `default_next_node_id` BIGINT NULL COMMENT '正确/默认下一节点ID',
  `counterfactual_node_id` BIGINT NULL COMMENT '错误假设推演分支ID(QUIZ可空)',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '展示/校验排序号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`node_id`),
  KEY `idx_script_sort` (`script_id`,`sort_order`),
  KEY `idx_default_next` (`default_next_node_id`),
  KEY `idx_counterfactual` (`counterfactual_node_id`),
  CONSTRAINT `fk_node_script` FOREIGN KEY (`script_id`) REFERENCES `story_script` (`script_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D2 剧本节点';

-- ------------------------------------------------------------
-- 7. D2 决策选项与分支跳转
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `node_option` (
  `option_id` BIGINT NOT NULL COMMENT '选项ID(雪花)',
  `node_id` BIGINT NOT NULL COMMENT '所属决策节点ID',
  `option_key` VARCHAR(8) NOT NULL COMMENT '选项标识(A/B/C/D)',
  `option_text` VARCHAR(255) NOT NULL COMMENT '选项文案',
  `target_node_id` BIGINT NULL COMMENT '跳转目标节点ID(仅服务端使用)',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '展示顺序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`option_id`),
  UNIQUE KEY `uk_node_option` (`node_id`,`option_key`),
  KEY `idx_node_sort` (`node_id`,`sort_order`),
  KEY `idx_target_node` (`target_node_id`),
  CONSTRAINT `fk_option_node` FOREIGN KEY (`node_id`) REFERENCES `script_node` (`node_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D2 决策选项与分支跳转';

-- ------------------------------------------------------------
-- 8. D2 节点标准答案与解析（仅 P4 可读）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `node_answer_config` (
  `answer_id` BIGINT NOT NULL COMMENT '答案配置ID(雪花)',
  `node_id` BIGINT NOT NULL COMMENT '关联节点ID(仅P4可读)',
  `answer_config_json` JSON NOT NULL COMMENT '标准答案/序列/归一化配置',
  `answer_aliases_json` JSON NULL COMMENT '填空/破译别名表',
  `morale_penalty` INT NOT NULL DEFAULT 1 COMMENT '答错扣减士气值(默认1)',
  `historical_analysis` TEXT NULL COMMENT '史实解析(仅判分后返回)',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`answer_id`),
  UNIQUE KEY `uk_node` (`node_id`),
  CONSTRAINT `fk_answer_node` FOREIGN KEY (`node_id`) REFERENCES `script_node` (`node_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D2 节点标准答案与解析（仅P4可读）';

-- ------------------------------------------------------------
-- 9. D3 多媒体素材元数据
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `media_asset` (
  `asset_id` BIGINT NOT NULL COMMENT '素材ID(雪花)',
  `asset_type` VARCHAR(20) NOT NULL COMMENT 'BG_IMAGE/PORTRAIT/AUDIO',
  `asset_name` VARCHAR(100) NOT NULL COMMENT '素材名称',
  `oss_url` VARCHAR(255) NOT NULL COMMENT 'Aliyun OSS地址',
  `file_hash` VARCHAR(64) NULL COMMENT '文件MD5校验',
  `mime_type` VARCHAR(100) NULL COMMENT 'MIME类型',
  `file_format` VARCHAR(20) NULL COMMENT '文件格式',
  `file_size` INT NULL COMMENT '文件大小(字节)',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  PRIMARY KEY (`asset_id`),
  KEY `idx_type_name` (`asset_type`,`asset_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D3 多媒体素材元数据';

-- ------------------------------------------------------------
-- 10. D3 节点与多媒体素材关联
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `node_media_rel` (
  `rel_id` BIGINT NOT NULL COMMENT '关联ID(雪花)',
  `node_id` BIGINT NOT NULL COMMENT '节点ID',
  `asset_id` BIGINT NOT NULL COMMENT '素材ID',
  `usage_slot` VARCHAR(20) NOT NULL COMMENT 'BG/LEFT_CHAR/RIGHT_CHAR/BGM',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`rel_id`),
  UNIQUE KEY `uk_node_slot` (`node_id`,`usage_slot`),
  KEY `idx_asset` (`asset_id`),
  CONSTRAINT `fk_rel_node` FOREIGN KEY (`node_id`) REFERENCES `script_node` (`node_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_rel_asset` FOREIGN KEY (`asset_id`) REFERENCES `media_asset` (`asset_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D3 节点与多媒体素材关联';

-- ------------------------------------------------------------
-- 11. D4 双轨闯关断点
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_script_checkpoint` (
  `checkpoint_id` BIGINT NOT NULL COMMENT '断点ID(雪花)',
  `actor_type` TINYINT NOT NULL COMMENT '1注册用户 2游客',
  `actor_id` BIGINT NOT NULL COMMENT '主体ID(user_id或guest_id)',
  `script_id` BIGINT NOT NULL COMMENT '剧本ID',
  `current_node_id` BIGINT NOT NULL COMMENT '当前停留节点ID',
  `checkpoint_node_id` BIGINT NULL COMMENT '本局决策检查点节点ID',
  `current_morale` INT NOT NULL COMMENT '当前剩余士气',
  `collected_clues` JSON NULL COMMENT '已收集线索ID集合',
  `answered_node_ids` JSON NULL COMMENT '本局已作答节点集合',
  `played_node_ids` JSON NULL COMMENT '本局已完整播放节点集合',
  `wrong_count` INT NOT NULL DEFAULT 0 COMMENT '本局累计错误次数',
  `script_version` INT NOT NULL COMMENT '断点所属剧本版本',
  `started_at` DATETIME NOT NULL COMMENT '本轮开始时间(服务端权威)',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后活跃时间(7天过期判定)',
  PRIMARY KEY (`checkpoint_id`),
  UNIQUE KEY `uk_actor_script` (`actor_type`,`actor_id`,`script_id`),
  KEY `idx_updated_at` (`updated_at`),
  CONSTRAINT `fk_checkpoint_script` FOREIGN KEY (`script_id`) REFERENCES `story_script` (`script_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D4 双轨闯关断点';

-- ------------------------------------------------------------
-- 12. D5 双轨错题本
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_wrong_book` (
  `wrong_id` BIGINT NOT NULL COMMENT '错题ID(雪花)',
  `actor_type` TINYINT NOT NULL COMMENT '1注册用户 2游客',
  `actor_id` BIGINT NOT NULL COMMENT '主体ID',
  `script_id` BIGINT NOT NULL COMMENT '所属剧本ID',
  `node_id` BIGINT NOT NULL COMMENT '错题节点ID',
  `script_version` INT NOT NULL COMMENT '题目快照所属版本',
  `question_snapshot` TEXT NULL COMMENT '题目与选项快照',
  `last_wrong_answer` JSON NULL COMMENT '最近一次错误作答',
  `analysis_snapshot` TEXT NULL COMMENT '史实解析快照',
  `wrong_count` INT NOT NULL DEFAULT 1 COMMENT '累计错误次数',
  `is_mastered` TINYINT NOT NULL DEFAULT 0 COMMENT '0未掌握 1已掌握',
  `last_wrong_at` DATETIME NOT NULL COMMENT '最近误判时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`wrong_id`),
  UNIQUE KEY `uk_actor_node` (`actor_type`,`actor_id`,`node_id`),
  KEY `idx_actor_mastered` (`actor_type`,`actor_id`,`is_mastered`,`last_wrong_at`),
  CONSTRAINT `fk_wrong_script` FOREIGN KEY (`script_id`) REFERENCES `story_script` (`script_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_wrong_node` FOREIGN KEY (`node_id`) REFERENCES `script_node` (`node_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D5 双轨错题本';

-- ------------------------------------------------------------
-- 13. D6 双轨剧本最佳成绩
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_script_record` (
  `record_id` BIGINT NOT NULL COMMENT '成绩记录ID(雪花)',
  `actor_type` TINYINT NOT NULL COMMENT '1注册用户 2游客',
  `actor_id` BIGINT NOT NULL COMMENT '主体ID',
  `script_id` BIGINT NOT NULL COMMENT '剧本ID',
  `script_version` INT NOT NULL COMMENT '成绩所属版本',
  `best_score` INT NOT NULL DEFAULT 0 COMMENT '历史最高得分',
  `best_first_accuracy` DECIMAL(5,4) NOT NULL DEFAULT 0.0000 COMMENT '最佳首次准确率(0-1)',
  `best_duration_seconds` INT NOT NULL DEFAULT 0 COMMENT '最佳通关耗时(秒)',
  `best_rating` VARCHAR(32) NULL COMMENT '结算评级',
  `clear_count` INT NOT NULL DEFAULT 0 COMMENT '累计通关次数',
  `first_cleared_at` DATETIME NULL COMMENT '首次通关时间',
  `last_cleared_at` DATETIME NULL COMMENT '最近通关时间',
  PRIMARY KEY (`record_id`),
  UNIQUE KEY `uk_actor_script` (`actor_type`,`actor_id`,`script_id`),
  KEY `idx_script` (`script_id`),
  CONSTRAINT `fk_record_script` FOREIGN KEY (`script_id`) REFERENCES `story_script` (`script_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D6 双轨剧本最佳成绩';

-- ------------------------------------------------------------
-- 14. D6 双轨信物点亮记录
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_relic_collection` (
  `collection_id` BIGINT NOT NULL COMMENT '收集ID(雪花)',
  `actor_type` TINYINT NOT NULL COMMENT '1注册用户 2游客',
  `actor_id` BIGINT NOT NULL COMMENT '主体ID',
  `relic_id` BIGINT NOT NULL COMMENT '信物ID',
  `source_script_id` BIGINT NULL COMMENT '来源剧本ID',
  `unlocked_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点亮时间',
  PRIMARY KEY (`collection_id`),
  UNIQUE KEY `uk_actor_relic` (`actor_type`,`actor_id`,`relic_id`),
  KEY `idx_source_script` (`source_script_id`),
  CONSTRAINT `fk_collection_relic` FOREIGN KEY (`relic_id`) REFERENCES `cultural_relic` (`relic_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_collection_script` FOREIGN KEY (`source_script_id`) REFERENCES `story_script` (`script_id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D6 双轨信物点亮记录';

-- ------------------------------------------------------------
-- 15. D7 双轨星火流水
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `spark_ledger` (
  `ledger_id` BIGINT NOT NULL COMMENT '流水ID(雪花)',
  `actor_type` TINYINT NOT NULL COMMENT '1注册用户 2游客',
  `actor_id` BIGINT NOT NULL COMMENT '主体ID',
  `source_type` VARCHAR(30) NOT NULL COMMENT 'FIRST_ANSWER/FIRST_CLEAR/PERFECT_CLEAR/MERGE',
  `biz_unique_key` VARCHAR(191) NOT NULL COMMENT '幂等业务键(actor_type:actor_id:source_type:business_key)',
  `script_id` BIGINT NULL COMMENT '关联剧本ID',
  `node_id` BIGINT NULL COMMENT '关联节点ID',
  `delta_spark` INT NOT NULL COMMENT '变动星火(达日上限记0)',
  `balance_after` INT NOT NULL COMMENT '变动后余额',
  `record_date` DATE NOT NULL COMMENT '发生日期(日上限200统计)',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`ledger_id`),
  UNIQUE KEY `uk_biz_key` (`biz_unique_key`),
  KEY `idx_actor_date` (`actor_type`,`actor_id`,`record_date`),
  KEY `idx_actor_created` (`actor_type`,`actor_id`,`created_at`),
  CONSTRAINT `fk_spark_script` FOREIGN KEY (`script_id`) REFERENCES `story_script` (`script_id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_spark_node` FOREIGN KEY (`node_id`) REFERENCES `script_node` (`node_id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D7 双轨星火流水';

-- ------------------------------------------------------------
-- 16. D8 双轨节点交互与作答流水
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `node_interaction_log` (
  `interaction_id` BIGINT NOT NULL COMMENT '交互流水ID(雪花)',
  `actor_type` TINYINT NOT NULL COMMENT '1注册用户 2游客',
  `actor_id` BIGINT NOT NULL COMMENT '主体ID',
  `script_id` BIGINT NOT NULL COMMENT '剧本ID',
  `script_version` INT NOT NULL COMMENT '剧本版本',
  `node_id` BIGINT NOT NULL COMMENT '节点ID',
  `node_type` VARCHAR(20) NOT NULL COMMENT '节点类型',
  `scene_type` TINYINT NOT NULL DEFAULT 1 COMMENT '1正常闯关 2错题重演',
  `submitted_answer` JSON NULL COMMENT '提交答案(非QUIZ可空)',
  `is_first_attempt` TINYINT NULL COMMENT '是否首次作答(仅正常闯关,非QUIZ可空)',
  `is_correct` TINYINT NULL COMMENT '是否答对(非QUIZ可空)',
  `is_played_complete` TINYINT NOT NULL DEFAULT 0 COMMENT '是否完整播放(仅正常闯关,跳过已读依据)',
  `cost_seconds` INT NOT NULL DEFAULT 0 COMMENT '服务端计算耗时(秒)',
  `request_id` VARCHAR(64) NULL COMMENT '幂等请求ID(非提交类可空)',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
  PRIMARY KEY (`interaction_id`),
  UNIQUE KEY `uk_request_node_scene` (`request_id`,`node_id`,`scene_type`),
  KEY `idx_scene_created_actor` (`scene_type`,`created_at`,`actor_type`,`actor_id`),
  KEY `idx_scene_node_first` (`scene_type`,`node_id`,`is_first_attempt`,`is_correct`),
  KEY `idx_scene_first_correct` (`scene_type`,`is_first_attempt`,`is_correct`),
  KEY `idx_scene_actor_node_first` (`scene_type`,`actor_type`,`actor_id`,`script_id`,`node_id`,`is_first_attempt`),
  KEY `idx_scene_actor_played` (`scene_type`,`actor_type`,`actor_id`,`node_id`,`is_played_complete`),
  KEY `idx_scene_script_type_created` (`scene_type`,`script_id`,`node_type`,`created_at`),
  CONSTRAINT `fk_log_script` FOREIGN KEY (`script_id`) REFERENCES `story_script` (`script_id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_log_node` FOREIGN KEY (`node_id`) REFERENCES `script_node` (`node_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D8 双轨节点交互与作答流水';

-- ------------------------------------------------------------
-- 17. D11 后台操作只读审计日志
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_audit_log` (
  `log_id` BIGINT NOT NULL COMMENT '审计日志ID(雪花)',
  `admin_user_id` BIGINT NOT NULL COMMENT '操作管理员ID',
  `action_type` VARCHAR(20) NOT NULL COMMENT 'CREATE/UPDATE/DELETE/IMPORT/PUBLISH/UNPUBLISH',
  `target_type` VARCHAR(20) NOT NULL COMMENT 'CHAPTER/SCRIPT/NODE/ASSET/RELIC',
  `target_id` BIGINT NULL COMMENT '对象ID',
  `change_detail` JSON NULL COMMENT '变更摘要',
  `client_ip` VARCHAR(64) NULL COMMENT '操作者IP',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`log_id`),
  KEY `idx_created_at` (`created_at`),
  KEY `idx_target` (`target_type`,`target_id`),
  CONSTRAINT `fk_audit_admin` FOREIGN KEY (`admin_user_id`) REFERENCES `sys_user` (`user_id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='D11 后台操作只读审计日志';

-- ============================================================
-- 建库结束：共 18 张表
-- 严禁 ALTER TABLE 或修改已有字段；变更须更新设计文档后重建库。
-- ============================================================
