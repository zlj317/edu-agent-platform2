-- =============================================================
-- H2 演示库公共表：对话模块表结构已迁移至 schema-chat-h2.sql
-- =============================================================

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
