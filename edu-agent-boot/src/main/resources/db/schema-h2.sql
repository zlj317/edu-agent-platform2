-- =============================================================
-- 教育 AI Agent 平台 - 系统模块表结构（H2，MODE=MySQL）
-- 与 schema-mysql.sql 保持相同列，仅方言差异
-- =============================================================

-- 租户表
CREATE TABLE IF NOT EXISTS system_tenant (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    short_name VARCHAR(64),
    plan VARCHAR(32),
    orgs VARCHAR(512),
    students INT DEFAULT 0,
    teachers INT DEFAULT 0,
    token_quota BIGINT DEFAULT 0,
    token_used BIGINT DEFAULT 0,
    monthly_budget BIGINT DEFAULT 0,
    monthly_cost BIGINT DEFAULT 0,
    status VARCHAR(32),
    expire_at VARCHAR(32),
    contact VARCHAR(128),
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

-- 角色表
CREATE TABLE IF NOT EXISTS system_role (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(64) NOT NULL,
    description VARCHAR(255),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_system_role_code UNIQUE (code)
);

-- 菜单表
CREATE TABLE IF NOT EXISTS system_menu (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    path VARCHAR(255),
    title VARCHAR(128),
    icon VARCHAR(64),
    menu_group VARCHAR(32),
    sort INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_system_menu_name UNIQUE (name)
);

-- 用户表
CREATE TABLE IF NOT EXISTS system_user (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password VARCHAR(128) NOT NULL,
    name VARCHAR(64),
    role VARCHAR(32),
    role_name VARCHAR(64),
    tenant_id VARCHAR(64),
    tenant_name VARCHAR(128),
    org VARCHAR(255),
    avatar VARCHAR(16),
    email VARCHAR(128),
    phone VARCHAR(32),
    status VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_system_user_username UNIQUE (username)
);

-- 角色-菜单关联表
CREATE TABLE IF NOT EXISTS system_role_menu (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    role_id VARCHAR(64) NOT NULL,
    menu_id VARCHAR(64) NOT NULL,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_system_role_menu UNIQUE (role_id, menu_id)
);
