-- =============================================================
-- 教育 AI Agent 平台 - Agent 模块表结构（H2，MODE=MySQL）
-- 与 schema-agent-mysql.sql 保持相同列，仅方言差异
-- =============================================================

-- Agent 配置表
CREATE TABLE IF NOT EXISTS agent_info (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    code VARCHAR(128),
    scene VARCHAR(64),
    description VARCHAR(1024),
    model_id VARCHAR(64),
    prompt_id VARCHAR(64),
    kb_ids VARCHAR(512),
    kb_names VARCHAR(512),
    tool_ids VARCHAR(1024),
    status VARCHAR(32),
    version VARCHAR(16),
    owner VARCHAR(64),
    temperature DECIMAL(4,2) DEFAULT 0.30,
    max_steps INT DEFAULT 6,
    today_sessions INT DEFAULT 0,
    satisfaction DECIMAL(5,2) DEFAULT 0.00,
    citation_coverage DECIMAL(5,2) DEFAULT 0.00,
    avg_latency_ms INT DEFAULT 0,
    tags VARCHAR(255),
    updated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

-- Prompt 模板表
CREATE TABLE IF NOT EXISTS prompt_template (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    scene VARCHAR(64),
    owner VARCHAR(64),
    agent_name VARCHAR(128),
    description VARCHAR(1024),
    status VARCHAR(32),
    current_version VARCHAR(16),
    usage30d INT DEFAULT 0,
    citation_coverage DECIMAL(5,2) DEFAULT 0.00,
    dislike_rate DECIMAL(5,2) DEFAULT 0.00,
    avg_tokens INT DEFAULT 0,
    eval_score DECIMAL(6,3) DEFAULT 0.000,
    gray_version VARCHAR(16),
    gray_percent INT DEFAULT 0,
    gray_target VARCHAR(128),
    gray_winner VARCHAR(16),
    gray_auto_rollback TINYINT NOT NULL DEFAULT 1,
    gray_eval_score DECIMAL(6,3) DEFAULT 0.000,
    updated_at VARCHAR(32),
    nacos_key VARCHAR(128),
    hot_reload_seconds INT DEFAULT 10,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

-- Prompt 版本表
CREATE TABLE IF NOT EXISTS prompt_version (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    prompt_id VARCHAR(64) NOT NULL,
    version VARCHAR(16) NOT NULL,
    status VARCHAR(16),
    author VARCHAR(64),
    created_at VARCHAR(32),
    note VARCHAR(512),
    eval_score DECIMAL(6,3) DEFAULT 0.000,
    content CLOB,
    tokens INT DEFAULT 0,
    sort INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_prompt_version UNIQUE (prompt_id, version)
);

-- MCP 工具表（含所属 Server 元数据）
CREATE TABLE IF NOT EXISTS tool_info (
    id VARCHAR(128) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    display_name VARCHAR(128),
    category VARCHAR(64),
    description VARCHAR(1024),
    server_id VARCHAR(64),
    server_name VARCHAR(128),
    read_only TINYINT NOT NULL DEFAULT 0,
    requires_approval TINYINT NOT NULL DEFAULT 0,
    enabled TINYINT NOT NULL DEFAULT 1,
    allowed_roles VARCHAR(255),
    invocations_24h BIGINT DEFAULT 0,
    success_rate DECIMAL(5,2) DEFAULT 0.00,
    avg_latency_ms BIGINT DEFAULT 0,
    version VARCHAR(32),
    input_schema CLOB,
    sort INT DEFAULT 0,
    updated_at VARCHAR(32),
    server_type VARCHAR(64),
    server_transport VARCHAR(64),
    server_version VARCHAR(32),
    server_url VARCHAR(255),
    server_status VARCHAR(32),
    server_owner VARCHAR(128),
    server_description VARCHAR(1024),
    server_latency_p95 BIGINT DEFAULT 0,
    server_updated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_tool_info_name UNIQUE (name)
);

-- 工具调用流水表
CREATE TABLE IF NOT EXISTS tool_invocation (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    tool_id VARCHAR(128) NOT NULL,
    tool_name VARCHAR(128) NOT NULL,
    actor VARCHAR(64),
    status VARCHAR(16),
    duration_ms BIGINT DEFAULT 0,
    summary VARCHAR(512),
    source VARCHAR(64),
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_tool_invocation_created ON tool_invocation (created_at);

-- 记忆条目表
CREATE TABLE IF NOT EXISTS memory_item (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64),
    user_id VARCHAR(64),
    type VARCHAR(32),
    mem_key VARCHAR(128),
    content VARCHAR(2048),
    confidence DECIMAL(4,2) DEFAULT 0.00,
    status VARCHAR(16),
    created_at VARCHAR(32),
    expires_at VARCHAR(16),
    use_count INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_memory_tenant_user ON memory_item (tenant_id, user_id);

-- 平台模型表
CREATE TABLE IF NOT EXISTS platform_model (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    vendor VARCHAR(64),
    type VARCHAR(32),
    deployment VARCHAR(32),
    context_window INT DEFAULT 0,
    input_price DECIMAL(10,4) DEFAULT 0.0000,
    output_price DECIMAL(10,4) DEFAULT 0.0000,
    enabled TINYINT NOT NULL DEFAULT 1,
    weight INT DEFAULT 0,
    latency_p95 BIGINT DEFAULT 0,
    qps INT DEFAULT 0,
    error_rate DECIMAL(6,2) DEFAULT 0.00,
    today_calls INT DEFAULT 0,
    today_tokens BIGINT DEFAULT 0,
    status VARCHAR(32),
    provider_id VARCHAR(64),
    note VARCHAR(255),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

-- 平台供应商表
CREATE TABLE IF NOT EXISTS platform_provider (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    type VARCHAR(64),
    endpoint VARCHAR(255),
    region VARCHAR(64),
    status VARCHAR(32),
    latency_p95 BIGINT DEFAULT 0,
    error_rate DECIMAL(6,2) DEFAULT 0.00,
    qps INT DEFAULT 0,
    models VARCHAR(512),
    weight INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

-- 系统配置表（key/value 可在设置页在线修改）
CREATE TABLE IF NOT EXISTS system_config (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    `key` VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    type VARCHAR(32),
    `value` VARCHAR(1024),
    env VARCHAR(32),
    updated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_system_config_key ON system_config (`key`);

-- 开放 API Key 表（scope 以 JSON 数组落库）
CREATE TABLE IF NOT EXISTS system_api_key (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    prefix VARCHAR(32),
    scopes_json VARCHAR(1024),
    calls30d BIGINT DEFAULT 0,
    last_used_at VARCHAR(32),
    status VARCHAR(16),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);
