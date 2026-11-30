-- =============================================
-- Luck Report 数据库初始化脚本
-- 数据库类型：MySQL
-- 约定：列不设 DEFAULT；审计时间 / 开关 / 枚举等一律由应用写入
-- 日期类型统一：datetime
-- =============================================

SET NAMES utf8mb4;

-- -------------------------------------------
-- 会话表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_chat_session` (
    `id` varchar(36) NOT NULL COMMENT '会话ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `title` varchar(255) NOT NULL COMMENT '会话标题',
    `is_pinned` tinyint NOT NULL COMMENT '是否置顶：0-否，1-是',
    `user_id` varchar(128) COMMENT '用户ID',
    PRIMARY KEY (`id`),
    KEY `idx_user_id_del_pinned_update` (`user_id`, `del_flag`, `is_pinned`, `update_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='聊天会话表';

-- -------------------------------------------
-- 消息表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_chat_message` (
    `id` varchar(32) NOT NULL COMMENT '消息ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `session_id` varchar(36) NOT NULL COMMENT '会话ID',
    `role` varchar(20) NOT NULL COMMENT '角色：user / assistant / system / tool_result',
    `content` mediumtext COMMENT '消息内容',
    `message_type` varchar(50) NOT NULL COMMENT '消息类型：text / tool_call / tool_result / error',
    `metadata` json COMMENT '元数据',
    PRIMARY KEY (`id`),
    KEY `idx_session_del_create` (`session_id`, `del_flag`, `create_time`),
    CONSTRAINT `luck_chat_message_ibfk_1` FOREIGN KEY (`session_id`) REFERENCES `luck_chat_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='聊天消息表';

-- -------------------------------------------
-- 模型配置表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_model_config` (
    `id` varchar(32) NOT NULL COMMENT '配置ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `provider` varchar(255) NOT NULL COMMENT '厂商标识',
    `base_url` varchar(255) NOT NULL COMMENT 'API基础地址',
    `api_key` varchar(1024) NOT NULL COMMENT 'API密钥（应用层加密存储）',
    `model_name` varchar(255) NOT NULL COMMENT '模型名称',
    `config_name` varchar(50) COMMENT '自定义名称',
    `sort` int COMMENT '排序字段',
    `temperature` decimal(10,2) unsigned COMMENT '温度参数',
    `is_enabled` tinyint NOT NULL COMMENT '是否启用：0-禁用，1-启用',
    `context_window_tokens` int COMMENT '上下文窗口大小',
    `model_type` varchar(20) NOT NULL COMMENT '模型类型：CHAT / EMBEDDING / RERANK',
    `api_path` varchar(255) COMMENT 'API路径',
    `is_proxy_enabled` tinyint NOT NULL COMMENT '是否启用代理：0-禁用，1-启用',
    `proxy_host` varchar(255) COMMENT '代理主机地址',
    `proxy_port` int COMMENT '代理端口',
    `proxy_username` varchar(255) COMMENT '代理用户名',
    `proxy_password` varchar(1024) COMMENT '代理密码（应用层加密存储）',
    PRIMARY KEY (`id`),
    INDEX `idx_model_type_enabled_del_sort` (`model_type`, `is_enabled`, `del_flag`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='大模型配置表';

-- -------------------------------------------
-- 数据源配置表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_report_datasource` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `name` varchar(100) NOT NULL COMMENT '数据源名称',
    `type` varchar(50) NOT NULL COMMENT '数据源类型：mysql / postgresql / oracle / dameng / sqlserver / hive',
    `host` varchar(255) NOT NULL COMMENT '主机地址',
    `port` int NOT NULL COMMENT '端口号',
    `database_name` varchar(100) COMMENT '数据库名',
    `username` varchar(100) COMMENT '用户名',
    `password` varchar(1024) COMMENT '密码（应用层加密存储）',
    `connection_url` varchar(500) COMMENT '完整连接URL',
    `is_enabled` tinyint NOT NULL COMMENT '是否启用：0-禁用，1-启用',
    `test_status` varchar(20) NOT NULL COMMENT '连接测试状态：success / failed / unknown',
    `description` varchar(500) COMMENT '描述',
    `initialized_tables` text COMMENT '已初始化的表名列表（JSON）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ds_name` (`name`),
    INDEX `idx_enabled` (`is_enabled`),
    INDEX `idx_type` (`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='数据源配置表';

-- -------------------------------------------
-- 逻辑外键配置表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_logical_relation` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `datasource_id` varchar(32) NOT NULL COMMENT '数据源ID',
    `source_table_name` varchar(100) NOT NULL COMMENT '主表名',
    `source_column_name` varchar(100) NOT NULL COMMENT '主表字段名',
    `target_table_name` varchar(100) NOT NULL COMMENT '关联表名',
    `target_column_name` varchar(100) NOT NULL COMMENT '关联表字段名',
    `relation_type` varchar(20) COMMENT '关系类型：1:1 / 1:N / N:1',
    `description` varchar(500) COMMENT '业务描述',
    PRIMARY KEY (`id`),
    INDEX `idx_datasource_id` (`datasource_id`),
    INDEX `idx_source_table` (`source_table_name`),
    INDEX `idx_target_table` (`target_table_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='逻辑外键配置表';

-- -------------------------------------------
-- 业务知识表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_business_knowledge` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `title` varchar(255) NOT NULL COMMENT '知识标题',
    `type` varchar(20) NOT NULL COMMENT '知识类型：DOCUMENT / QA / FAQ',
    `question` text COMMENT '问题',
    `content` mediumtext COMMENT '知识正文',
    `is_enabled` tinyint NOT NULL COMMENT '是否生效：0-不生效，1-生效',
    `embedding_status` varchar(20) NOT NULL COMMENT '向量化状态：PENDING / PROCESSING / COMPLETED / FAILED',
    `error_msg` varchar(500) COMMENT '错误信息',
    `source_filename` varchar(255) COMMENT '原始文件名',
    `file_size` bigint COMMENT '文件大小',
    `file_type` varchar(100) COMMENT '文件类型',
    `splitter_type` varchar(20) NOT NULL COMMENT '分块策略：token / recursive / sentence / paragraph / semantic',
    `model_id` varchar(32) COMMENT '嵌入模型配置ID',
    PRIMARY KEY (`id`),
    KEY `idx_type` (`type`),
    KEY `idx_enabled` (`is_enabled`),
    KEY `idx_embedding_status` (`embedding_status`),
    KEY `idx_del_flag` (`del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务知识表';

-- -------------------------------------------
-- 智能体知识表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_agent_knowledge` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `title` varchar(255) NOT NULL COMMENT '知识标题',
    `type` varchar(20) NOT NULL COMMENT '知识类型：DOCUMENT / QA / FAQ',
    `question` text COMMENT '问题',
    `content` mediumtext COMMENT '知识正文',
    `is_enabled` tinyint NOT NULL COMMENT '是否生效：0-不生效，1-生效',
    `embedding_status` varchar(20) NOT NULL COMMENT '向量化状态：PENDING / PROCESSING / COMPLETED / FAILED',
    `error_msg` varchar(500) COMMENT '错误信息',
    `source_filename` varchar(255) COMMENT '原始文件名',
    `file_size` bigint COMMENT '文件大小',
    `file_type` varchar(100) COMMENT '文件类型',
    `splitter_type` varchar(20) NOT NULL COMMENT '分块策略：token / recursive / sentence / paragraph / semantic',
    `model_id` varchar(32) COMMENT '嵌入模型配置ID',
    PRIMARY KEY (`id`),
    KEY `idx_type` (`type`),
    KEY `idx_enabled` (`is_enabled`),
    KEY `idx_embedding_status` (`embedding_status`),
    KEY `idx_del_flag` (`del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='智能体知识表';

-- -------------------------------------------
-- 智能体规则表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_agent_rule` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `title` varchar(255) NOT NULL COMMENT '规则标题',
    `content` mediumtext COMMENT '规则正文',
    `sort` int COMMENT '排序字段',
    `is_enabled` tinyint NOT NULL COMMENT '是否生效：0-不生效，1-生效',
    PRIMARY KEY (`id`),
    KEY `idx_enabled_del_sort` (`is_enabled`, `del_flag`, `sort`),
    KEY `idx_del_flag` (`del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='智能体规则表';

-- -------------------------------------------
-- 报表文件表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_report_template` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `title` varchar(255) NOT NULL COMMENT '报表标题',
    `template` mediumtext COMMENT '报表模板内容',
    PRIMARY KEY (`id`),
    KEY `idx_del_flag` (`del_flag`),
    KEY `idx_update_time` (`update_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报表文件表';

-- -------------------------------------------
-- 角色与报表绑定关系表（纯关联，无审计字段）
-- file_path 示例：file:test.ureport.xml / db:1 / classpath:foo.ureport.xml / *
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_report_role` (
    `role_code` varchar(128) NOT NULL COMMENT '角色编码',
    `file_path` varchar(512) NOT NULL COMMENT '报表完整路径',
    PRIMARY KEY (`role_code`, `file_path`),
    KEY `idx_file_path` (`file_path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色与报表绑定关系表';

-- -------------------------------------------
-- 公共数据集表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_report_dataset` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `name` varchar(100) NOT NULL COMMENT '数据集名称',
    `type` varchar(20) NOT NULL COMMENT '类型：sql / json',
    `datasource_id` varchar(32) COMMENT '绑定的公共数据源ID',
    `sql_content` mediumtext COMMENT 'SQL语句',
    `json_content` mediumtext COMMENT 'JSON数组内容',
    `parameters` text COMMENT 'SQL参数定义（JSON）',
    `fields` text COMMENT '字段列表（JSON）',
    `description` varchar(500) COMMENT '描述',
    `is_enabled` tinyint NOT NULL COMMENT '是否启用：0-禁用，1-启用',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_pd_name` (`name`),
    INDEX `idx_pd_datasource_id` (`datasource_id`),
    INDEX `idx_enabled` (`is_enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公共数据集表';

-- =============================================
-- 系统用户 / 角色 / 菜单权限（自建认证）
-- =============================================

-- -------------------------------------------
-- 系统用户表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_sys_user` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `username` varchar(64) NOT NULL COMMENT '登录用户名',
    `password` varchar(255) NOT NULL COMMENT '密码（PBKDF2 哈希）',
    `nickname` varchar(128) COMMENT '昵称',
    `is_enabled` tinyint NOT NULL COMMENT '是否启用：0-禁用，1-启用',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户表';

-- -------------------------------------------
-- 系统角色表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_sys_role` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `create_by` varchar(128) COMMENT '创建人',
    `create_time` datetime COMMENT '创建时间',
    `update_by` varchar(128) COMMENT '更新人',
    `update_time` datetime COMMENT '更新时间',
    `del_flag` tinyint NOT NULL COMMENT '删除标志：0-未删除，1-已删除',
    `role_code` varchar(128) NOT NULL COMMENT '角色编码（与 luck_report_role.role_code 对应）',
    `role_name` varchar(128) NOT NULL COMMENT '角色名称',
    `is_admin` tinyint NOT NULL COMMENT '是否系统管理员（拥有全部菜单）：0-否，1-是',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统角色表';

-- -------------------------------------------
-- 用户角色关系表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_sys_user_role` (
    `user_id` varchar(32) NOT NULL COMMENT '用户ID',
    `role_id` varchar(32) NOT NULL COMMENT '角色ID',
    PRIMARY KEY (`user_id`, `role_id`),
    KEY `idx_sys_user_role_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关系表';

-- -------------------------------------------
-- 系统菜单表（与前端固定模块一一对应）
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_sys_menu` (
    `id` varchar(32) NOT NULL COMMENT '主键ID',
    `menu_key` varchar(64) NOT NULL COMMENT '菜单编码（对应后端功能模块）',
    `menu_name` varchar(128) NOT NULL COMMENT '菜单名称',
    `parent_key` varchar(64) NOT NULL DEFAULT '' COMMENT '父菜单编码；为空表示顶级菜单或菜单分组',
    `path` varchar(255) NOT NULL DEFAULT '' COMMENT '菜单路径：站内路由或 http(s) 外部链接；分组菜单可为空',
    `icon` varchar(64) NOT NULL DEFAULT 'icon-menu' COMMENT '图标类名（不含 iconfont 前缀）',
    `sort` int NOT NULL COMMENT '排序',
    `visible` tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否在侧栏显示',
    `admin_only` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否仅系统管理员可见',
    `target` varchar(16) NOT NULL DEFAULT '_self' COMMENT '打开方式：_self / _blank',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sys_menu_key` (`menu_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统菜单表';

-- -------------------------------------------
-- 角色菜单授权表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS `luck_sys_role_menu` (
    `role_id` varchar(32) NOT NULL COMMENT '角色ID',
    `menu_id` varchar(32) NOT NULL COMMENT '菜单ID',
    PRIMARY KEY (`role_id`, `menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色菜单授权表';

-- -------------------------------------------
-- 初始数据
-- 默认管理员：admin / Admin@123（首次登录后请立即修改密码）
-- -------------------------------------------
INSERT IGNORE INTO `luck_sys_menu` (`id`, `menu_key`, `menu_name`, `parent_key`, `path`, `icon`, `sort`, `visible`, `admin_only`, `target`) VALUES
('report_group', 'report_group', '报表中心', '', '', 'icon-report-manage', 10, 1, 0, '_self'),
('1', 'report_manage', '报表管理', 'report_group', '/manage', 'icon-report-manage', 10, 1, 0, '_self'),
('9', 'designer', '报表设计器', 'report_group', '/designer', 'icon-form-design', 20, 1, 0, '_self'),
('8', 'role', '预览授权', 'report_group', '/role', 'icon-lock', 30, 1, 0, '_self'),
('data_group', 'data_group', '数据与模型', '', '', 'icon-datasource-line', 20, 1, 0, '_self'),
('2', 'datasource', '数据源管理', 'data_group', '/datasource', 'icon-datasource-line', 10, 1, 0, '_self'),
('3', 'dataset', '数据集管理', 'data_group', '/dataset', 'icon-dataset-line', 20, 1, 0, '_self'),
('4', 'model_config', '模型管理', 'data_group', '/model_config', 'icon-settings', 30, 1, 0, '_self'),
('ai_group', 'ai_group', '智能与知识', '', '', 'icon-rule', 30, 1, 0, '_self'),
('5', 'agent_rule', '智能体规则', 'ai_group', '/agent_rule', 'icon-rule', 10, 1, 0, '_self'),
('6', 'business_knowledge', '业务知识库', 'ai_group', '/business_knowledge', 'icon-biz-knowledge', 20, 1, 0, '_self'),
('7', 'agent_knowledge', '报表知识库', 'ai_group', '/agent_knowledge', 'icon-report-knowledge', 30, 1, 0, '_self'),
('system_console', 'system_console', '系统管理', '', '/system_console', 'icon-settings', 40, 1, 1, '_self'),
('system_user', 'system_user', '用户管理', 'system_console', '/system_console/users', 'icon-report-manage', 10, 1, 1, '_self'),
('system_role', 'system_role', '角色管理', 'system_console', '/system_console/roles', 'icon-lock', 20, 1, 1, '_self'),
('system_menu', 'system_menu', '菜单管理', 'system_console', '/system_console/menus', 'icon-settings', 30, 1, 1, '_self');

INSERT IGNORE INTO `luck_sys_role` (`id`, `create_time`, `update_time`, `del_flag`, `role_code`, `role_name`, `is_admin`) VALUES
('1', NOW(), NOW(), 0, 'ADMIN', '系统管理员', 1);

INSERT IGNORE INTO `luck_sys_user` (`id`, `create_time`, `update_time`, `del_flag`, `username`, `password`, `nickname`, `is_enabled`) VALUES
('1', NOW(), NOW(), 0, 'admin',
 'pbkdf2$120000$b496b7b11f5aa4c34f0788e8e1e5340f$24fc264d7fb4f8a27f42cdb31fd49c93d1caae601471f9b276e743d059f53c16',
 '超级管理员', 1);

INSERT IGNORE INTO `luck_sys_user_role` (`user_id`, `role_id`) VALUES ('1', '1');

INSERT IGNORE INTO `luck_sys_role_menu` (`role_id`, `menu_id`) VALUES
('1', '1'), ('1', '2'), ('1', '3'), ('1', '4'), ('1', '5'), ('1', '6'), ('1', '7'), ('1', '8'), ('1', '9');
