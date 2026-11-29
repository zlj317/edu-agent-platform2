-- =============================================================
-- 教育 AI Agent 平台 - 知识库模块表结构（MySQL 5.7+）
-- 字符集统一 utf8mb4_general_ci，兼容 MySQL 5.7
-- 覆盖：知识库、知识文档、知识切片、检索日志
-- =============================================================

-- 知识库表
CREATE TABLE IF NOT EXISTS knowledge_base (
    id VARCHAR(64) NOT NULL COMMENT '知识库 ID',
    name VARCHAR(128) NOT NULL COMMENT '知识库名称',
    scene VARCHAR(64) DEFAULT NULL COMMENT '业务场景',
    description VARCHAR(1024) DEFAULT NULL COMMENT '知识库说明',
    store_size VARCHAR(32) DEFAULT NULL COMMENT '存储占用展示值',
    coverage DECIMAL(5,2) DEFAULT 0.00 COMMENT '解析覆盖率（百分比）',
    embedding VARCHAR(128) DEFAULT NULL COMMENT '向量模型说明',
    rerank VARCHAR(128) DEFAULT NULL COMMENT '重排模型说明',
    status VARCHAR(32) DEFAULT NULL COMMENT '状态：已就绪 / 索引中',
    owner VARCHAR(64) DEFAULT NULL COMMENT '负责人',
    permission VARCHAR(128) DEFAULT NULL COMMENT '权限说明',
    chunk_size INT DEFAULT 512 COMMENT '切片大小（字符数）',
    overlap INT DEFAULT 64 COMMENT '切片重叠大小（字符数）',
    updated_at VARCHAR(32) DEFAULT NULL COMMENT '更新时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='知识库表';

-- 知识文档表
CREATE TABLE IF NOT EXISTS knowledge_doc (
    id VARCHAR(64) NOT NULL COMMENT '文档 ID',
    kb_id VARCHAR(64) NOT NULL COMMENT '所属知识库 ID',
    kb_name VARCHAR(128) DEFAULT NULL COMMENT '所属知识库名称',
    name VARCHAR(255) NOT NULL COMMENT '文档名称',
    file_type VARCHAR(32) DEFAULT NULL COMMENT '文件类型：PDF / DOCX 等',
    file_size VARCHAR(32) DEFAULT NULL COMMENT '文件大小展示值',
    pages INT DEFAULT 0 COMMENT '页数',
    status VARCHAR(32) DEFAULT NULL COMMENT '索引状态：已就绪 / 索引中 / 解析失败',
    updated_at VARCHAR(32) DEFAULT NULL COMMENT '更新时间（展示用）',
    owner VARCHAR(64) DEFAULT NULL COMMENT '负责人',
    doc_version VARCHAR(16) DEFAULT NULL COMMENT '文档版本号',
    coverage DECIMAL(5,2) DEFAULT 0.00 COMMENT '解析覆盖率（百分比）',
    tags VARCHAR(255) DEFAULT NULL COMMENT '标签列表，英文逗号分隔',
    parse_engine VARCHAR(128) DEFAULT NULL COMMENT '解析引擎说明',
    checksum VARCHAR(128) DEFAULT NULL COMMENT '内容校验和',
    preview_url VARCHAR(512) DEFAULT NULL COMMENT '受控预览地址',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_knowledge_doc_kb (kb_id),
    KEY idx_knowledge_doc_updated (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='知识文档表';

-- 知识切片表
CREATE TABLE IF NOT EXISTS knowledge_chunk (
    id VARCHAR(64) NOT NULL COMMENT '切片 ID',
    doc_id VARCHAR(64) NOT NULL COMMENT '所属文档 ID',
    kb_id VARCHAR(64) NOT NULL COMMENT '所属知识库 ID',
    kb_name VARCHAR(128) DEFAULT NULL COMMENT '所属知识库名称',
    doc_name VARCHAR(255) DEFAULT NULL COMMENT '所属文档名称',
    chunk_index INT DEFAULT 0 COMMENT '切片在文档内的序号',
    page_no INT DEFAULT 0 COMMENT '页码',
    title VARCHAR(255) DEFAULT NULL COMMENT '章节标题',
    content TEXT COMMENT '切片正文',
    tokens INT DEFAULT 0 COMMENT 'Token 数',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_knowledge_chunk_doc (doc_id),
    KEY idx_knowledge_chunk_kb (kb_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='知识切片表';

-- 检索日志表：30 天命中率由本表实时聚合
CREATE TABLE IF NOT EXISTS retrieval_log (
    id VARCHAR(64) NOT NULL COMMENT '日志 ID',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户 ID',
    actor VARCHAR(64) DEFAULT NULL COMMENT '操作人',
    ip VARCHAR(64) DEFAULT NULL COMMENT '来源 IP',
    query_text VARCHAR(1024) DEFAULT NULL COMMENT '原始查询语句',
    rewritten VARCHAR(2048) DEFAULT NULL COMMENT '改写后的查询语句',
    kb_ids VARCHAR(512) DEFAULT NULL COMMENT '本次检索覆盖的知识库 ID，英文逗号分隔',
    hit_kb_ids VARCHAR(512) DEFAULT NULL COMMENT '本次命中涉及的知识库 ID，英文逗号分隔',
    top_k INT DEFAULT 5 COMMENT '返回条数上限',
    hybrid TINYINT NOT NULL DEFAULT 1 COMMENT '是否混合召回：0 否、1 是',
    rerank TINYINT NOT NULL DEFAULT 1 COMMENT '是否重排：0 否、1 是',
    strategy VARCHAR(128) DEFAULT NULL COMMENT '检索策略说明',
    vector_candidates INT DEFAULT 0 COMMENT '向量召回候选数',
    bm25_candidates INT DEFAULT 0 COMMENT 'BM25 召回候选数',
    hit_count INT DEFAULT 0 COMMENT '实际命中条数',
    latency_ms BIGINT DEFAULT 0 COMMENT '检索耗时（毫秒）',
    status VARCHAR(16) DEFAULT NULL COMMENT '执行结果：成功 / 失败',
    cache_hit TINYINT NOT NULL DEFAULT 0 COMMENT '是否命中 Redis 缓存：0 否、1 是',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '检索时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_retrieval_log_create_time (create_time),
    KEY idx_retrieval_log_kb (kb_ids)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='知识检索日志表';
