-- =============================================================
-- 教育 AI Agent 平台 - 对话模块表结构（H2 演示库，MODE=MySQL）
-- 覆盖：会话、消息、消息引用、链路步骤、用量流水
-- 字段与 MySQL 脚本保持一致，可直接切换数据源
-- =============================================================

CREATE TABLE IF NOT EXISTS conversation (
    id VARCHAR(64) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    agent_id VARCHAR(64),
    agent_name VARCHAR(128),
    title VARCHAR(255),
    state VARCHAR(32),
    message_count INT DEFAULT 0,
    total_tokens BIGINT DEFAULT 0,
    cost_micros BIGINT DEFAULT 0,
    created_at VARCHAR(32),
    updated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_conversation_user ON conversation (tenant_id, user_id, updated_at);

CREATE TABLE IF NOT EXISTS message (
    id VARCHAR(64) PRIMARY KEY,
    conversation_id VARCHAR(64) NOT NULL,
    role VARCHAR(16) NOT NULL,
    content TEXT,
    trace_id VARCHAR(64),
    tokens INT DEFAULT 0,
    latency_ms BIGINT DEFAULT 0,
    feedback VARCHAR(16),
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_message_conversation ON message (conversation_id, created_at);

CREATE TABLE IF NOT EXISTS message_citation (
    message_id VARCHAR(64) NOT NULL,
    idx INT NOT NULL,
    doc_id VARCHAR(64),
    doc_name VARCHAR(255),
    kb_id VARCHAR(64),
    kb_name VARCHAR(128),
    page INT,
    title VARCHAR(255),
    snippet TEXT,
    score DOUBLE,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (message_id, idx)
);

CREATE TABLE IF NOT EXISTS trace_step (
    id VARCHAR(64) PRIMARY KEY,
    trace_id VARCHAR(64) NOT NULL,
    conversation_id VARCHAR(64),
    step_no INT,
    type VARCHAR(32),
    name VARCHAR(128),
    input TEXT,
    output TEXT,
    duration_ms BIGINT,
    status VARCHAR(16),
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_trace_step_conversation ON trace_step (conversation_id, step_no);
CREATE INDEX IF NOT EXISTS idx_trace_step_trace ON trace_step (trace_id, step_no);
CREATE INDEX IF NOT EXISTS idx_trace_step_created ON trace_step (created_at);

CREATE TABLE IF NOT EXISTS usage_record (
    id VARCHAR(64) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    app_id VARCHAR(64),
    model VARCHAR(64),
    tool_id VARCHAR(64),
    prompt_tokens BIGINT DEFAULT 0,
    completion_tokens BIGINT DEFAULT 0,
    cost_micros BIGINT DEFAULT 0,
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_usage_record_tenant ON usage_record (tenant_id, created_at);
CREATE INDEX IF NOT EXISTS idx_usage_record_model ON usage_record (model, created_at);

-- =============================================================
-- 兼容升级：旧版 H2 文件库已存在对话表时，补齐 BaseDO 审计与逻辑删除字段
-- （新库执行 CREATE TABLE 时已包含，ADD COLUMN IF NOT EXISTS 幂等无害）
-- =============================================================
ALTER TABLE conversation ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE conversation ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE conversation ADD COLUMN IF NOT EXISTS creator VARCHAR(64);
ALTER TABLE conversation ADD COLUMN IF NOT EXISTS updater VARCHAR(64);
ALTER TABLE conversation ADD COLUMN IF NOT EXISTS deleted TINYINT NOT NULL DEFAULT 0;

ALTER TABLE message ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE message ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE message ADD COLUMN IF NOT EXISTS creator VARCHAR(64);
ALTER TABLE message ADD COLUMN IF NOT EXISTS updater VARCHAR(64);
ALTER TABLE message ADD COLUMN IF NOT EXISTS deleted TINYINT NOT NULL DEFAULT 0;

ALTER TABLE message_citation ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE message_citation ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE message_citation ADD COLUMN IF NOT EXISTS creator VARCHAR(64);
ALTER TABLE message_citation ADD COLUMN IF NOT EXISTS updater VARCHAR(64);
ALTER TABLE message_citation ADD COLUMN IF NOT EXISTS deleted TINYINT NOT NULL DEFAULT 0;

ALTER TABLE trace_step ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE trace_step ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE trace_step ADD COLUMN IF NOT EXISTS creator VARCHAR(64);
ALTER TABLE trace_step ADD COLUMN IF NOT EXISTS updater VARCHAR(64);
ALTER TABLE trace_step ADD COLUMN IF NOT EXISTS deleted TINYINT NOT NULL DEFAULT 0;

ALTER TABLE usage_record ADD COLUMN IF NOT EXISTS create_time TIMESTAMP;
ALTER TABLE usage_record ADD COLUMN IF NOT EXISTS update_time TIMESTAMP;
ALTER TABLE usage_record ADD COLUMN IF NOT EXISTS creator VARCHAR(64);
ALTER TABLE usage_record ADD COLUMN IF NOT EXISTS updater VARCHAR(64);
ALTER TABLE usage_record ADD COLUMN IF NOT EXISTS deleted TINYINT NOT NULL DEFAULT 0;

