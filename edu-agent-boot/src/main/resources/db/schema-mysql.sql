-- =============================================================
-- 教育 AI Agent 平台 - 系统模块表结构（MySQL 5.7+）
-- 字符集统一 utf8mb4_general_ci，兼容 MySQL 5.7
-- =============================================================

-- 租户表
CREATE TABLE IF NOT EXISTS system_tenant (
    id VARCHAR(64) NOT NULL COMMENT '租户 ID',
    name VARCHAR(128) NOT NULL COMMENT '租户全称',
    short_name VARCHAR(64) DEFAULT NULL COMMENT '租户简称',
    plan VARCHAR(32) DEFAULT NULL COMMENT '套餐',
    orgs VARCHAR(512) DEFAULT NULL COMMENT '组织列表，英文逗号分隔',
    students INT DEFAULT 0 COMMENT '学生人数',
    teachers INT DEFAULT 0 COMMENT '教师人数',
    token_quota BIGINT DEFAULT 0 COMMENT 'Token 配额',
    token_used BIGINT DEFAULT 0 COMMENT '已用 Token',
    monthly_budget BIGINT DEFAULT 0 COMMENT '月度预算',
    monthly_cost BIGINT DEFAULT 0 COMMENT '月度成本',
    status VARCHAR(32) DEFAULT NULL COMMENT '租户状态',
    expire_at VARCHAR(32) DEFAULT NULL COMMENT '到期日期',
    contact VARCHAR(128) DEFAULT NULL COMMENT '联系方式',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '创建日期（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户表';

-- 角色表
CREATE TABLE IF NOT EXISTS system_role (
    id VARCHAR(64) NOT NULL COMMENT '角色 ID',
    code VARCHAR(32) NOT NULL COMMENT '角色编码',
    name VARCHAR(64) NOT NULL COMMENT '角色中文名称',
    description VARCHAR(255) DEFAULT NULL COMMENT '角色说明',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色表';

-- 菜单表
CREATE TABLE IF NOT EXISTS system_menu (
    id VARCHAR(64) NOT NULL COMMENT '菜单 ID',
    name VARCHAR(64) NOT NULL COMMENT '菜单唯一标识',
    path VARCHAR(255) DEFAULT NULL COMMENT '前端路由',
    title VARCHAR(128) DEFAULT NULL COMMENT '显示名称',
    icon VARCHAR(64) DEFAULT NULL COMMENT '图标标识',
    menu_group VARCHAR(32) DEFAULT NULL COMMENT '菜单分组',
    sort INT DEFAULT 0 COMMENT '排序值',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_menu_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='菜单表';

-- 用户表
CREATE TABLE IF NOT EXISTS system_user (
    id VARCHAR(64) NOT NULL COMMENT '用户 ID',
    username VARCHAR(64) NOT NULL COMMENT '登录账号',
    password VARCHAR(128) NOT NULL COMMENT '登录密码',
    name VARCHAR(64) DEFAULT NULL COMMENT '用户姓名',
    role VARCHAR(32) DEFAULT NULL COMMENT '角色编码',
    role_name VARCHAR(64) DEFAULT NULL COMMENT '角色中文名称',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户 ID',
    tenant_name VARCHAR(128) DEFAULT NULL COMMENT '租户名称',
    org VARCHAR(255) DEFAULT NULL COMMENT '所属组织',
    avatar VARCHAR(16) DEFAULT NULL COMMENT '头像缩写',
    email VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    phone VARCHAR(32) DEFAULT NULL COMMENT '手机号',
    status VARCHAR(32) DEFAULT NULL COMMENT '在线状态',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户表';

-- 角色-菜单关联表
CREATE TABLE IF NOT EXISTS system_role_menu (
    id VARCHAR(64) NOT NULL COMMENT '关联 ID',
    role_id VARCHAR(64) NOT NULL COMMENT '角色 ID',
    menu_id VARCHAR(64) NOT NULL COMMENT '菜单 ID',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_role_menu (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色-菜单关联表';
