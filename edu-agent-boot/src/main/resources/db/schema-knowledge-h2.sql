-- =============================================================
-- 教育 AI Agent 平台 - 知识库模块表结构（H2，MODE=MySQL）
-- 与 schema-knowledge-mysql.sql 保持相同列，仅方言差异
-- =============================================================

-- 知识库表
CREATE TABLE IF NOT EXISTS knowledge_base (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    scene VARCHAR(64),
    description VARCHAR(1024),
    store_size VARCHAR(32),
    coverage DECIMAL(5,2) DEFAULT 0.00,
    embedding VARCHAR(128),
    rerank VARCHAR(128),
    status VARCHAR(32),
    owner VARCHAR(64),
    permission VARCHAR(128),
    chunk_size INT DEFAULT 512,
    overlap INT DEFAULT 64,
    updated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

-- 知识文档表
CREATE TABLE IF NOT EXISTS knowledge_doc (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    kb_id VARCHAR(64) NOT NULL,
    kb_name VARCHAR(128),
    name VARCHAR(255) NOT NULL,
    file_type VARCHAR(32),
    file_size VARCHAR(32),
    pages INT DEFAULT 0,
    status VARCHAR(32),
    updated_at VARCHAR(32),
    owner VARCHAR(64),
    doc_version VARCHAR(16),
    coverage DECIMAL(5,2) DEFAULT 0.00,
    tags VARCHAR(255),
    parse_engine VARCHAR(128),
    checksum VARCHAR(128),
    preview_url VARCHAR(512),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_knowledge_doc_kb ON knowledge_doc (kb_id);
CREATE INDEX IF NOT EXISTS idx_knowledge_doc_updated ON knowledge_doc (updated_at);

-- 知识切片表
CREATE TABLE IF NOT EXISTS knowledge_chunk (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    doc_id VARCHAR(64) NOT NULL,
    kb_id VARCHAR(64) NOT NULL,
    kb_name VARCHAR(128),
    doc_name VARCHAR(255),
    chunk_index INT DEFAULT 0,
    page_no INT DEFAULT 0,
    title VARCHAR(255),
    content TEXT,
    tokens INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_knowledge_chunk_doc ON knowledge_chunk (doc_id);
CREATE INDEX IF NOT EXISTS idx_knowledge_chunk_kb ON knowledge_chunk (kb_id);

-- 检索日志表
CREATE TABLE IF NOT EXISTS retrieval_log (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64),
    actor VARCHAR(64),
    ip VARCHAR(64),
    query_text VARCHAR(1024),
    rewritten VARCHAR(2048),
    kb_ids VARCHAR(512),
    hit_kb_ids VARCHAR(512),
    top_k INT DEFAULT 5,
    hybrid INT NOT NULL DEFAULT 1,
    rerank INT NOT NULL DEFAULT 1,
    strategy VARCHAR(128),
    vector_candidates INT DEFAULT 0,
    bm25_candidates INT DEFAULT 0,
    hit_count INT DEFAULT 0,
    latency_ms BIGINT DEFAULT 0,
    status VARCHAR(16),
    cache_hit INT NOT NULL DEFAULT 0,
    created_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_retrieval_log_create_time ON retrieval_log (create_time);
CREATE INDEX IF NOT EXISTS idx_retrieval_log_kb ON retrieval_log (kb_ids);
