-- =============================================================
-- 教育 AI Agent 平台 - 对话模块表结构（MySQL 5.7+）
-- 字符集统一 utf8mb4_general_ci，兼容 MySQL 5.7
-- 覆盖：会话、消息、消息引用、链路步骤、用量流水
-- 字段与旧版 H2 schema 对齐，并补充 BaseDO 审计与逻辑删除字段
-- =============================================================

-- 会话表
CREATE TABLE IF NOT EXISTS conversation (
    id VARCHAR(64) NOT NULL COMMENT '会话 ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户 ID',
    user_id VARCHAR(64) NOT NULL COMMENT '用户 ID',
    agent_id VARCHAR(64) DEFAULT NULL COMMENT 'Agent ID',
    agent_name VARCHAR(128) DEFAULT NULL COMMENT 'Agent 名称',
    title VARCHAR(255) DEFAULT NULL COMMENT '会话标题',
    state VARCHAR(32) DEFAULT NULL COMMENT '会话状态',
    message_count INT DEFAULT 0 COMMENT '消息数',
    total_tokens BIGINT DEFAULT 0 COMMENT '累计 Token',
    cost_micros BIGINT DEFAULT 0 COMMENT '累计成本（微元）',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '创建时间（展示用）',
    updated_at VARCHAR(32) DEFAULT NULL COMMENT '更新时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_conversation_user (tenant_id, user_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='会话表';

-- 消息表
CREATE TABLE IF NOT EXISTS message (
    id VARCHAR(64) NOT NULL COMMENT '消息 ID',
    conversation_id VARCHAR(64) NOT NULL COMMENT '所属会话 ID',
    role VARCHAR(16) NOT NULL COMMENT '角色：user / assistant',
    content TEXT COMMENT '消息正文',
    trace_id VARCHAR(64) DEFAULT NULL COMMENT '链路追踪 ID',
    tokens INT DEFAULT 0 COMMENT 'Token 数',
    latency_ms BIGINT DEFAULT 0 COMMENT '延迟（毫秒）',
    feedback VARCHAR(16) DEFAULT NULL COMMENT '用户反馈：up / down',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '创建时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_message_conversation (conversation_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='会话消息表';

-- 消息引用表
CREATE TABLE IF NOT EXISTS message_citation (
    message_id VARCHAR(64) NOT NULL COMMENT '所属消息 ID',
    idx INT NOT NULL COMMENT '引用序号，从 1 开始',
    doc_id VARCHAR(64) DEFAULT NULL COMMENT '文档 ID',
    doc_name VARCHAR(255) DEFAULT NULL COMMENT '文档名称',
    kb_id VARCHAR(64) DEFAULT NULL COMMENT '知识库 ID',
    kb_name VARCHAR(128) DEFAULT NULL COMMENT '知识库名称',
    page INT DEFAULT NULL COMMENT '页码',
    title VARCHAR(255) DEFAULT NULL COMMENT '章节标题',
    snippet TEXT COMMENT '引用片段摘要',
    score DOUBLE DEFAULT NULL COMMENT '检索得分',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (message_id, idx)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='消息引用溯源表';

-- 链路步骤表：Observability 页面按 trace_id 聚合
CREATE TABLE IF NOT EXISTS trace_step (
    id VARCHAR(64) NOT NULL COMMENT '步骤 ID',
    trace_id VARCHAR(64) NOT NULL COMMENT '链路 ID',
    conversation_id VARCHAR(64) DEFAULT NULL COMMENT '会话 ID',
    step_no INT DEFAULT NULL COMMENT '步骤序号',
    type VARCHAR(32) DEFAULT NULL COMMENT '步骤类型',
    name VARCHAR(128) DEFAULT NULL COMMENT '步骤名称',
    input TEXT COMMENT '输入摘要',
    output TEXT COMMENT '输出摘要',
    duration_ms BIGINT DEFAULT NULL COMMENT '耗时（毫秒）',
    status VARCHAR(16) DEFAULT NULL COMMENT '状态：success / failed / blocked',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '创建时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_trace_step_conversation (conversation_id, step_no),
    KEY idx_trace_step_trace (trace_id, step_no),
    KEY idx_trace_step_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='链路步骤表';

-- 用量流水表：Cost 页面按 tenant_id / model 聚合
CREATE TABLE IF NOT EXISTS usage_record (
    id VARCHAR(64) NOT NULL COMMENT '记录 ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户 ID',
    app_id VARCHAR(64) DEFAULT NULL COMMENT '应用 ID（Agent 编码）',
    model VARCHAR(64) DEFAULT NULL COMMENT '模型 ID',
    tool_id VARCHAR(64) DEFAULT NULL COMMENT '工具 ID',
    prompt_tokens BIGINT DEFAULT 0 COMMENT '输入 Token',
    completion_tokens BIGINT DEFAULT 0 COMMENT '输出 Token',
    cost_micros BIGINT DEFAULT 0 COMMENT '成本（微元）',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '创建时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_usage_record_tenant (tenant_id, created_at),
    KEY idx_usage_record_model (model, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用量流水表';
