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
    updated_at VARCHAR(32)
);

CREATE INDEX IF NOT EXISTS idx_conv_user ON conversation (tenant_id, user_id, updated_at);

CREATE TABLE IF NOT EXISTS message (
    id VARCHAR(64) PRIMARY KEY,
    conversation_id VARCHAR(64) NOT NULL,
    role VARCHAR(16) NOT NULL,
    content TEXT,
    trace_id VARCHAR(64),
    tokens INT DEFAULT 0,
    latency_ms BIGINT DEFAULT 0,
    feedback VARCHAR(16),
    created_at VARCHAR(32)
);

CREATE INDEX IF NOT EXISTS idx_msg_conv ON message (conversation_id, created_at);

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
    created_at VARCHAR(32)
);

CREATE INDEX IF NOT EXISTS idx_trace_conv ON trace_step (conversation_id, step_no);

CREATE TABLE IF NOT EXISTS usage_record (
    id VARCHAR(64) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    app_id VARCHAR(64),
    model VARCHAR(64),
    tool_id VARCHAR(64),
    prompt_tokens BIGINT DEFAULT 0,
    completion_tokens BIGINT DEFAULT 0,
    cost_micros BIGINT DEFAULT 0,
    created_at VARCHAR(32)
);

CREATE INDEX IF NOT EXISTS idx_usage_tenant ON usage_record (tenant_id, created_at);

CREATE TABLE IF NOT EXISTS audit_log (
    id VARCHAR(64) PRIMARY KEY,
    tenant_id VARCHAR(64),
    actor VARCHAR(64),
    actor_role VARCHAR(32),
    action VARCHAR(64),
    resource VARCHAR(64),
    resource_id VARCHAR(64),
    detail TEXT,
    ip VARCHAR(64),
    result VARCHAR(16),
    created_at VARCHAR(32)
);

CREATE INDEX IF NOT EXISTS idx_audit_tenant ON audit_log (tenant_id, created_at);
