-- =============================================================
-- 教育 AI Agent 平台 - Agent 模块表结构（MySQL 5.7+）
-- 字符集统一 utf8mb4_general_ci，兼容 MySQL 5.7
-- 覆盖：Agent、Prompt 模板与版本、MCP 工具与调用流水、记忆、模型与供应商
-- =============================================================

-- Agent 配置表
CREATE TABLE IF NOT EXISTS agent_info (
    id VARCHAR(64) NOT NULL COMMENT 'Agent ID',
    name VARCHAR(128) NOT NULL COMMENT 'Agent 名称',
    code VARCHAR(128) DEFAULT NULL COMMENT 'Agent 编码',
    scene VARCHAR(64) DEFAULT NULL COMMENT '业务场景',
    description VARCHAR(1024) DEFAULT NULL COMMENT '场景说明',
    model_id VARCHAR(64) DEFAULT NULL COMMENT '绑定模型 ID',
    prompt_id VARCHAR(64) DEFAULT NULL COMMENT '绑定 Prompt ID',
    kb_ids VARCHAR(512) DEFAULT NULL COMMENT '知识库 ID 列表，英文逗号分隔',
    kb_names VARCHAR(512) DEFAULT NULL COMMENT '知识库名称列表，英文逗号分隔',
    tool_ids VARCHAR(1024) DEFAULT NULL COMMENT '工具名列表，英文逗号分隔',
    status VARCHAR(32) DEFAULT NULL COMMENT '状态：草稿 / 灰度中 / 已发布',
    version VARCHAR(16) DEFAULT NULL COMMENT '当前版本号，形如 v12',
    owner VARCHAR(64) DEFAULT NULL COMMENT '负责人',
    temperature DECIMAL(4,2) DEFAULT 0.30 COMMENT '采样温度',
    max_steps INT DEFAULT 6 COMMENT '最大步骤数',
    today_sessions INT DEFAULT 0 COMMENT '今日会话量',
    satisfaction DECIMAL(5,2) DEFAULT 0.00 COMMENT '满意度（百分比）',
    citation_coverage DECIMAL(5,2) DEFAULT 0.00 COMMENT '引用覆盖率（百分比）',
    avg_latency_ms INT DEFAULT 0 COMMENT '平均延迟（毫秒）',
    tags VARCHAR(255) DEFAULT NULL COMMENT '标签列表，英文逗号分隔',
    updated_at VARCHAR(32) DEFAULT NULL COMMENT '更新时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Agent 配置表';

-- Prompt 模板表
CREATE TABLE IF NOT EXISTS prompt_template (
    id VARCHAR(64) NOT NULL COMMENT 'Prompt ID',
    name VARCHAR(128) NOT NULL COMMENT '模板名称',
    scene VARCHAR(64) DEFAULT NULL COMMENT '业务场景',
    owner VARCHAR(64) DEFAULT NULL COMMENT '负责人',
    agent_name VARCHAR(128) DEFAULT NULL COMMENT '绑定 Agent 名称',
    description VARCHAR(1024) DEFAULT NULL COMMENT '用途说明',
    status VARCHAR(32) DEFAULT NULL COMMENT '模板状态：已发布 / 灰度中',
    current_version VARCHAR(16) DEFAULT NULL COMMENT '当前主版本',
    usage30d INT DEFAULT 0 COMMENT '近 30 天调用量',
    citation_coverage DECIMAL(5,2) DEFAULT 0.00 COMMENT '引用覆盖率（百分比）',
    dislike_rate DECIMAL(5,2) DEFAULT 0.00 COMMENT '点踩率（百分比）',
    avg_tokens INT DEFAULT 0 COMMENT '平均 Token 消耗',
    eval_score DECIMAL(6,3) DEFAULT 0.000 COMMENT '最新评测得分',
    gray_version VARCHAR(16) DEFAULT NULL COMMENT '灰度版本号',
    gray_percent INT DEFAULT 0 COMMENT '灰度比例（0-100）',
    gray_target VARCHAR(128) DEFAULT NULL COMMENT '灰度分流策略',
    gray_winner VARCHAR(16) DEFAULT NULL COMMENT '对照主版本',
    gray_auto_rollback TINYINT NOT NULL DEFAULT 1 COMMENT '是否自动回滚：0 否、1 是',
    gray_eval_score DECIMAL(6,3) DEFAULT 0.000 COMMENT '灰度版本评测得分',
    updated_at VARCHAR(32) DEFAULT NULL COMMENT '更新时间（展示用）',
    nacos_key VARCHAR(128) DEFAULT NULL COMMENT 'Nacos 配置键',
    hot_reload_seconds INT DEFAULT 10 COMMENT '热更新轮询间隔（秒）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Prompt 模板表';

-- Prompt 版本表
CREATE TABLE IF NOT EXISTS prompt_version (
    id VARCHAR(64) NOT NULL COMMENT '版本记录 ID',
    prompt_id VARCHAR(64) NOT NULL COMMENT 'Prompt ID',
    version VARCHAR(16) NOT NULL COMMENT '版本号，形如 v12',
    status VARCHAR(16) DEFAULT NULL COMMENT '状态：active / gray / archived / draft',
    author VARCHAR(64) DEFAULT NULL COMMENT '作者',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '创建时间（展示用）',
    note VARCHAR(512) DEFAULT NULL COMMENT '版本变更说明',
    eval_score DECIMAL(6,3) DEFAULT 0.000 COMMENT '版本评测得分',
    content TEXT COMMENT '提示词正文',
    tokens INT DEFAULT 0 COMMENT '平均 Token 数',
    sort INT DEFAULT 0 COMMENT '版本顺序',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_prompt_version (prompt_id, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Prompt 版本表';

-- MCP 工具表（含所属 Server 元数据，按 server_id 聚合出 Server 视图）
CREATE TABLE IF NOT EXISTS tool_info (
    id VARCHAR(128) NOT NULL COMMENT '工具 ID',
    name VARCHAR(128) NOT NULL COMMENT '工具名（模型调用标识）',
    display_name VARCHAR(128) DEFAULT NULL COMMENT '中文展示名',
    category VARCHAR(64) DEFAULT NULL COMMENT '分类',
    description VARCHAR(1024) DEFAULT NULL COMMENT '语义描述',
    server_id VARCHAR(64) DEFAULT NULL COMMENT '所属 MCP Server ID',
    server_name VARCHAR(128) DEFAULT NULL COMMENT '所属 MCP Server 名称',
    read_only TINYINT NOT NULL DEFAULT 0 COMMENT '是否只读：0 否、1 是',
    requires_approval TINYINT NOT NULL DEFAULT 0 COMMENT '是否需要人工审批：0 否、1 是',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0 否、1 是',
    allowed_roles VARCHAR(255) DEFAULT NULL COMMENT '允许调用的角色列表，英文逗号分隔',
    invocations_24h BIGINT DEFAULT 0 COMMENT '近 24 小时基础调用量',
    success_rate DECIMAL(5,2) DEFAULT 0.00 COMMENT '成功率（百分比）',
    avg_latency_ms BIGINT DEFAULT 0 COMMENT '平均延迟（毫秒）',
    version VARCHAR(32) DEFAULT NULL COMMENT '工具版本',
    input_schema TEXT COMMENT '入参 JSON Schema',
    sort INT DEFAULT 0 COMMENT '排序值',
    updated_at VARCHAR(32) DEFAULT NULL COMMENT '更新时间（展示用）',
    server_type VARCHAR(64) DEFAULT NULL COMMENT 'Server 接入类型',
    server_transport VARCHAR(64) DEFAULT NULL COMMENT 'Server 传输方式',
    server_version VARCHAR(32) DEFAULT NULL COMMENT 'Server 版本',
    server_url VARCHAR(255) DEFAULT NULL COMMENT 'Server 端点',
    server_status VARCHAR(32) DEFAULT NULL COMMENT 'Server 健康状态',
    server_owner VARCHAR(128) DEFAULT NULL COMMENT 'Server 负责团队',
    server_description VARCHAR(1024) DEFAULT NULL COMMENT 'Server 说明',
    server_latency_p95 BIGINT DEFAULT 0 COMMENT 'Server P95 延迟（毫秒）',
    server_updated_at VARCHAR(32) DEFAULT NULL COMMENT 'Server 更新时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tool_info_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='MCP 工具表';

-- 工具调用流水表
CREATE TABLE IF NOT EXISTS tool_invocation (
    id VARCHAR(64) NOT NULL COMMENT '调用记录 ID',
    tool_id VARCHAR(128) NOT NULL COMMENT '工具 ID',
    tool_name VARCHAR(128) NOT NULL COMMENT '工具名',
    actor VARCHAR(64) DEFAULT NULL COMMENT '调用人',
    status VARCHAR(16) DEFAULT NULL COMMENT '结果：成功 / 失败 / 待确认 / 被拦截',
    duration_ms BIGINT DEFAULT 0 COMMENT '耗时（毫秒）',
    summary VARCHAR(512) DEFAULT NULL COMMENT '结果摘要',
    source VARCHAR(64) DEFAULT NULL COMMENT '调用来源',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '调用时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_tool_invocation_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工具调用流水表';

-- 记忆条目表
CREATE TABLE IF NOT EXISTS memory_item (
    id VARCHAR(64) NOT NULL COMMENT '记忆 ID',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户 ID',
    user_id VARCHAR(64) DEFAULT NULL COMMENT '用户 ID',
    type VARCHAR(32) DEFAULT NULL COMMENT '记忆类型：长期记忆 / 情景记忆 / 工作记忆',
    mem_key VARCHAR(128) DEFAULT NULL COMMENT '记忆键',
    content VARCHAR(2048) DEFAULT NULL COMMENT '记忆内容',
    confidence DECIMAL(4,2) DEFAULT 0.00 COMMENT '置信度',
    status VARCHAR(16) DEFAULT NULL COMMENT '状态：ACTIVE / CONFLICTED / ARCHIVED',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '创建时间（展示用）',
    expires_at VARCHAR(16) DEFAULT NULL COMMENT '过期日期',
    use_count INT DEFAULT 0 COMMENT '被召回次数',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_memory_tenant_user (tenant_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='记忆条目表';

-- 平台模型表
CREATE TABLE IF NOT EXISTS platform_model (
    id VARCHAR(64) NOT NULL COMMENT '模型 ID',
    name VARCHAR(128) NOT NULL COMMENT '模型名称',
    vendor VARCHAR(64) DEFAULT NULL COMMENT '厂商',
    type VARCHAR(32) DEFAULT NULL COMMENT '类型：chat / embedding / rerank',
    deployment VARCHAR(32) DEFAULT NULL COMMENT '部署方式',
    context_window INT DEFAULT 0 COMMENT '上下文窗口',
    input_price DECIMAL(10,4) DEFAULT 0.0000 COMMENT '输入单价（元/千 Token）',
    output_price DECIMAL(10,4) DEFAULT 0.0000 COMMENT '输出单价（元/千 Token）',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0 否、1 是',
    weight INT DEFAULT 0 COMMENT '流量权重',
    latency_p95 BIGINT DEFAULT 0 COMMENT 'P95 延迟（毫秒）',
    qps INT DEFAULT 0 COMMENT 'QPS',
    error_rate DECIMAL(6,2) DEFAULT 0.00 COMMENT '错误率（百分比）',
    today_calls INT DEFAULT 0 COMMENT '今日调用量',
    today_tokens BIGINT DEFAULT 0 COMMENT '今日 Token 数',
    status VARCHAR(32) DEFAULT NULL COMMENT '健康状态',
    provider_id VARCHAR(64) DEFAULT NULL COMMENT '供应商 ID',
    note VARCHAR(255) DEFAULT NULL COMMENT '备注',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台模型表';

-- 平台供应商表
CREATE TABLE IF NOT EXISTS platform_provider (
    id VARCHAR(64) NOT NULL COMMENT '供应商 ID',
    name VARCHAR(128) NOT NULL COMMENT '供应商名称',
    type VARCHAR(64) DEFAULT NULL COMMENT '接入类型',
    endpoint VARCHAR(255) DEFAULT NULL COMMENT '服务端点',
    region VARCHAR(64) DEFAULT NULL COMMENT '区域',
    status VARCHAR(32) DEFAULT NULL COMMENT '健康状态',
    latency_p95 BIGINT DEFAULT 0 COMMENT 'P95 延迟（毫秒）',
    error_rate DECIMAL(6,2) DEFAULT 0.00 COMMENT '错误率（百分比）',
    qps INT DEFAULT 0 COMMENT 'QPS',
    models VARCHAR(512) DEFAULT NULL COMMENT '承载模型 ID 列表，英文逗号分隔',
    weight INT DEFAULT 0 COMMENT '流量权重',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台供应商表';

-- 系统配置表（设置页配置中心，key/value 可在线修改）
CREATE TABLE IF NOT EXISTS system_config (
    id VARCHAR(64) NOT NULL COMMENT '配置 ID',
    `key` VARCHAR(128) NOT NULL COMMENT '配置键，如 ratelimit.global.qps',
    description VARCHAR(512) DEFAULT NULL COMMENT '配置说明',
    type VARCHAR(32) DEFAULT NULL COMMENT '值类型：string / number / boolean / enum',
    `value` VARCHAR(1024) DEFAULT NULL COMMENT '配置值',
    env VARCHAR(32) DEFAULT NULL COMMENT '生效环境：prod / all 等',
    updated_at VARCHAR(32) DEFAULT NULL COMMENT '更新时间（展示用）',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_config_key (`key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统配置表';

-- 开放 API Key 表（设置页开放密钥，scope 以 JSON 数组落库）
CREATE TABLE IF NOT EXISTS system_api_key (
    id VARCHAR(64) NOT NULL COMMENT '密钥 ID',
    name VARCHAR(128) NOT NULL COMMENT '应用名称',
    prefix VARCHAR(32) DEFAULT NULL COMMENT '密钥前缀，形如 sk-xxxxxxxx',
    scopes_json VARCHAR(1024) DEFAULT NULL COMMENT '授权范围 JSON 数组',
    calls30d BIGINT DEFAULT 0 COMMENT '近 30 天调用量',
    last_used_at VARCHAR(32) DEFAULT NULL COMMENT '最近使用时间（展示用）',
    status VARCHAR(16) DEFAULT NULL COMMENT '状态：启用 / 停用 / 测试',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='开放 API Key 表';
