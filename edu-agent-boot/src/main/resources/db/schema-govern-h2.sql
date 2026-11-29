-- =============================================================
-- 教育 AI Agent 平台 - 治理模块表结构（H2 演示库，MODE=MySQL）
-- 字段与 MySQL 脚本保持一致，仅方言差异
-- audit_log 可能已由 schema-h2.sql 创建，此处使用 IF NOT EXISTS 兼容
-- =============================================================

CREATE TABLE IF NOT EXISTS eval_task (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(64),
    description TEXT,
    cases INT DEFAULT 0,
    version VARCHAR(32),
    owner VARCHAR(64),
    dimensions TEXT,
    labels TEXT,
    difficulty TEXT,
    status VARCHAR(32),
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS eval_run (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    task_id VARCHAR(64),
    name VARCHAR(255),
    dataset_id VARCHAR(64),
    dataset_name VARCHAR(255),
    type VARCHAR(64),
    status VARCHAR(32),
    model VARCHAR(64),
    prompt_version VARCHAR(64),
    agent VARCHAR(128),
    started_at VARCHAR(32),
    duration_sec INT DEFAULT 0,
    metrics TEXT,
    baseline TEXT,
    delta TEXT,
    gate VARCHAR(16),
    cost DOUBLE DEFAULT 0,
    conclusion VARCHAR(1024),
    owner VARCHAR(64),
    case_count INT DEFAULT 0,
    progress INT DEFAULT 0,
    gate_rules TEXT,
    cases TEXT,
    tenant_id VARCHAR(64),
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_eval_run_dataset ON eval_run (dataset_id, created_at);
CREATE INDEX IF NOT EXISTS idx_eval_run_tenant ON eval_run (tenant_id, created_at);

CREATE TABLE IF NOT EXISTS audit_log (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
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
CREATE INDEX IF NOT EXISTS idx_audit_action ON audit_log (action, result);

CREATE TABLE IF NOT EXISTS event_log (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64),
    topic VARCHAR(128),
    type VARCHAR(64),
    payload TEXT,
    published_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_event_published ON event_log (published_at);
CREATE INDEX IF NOT EXISTS idx_event_topic ON event_log (topic, type);

CREATE TABLE IF NOT EXISTS cost_budget (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64),
    month VARCHAR(7) NOT NULL,
    budget_micros BIGINT DEFAULT 0,
    alert_percent INT DEFAULT 80,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_budget_scope ON cost_budget (tenant_id, month);

-- ============================ 可观测性下钻 ============================

CREATE TABLE IF NOT EXISTS edu_obs_api_catalog (
    id VARCHAR(200) NOT NULL PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL,
    endpoint_id VARCHAR(200) NOT NULL,
    endpoint_name VARCHAR(512) NOT NULL,
    last_seen_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_obs_api_service ON edu_obs_api_catalog (service_name, endpoint_name);

CREATE TABLE IF NOT EXISTS edu_obs_service_metric_snapshot (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL,
    rpm DOUBLE,
    sla DOUBLE,
    apdex DOUBLE,
    avg_resp_time DOUBLE,
    p95 DOUBLE,
    p99 DOUBLE,
    error_rate DOUBLE,
    window_start VARCHAR(32),
    window_end VARCHAR(32),
    collected_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_obs_svc_time ON edu_obs_service_metric_snapshot (service_name, collected_at);

CREATE TABLE IF NOT EXISTS edu_obs_api_metric_snapshot (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL,
    endpoint_id VARCHAR(200) NOT NULL,
    endpoint_name VARCHAR(512) NOT NULL,
    rpm DOUBLE,
    resp_time DOUBLE,
    sla DOUBLE,
    error_rate DOUBLE,
    window_start VARCHAR(32),
    window_end VARCHAR(32),
    collected_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_obs_api_time ON edu_obs_api_metric_snapshot (service_name, collected_at);

CREATE TABLE IF NOT EXISTS edu_obs_dependency (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    source_name VARCHAR(200) NOT NULL,
    target_name VARCHAR(200) NOT NULL,
    source_type VARCHAR(32),
    target_type VARCHAR(32),
    calls BIGINT DEFAULT 0,
    latency BIGINT DEFAULT 0,
    error_rate DOUBLE,
    window_start VARCHAR(32),
    window_end VARCHAR(32),
    collected_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_obs_dep_source ON edu_obs_dependency (source_name, collected_at);
CREATE INDEX IF NOT EXISTS idx_obs_dep_target ON edu_obs_dependency (target_name, collected_at);

CREATE TABLE IF NOT EXISTS edu_obs_slow_query (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    service_name VARCHAR(128) NOT NULL,
    statement TEXT,
    latency BIGINT DEFAULT 0,
    trace_id VARCHAR(128),
    collected_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_obs_slow_service ON edu_obs_slow_query (service_name, collected_at);
