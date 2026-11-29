-- =============================================================
-- 教育 AI Agent 平台 - 治理模块表结构（MySQL 5.7+）
-- 字符集统一 utf8mb4_general_ci
-- 覆盖：评测任务定义、评测运行、审计日志、领域事件、成本预算
-- 说明：audit_log 在旧版库中已存在时本脚本自动跳过（CREATE IF NOT EXISTS），
--       字段与旧版完全兼容，不强制新增列，避免破坏历史数据。
-- =============================================================

-- 评测任务定义（数据集资产）：只存“评测什么”，不存任何指标数值
CREATE TABLE IF NOT EXISTS eval_task (
    id VARCHAR(64) NOT NULL COMMENT '任务/数据集 ID',
    name VARCHAR(255) NOT NULL COMMENT '数据集名称',
    type VARCHAR(64) DEFAULT NULL COMMENT '评测类型',
    description TEXT COMMENT '数据集说明',
    cases INT DEFAULT 0 COMMENT '用例数量',
    version VARCHAR(32) DEFAULT NULL COMMENT '版本号',
    owner VARCHAR(64) DEFAULT NULL COMMENT '维护人',
    dimensions TEXT COMMENT '评测维度 JSON 数组',
    labels TEXT COMMENT '场景标签 JSON 数组',
    difficulty TEXT COMMENT '难度分布 JSON 对象',
    status VARCHAR(32) DEFAULT NULL COMMENT '状态',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '展示用创建时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_eval_task_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评测任务定义（数据集）';

-- 评测运行结果：指标由真实运行时数据计算后写入
CREATE TABLE IF NOT EXISTS eval_run (
    id VARCHAR(64) NOT NULL COMMENT '运行 ID',
    task_id VARCHAR(64) DEFAULT NULL COMMENT '任务 ID',
    name VARCHAR(255) DEFAULT NULL COMMENT '运行名称',
    dataset_id VARCHAR(64) DEFAULT NULL COMMENT '数据集 ID',
    dataset_name VARCHAR(255) DEFAULT NULL COMMENT '数据集名称',
    type VARCHAR(64) DEFAULT NULL COMMENT '评测类型',
    status VARCHAR(32) DEFAULT NULL COMMENT '状态',
    model VARCHAR(64) DEFAULT NULL COMMENT '模型 ID',
    prompt_version VARCHAR(64) DEFAULT NULL COMMENT 'Prompt 版本',
    agent VARCHAR(128) DEFAULT NULL COMMENT 'Agent 名称',
    started_at VARCHAR(32) DEFAULT NULL COMMENT '开始时间',
    duration_sec INT DEFAULT 0 COMMENT '计算耗时（秒）',
    metrics TEXT COMMENT '当前指标 JSON',
    baseline TEXT COMMENT '基线指标 JSON',
    delta TEXT COMMENT '指标差值 JSON',
    gate VARCHAR(16) DEFAULT NULL COMMENT '门禁结论 PASS/FAIL',
    cost DOUBLE DEFAULT 0 COMMENT '评测成本（元）',
    conclusion VARCHAR(1024) DEFAULT NULL COMMENT '结论',
    owner VARCHAR(64) DEFAULT NULL COMMENT '负责人',
    case_count INT DEFAULT 0 COMMENT '用例数量',
    progress INT DEFAULT 0 COMMENT '进度百分比',
    gate_rules TEXT COMMENT '门禁规则 JSON',
    cases TEXT COMMENT '样例用例 JSON',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户 ID',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '展示用时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_eval_run_dataset (dataset_id, created_at),
    KEY idx_eval_run_tenant (tenant_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评测运行结果';

-- 审计日志：与旧版字段完全一致；MySQL 库若不存在则由本脚本创建
CREATE TABLE IF NOT EXISTS audit_log (
    id VARCHAR(64) NOT NULL COMMENT '审计 ID',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户 ID',
    actor VARCHAR(64) DEFAULT NULL COMMENT '操作人',
    actor_role VARCHAR(32) DEFAULT NULL COMMENT '操作人角色',
    action VARCHAR(64) DEFAULT NULL COMMENT '动作编码',
    resource VARCHAR(64) DEFAULT NULL COMMENT '资源类型',
    resource_id VARCHAR(64) DEFAULT NULL COMMENT '资源 ID',
    detail TEXT COMMENT '详情',
    ip VARCHAR(64) DEFAULT NULL COMMENT '来源 IP',
    result VARCHAR(16) DEFAULT NULL COMMENT '结果',
    created_at VARCHAR(32) DEFAULT NULL COMMENT '展示用时间',
    PRIMARY KEY (id),
    KEY idx_audit_tenant (tenant_id, created_at),
    KEY idx_audit_action (action, result)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='审计日志';

-- 领域事件：对话完成、评测完成、告警触发等真实事件
CREATE TABLE IF NOT EXISTS event_log (
    id VARCHAR(64) NOT NULL COMMENT '事件 ID',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户 ID',
    topic VARCHAR(128) DEFAULT NULL COMMENT '事件主题',
    type VARCHAR(64) DEFAULT NULL COMMENT '事件类型',
    payload TEXT COMMENT '事件负载 JSON/文本',
    published_at VARCHAR(32) DEFAULT NULL COMMENT '发布时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_event_published (published_at),
    KEY idx_event_topic (topic, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='领域事件日志';

-- 成本预算：按月维护，tenant_id 为空表示平台级预算
CREATE TABLE IF NOT EXISTS cost_budget (
    id VARCHAR(64) NOT NULL COMMENT '预算 ID',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户 ID，空表示平台级',
    month VARCHAR(7) NOT NULL COMMENT '预算月份 yyyy-MM',
    budget_micros BIGINT DEFAULT 0 COMMENT '预算金额（微元）',
    alert_percent INT DEFAULT 80 COMMENT '预警阈值百分比',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_budget_scope (tenant_id, month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='成本预算';

-- =============================================================
-- 可观测性下钻（SkyWalking OAP 真实数据落库）
-- =============================================================

-- API 目录：OAP 上报的服务端点（幂等 upsert，主键为端点 ID）
CREATE TABLE IF NOT EXISTS edu_obs_api_catalog (
    id VARCHAR(200) NOT NULL COMMENT '主键：OAP 端点 ID',
    service_name VARCHAR(128) NOT NULL COMMENT '服务名',
    endpoint_id VARCHAR(200) NOT NULL COMMENT '端点 ID',
    endpoint_name VARCHAR(512) NOT NULL COMMENT '端点名，如 GET:/api/v1/auth/me',
    last_seen_at VARCHAR(32) DEFAULT NULL COMMENT '最近观测时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_obs_api_service (service_name, endpoint_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='观测 API 目录';

-- 服务指标快照：按分钟幂等写入，指标全部来自 OAP
CREATE TABLE IF NOT EXISTS edu_obs_service_metric_snapshot (
    id VARCHAR(64) NOT NULL COMMENT '主键：服务摘要 + 分钟',
    service_name VARCHAR(128) NOT NULL COMMENT '服务名',
    rpm DOUBLE DEFAULT NULL COMMENT '每分钟请求数',
    sla DOUBLE DEFAULT NULL COMMENT '成功率（%）',
    apdex DOUBLE DEFAULT NULL COMMENT 'APDEX（0~100）',
    avg_resp_time DOUBLE DEFAULT NULL COMMENT '平均响应时间（ms）',
    p95 DOUBLE DEFAULT NULL COMMENT 'P95（ms）',
    p99 DOUBLE DEFAULT NULL COMMENT 'P99（ms）',
    error_rate DOUBLE DEFAULT NULL COMMENT '错误率（%）',
    window_start VARCHAR(32) DEFAULT NULL COMMENT '窗口开始',
    window_end VARCHAR(32) DEFAULT NULL COMMENT '窗口结束',
    collected_at VARCHAR(32) DEFAULT NULL COMMENT '采集时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_obs_svc_time (service_name, collected_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='服务指标快照';

-- API 指标快照：按分钟幂等写入
CREATE TABLE IF NOT EXISTS edu_obs_api_metric_snapshot (
    id VARCHAR(64) NOT NULL COMMENT '主键：端点摘要 + 分钟',
    service_name VARCHAR(128) NOT NULL COMMENT '服务名',
    endpoint_id VARCHAR(200) NOT NULL COMMENT '端点 ID',
    endpoint_name VARCHAR(512) NOT NULL COMMENT '端点名',
    rpm DOUBLE DEFAULT NULL COMMENT '每分钟请求数',
    resp_time DOUBLE DEFAULT NULL COMMENT '平均响应时间（ms）',
    sla DOUBLE DEFAULT NULL COMMENT '成功率（%）',
    error_rate DOUBLE DEFAULT NULL COMMENT '错误率（%）',
    window_start VARCHAR(32) DEFAULT NULL COMMENT '窗口开始',
    window_end VARCHAR(32) DEFAULT NULL COMMENT '窗口结束',
    collected_at VARCHAR(32) DEFAULT NULL COMMENT '采集时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_obs_api_time (service_name, collected_at),
    KEY idx_obs_api_endpoint (endpoint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='API 指标快照';

-- 依赖关系：服务/基础设施/端点之间的真实调用关系
CREATE TABLE IF NOT EXISTS edu_obs_dependency (
    id VARCHAR(64) NOT NULL COMMENT '主键：source->target 摘要 + 分钟',
    source_name VARCHAR(200) NOT NULL COMMENT '上游名称',
    target_name VARCHAR(200) NOT NULL COMMENT '下游名称',
    source_type VARCHAR(32) DEFAULT NULL COMMENT '上游类型',
    target_type VARCHAR(32) DEFAULT NULL COMMENT '下游类型',
    calls BIGINT DEFAULT 0 COMMENT '调用次数',
    latency BIGINT DEFAULT 0 COMMENT '延迟（ms）',
    error_rate DOUBLE DEFAULT NULL COMMENT '错误率（%）',
    window_start VARCHAR(32) DEFAULT NULL COMMENT '窗口开始',
    window_end VARCHAR(32) DEFAULT NULL COMMENT '窗口结束',
    collected_at VARCHAR(32) DEFAULT NULL COMMENT '采集时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_obs_dep_source (source_name, collected_at),
    KEY idx_obs_dep_target (target_name, collected_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='可观测依赖关系';

-- 慢查询：OAP top_n_database_statement 采样结果
CREATE TABLE IF NOT EXISTS edu_obs_slow_query (
    id VARCHAR(64) NOT NULL COMMENT '主键：服务+链路+语句摘要',
    service_name VARCHAR(128) NOT NULL COMMENT '服务名',
    statement TEXT COMMENT '慢语句',
    latency BIGINT DEFAULT 0 COMMENT '耗时（ms）',
    trace_id VARCHAR(128) DEFAULT NULL COMMENT '关联链路 ID',
    collected_at VARCHAR(32) DEFAULT NULL COMMENT '采集时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_obs_slow_service (service_name, collected_at),
    KEY idx_obs_slow_latency (latency)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='慢查询记录';
