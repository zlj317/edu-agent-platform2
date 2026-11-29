-- =============================================================
-- EduAgent 企业级 AI Agent 平台 · 达梦 DM8 初始化脚本
-- 与 MySQL 版本保持同一逻辑模型（27 张表）
-- 说明：DM 无 JSON 原生类型，统一使用 CLOB 存储 JSON 文本；
--       布尔字段使用 TINYINT（0/1）；自增使用 IDENTITY(1,1)
-- =============================================================

-- 1. 租户：平台多租户根实体，其余业务表以 tenant_id 隔离
-- 字段：id 租户编码(主键)；name 租户名称；short_name 简称；plan 套餐档位；
--       orgs 组织架构简称(CLOB 存 JSON)；students 学生数；teachers 教师数；
--       token_quota 日 Token 配额；token_used 已用 Token；monthly_budget 月度预算(元)；
--       monthly_cost 本月成本(元)；status 状态；expire_at 到期日；contact 联系人；
--       created_at/updated_at 创建与更新时间(TIMESTAMP)
-- 索引：主键 id；idx_tenant_status 状态筛选
CREATE TABLE edu_tenant (
  id              VARCHAR(32)   NOT NULL,
  name            VARCHAR(128)  NOT NULL,
  short_name      VARCHAR(64)   NOT NULL,
  plan            VARCHAR(32)   DEFAULT '标准版' NOT NULL,
  orgs            CLOB          NULL,
  students        INT           DEFAULT 0 NOT NULL,
  teachers        INT           DEFAULT 0 NOT NULL,
  token_quota     BIGINT        DEFAULT 0 NOT NULL,
  token_used      BIGINT        DEFAULT 0 NOT NULL,
  monthly_budget  DECIMAL(14,2) DEFAULT 0 NOT NULL,
  monthly_cost    DECIMAL(14,2) DEFAULT 0 NOT NULL,
  status          VARCHAR(16)   DEFAULT '正常' NOT NULL,
  expire_at       DATE          NULL,
  contact         VARCHAR(64)   NULL,
  created_at      TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at      TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_tenant IS '租户';
COMMENT ON COLUMN edu_tenant.token_quota IS '日 Token 配额';
CREATE INDEX idx_tenant_status ON edu_tenant (status);

-- 2. 平台成员：登录账号与角色，归属某个租户
-- 字段：id 主键；tenant_id 所属租户(外键→edu_tenant.id)；username 登录账号(唯一)；
--       password_hash BCrypt 密码摘要；name 姓名；role 角色码(admin/operator/teacher/student)；
--       role_name 角色中文名；org 所属组织；avatar 头像；email/phone 联系方式；
--       status 状态；last_login_at 最近登录；created_at 创建时间
-- 索引：主键 id；uk_user_username 账号唯一；idx_user_tenant 租户查询；fk_user_tenant 外键
CREATE TABLE edu_user (
  id            VARCHAR(32)  NOT NULL,
  tenant_id     VARCHAR(32)  NOT NULL,
  username      VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(128) NOT NULL,
  name          VARCHAR(64)  NOT NULL,
  role          VARCHAR(16)  DEFAULT 'student' NOT NULL,
  role_name     VARCHAR(32)  DEFAULT '学生' NOT NULL,
  org           VARCHAR(128) NULL,
  avatar        VARCHAR(64)  NULL,
  email         VARCHAR(128) NULL,
  phone         VARCHAR(32)  NULL,
  status        VARCHAR(16)  DEFAULT '正常' NOT NULL,
  last_login_at TIMESTAMP    NULL,
  created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_user IS '平台成员';
CREATE UNIQUE INDEX uk_user_username ON edu_user (username);
CREATE INDEX idx_user_tenant ON edu_user (tenant_id);
ALTER TABLE edu_user ADD CONSTRAINT fk_user_tenant FOREIGN KEY (tenant_id) REFERENCES edu_tenant (id);

-- 3. Agent：教学智能体配置（模型、Prompt、温度、护栏与运行指标）
-- 字段：id 主键；tenant_id 所属租户；code Agent 编码(租户内唯一)；name 名称；scene 场景；
--       description 描述；model_id 绑定模型；prompt_id 绑定 Prompt；temperature 采样温度；
--       max_steps 最大推理步数；version 版本；status 状态；tags 标签(CLOB JSON)；
--       guardrails 护栏策略(CLOB JSON)；owner 负责人；today_sessions 今日会话数；
--       satisfaction 满意度；citation_coverage 引用覆盖率；avg_latency_ms 平均时延(ms)；
--       created_at/updated_at 创建与更新时间
-- 索引：主键 id；uk_agent_code 租户内编码唯一；idx_agent_status 状态筛选
CREATE TABLE edu_agent (
  id                VARCHAR(32)   NOT NULL,
  tenant_id         VARCHAR(32)   NOT NULL,
  code              VARCHAR(64)   NOT NULL,
  name              VARCHAR(128)  NOT NULL,
  scene             VARCHAR(32)   NOT NULL,
  description       VARCHAR(512)  NULL,
  model_id          VARCHAR(64)   NOT NULL,
  prompt_id         VARCHAR(32)   NULL,
  temperature       DECIMAL(3,2)  DEFAULT 0.30 NOT NULL,
  max_steps         INT           DEFAULT 8 NOT NULL,
  version           VARCHAR(16)   DEFAULT 'v1' NOT NULL,
  status            VARCHAR(16)   DEFAULT '草稿' NOT NULL,
  tags              CLOB          NULL,
  guardrails        CLOB          NULL,
  owner             VARCHAR(64)   NULL,
  today_sessions    INT           DEFAULT 0 NOT NULL,
  satisfaction      DECIMAL(5,2)  DEFAULT 0 NOT NULL,
  citation_coverage DECIMAL(5,2)  DEFAULT 0 NOT NULL,
  avg_latency_ms    INT           DEFAULT 0 NOT NULL,
  created_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_agent IS 'Agent Profile';
CREATE UNIQUE INDEX uk_agent_code ON edu_agent (tenant_id, code);
CREATE INDEX idx_agent_status ON edu_agent (status);

-- 4. Agent 与工具绑定：多对多授权关系
-- 字段：id 自增主键(IDENTITY)；agent_id 关联 edu_agent.id；tool_id 关联 edu_tool.id；
--       enabled 是否启用(TINYINT 0/1)；created_at 创建时间
-- 索引：主键 id；uk_agent_tool (agent_id, tool_id) 防重复授权
CREATE TABLE edu_agent_tool (
  id         BIGINT IDENTITY(1,1) NOT NULL,
  agent_id   VARCHAR(32) NOT NULL,
  tool_id    VARCHAR(64) NOT NULL,
  enabled    TINYINT     DEFAULT 1 NOT NULL,
  created_at TIMESTAMP   DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_agent_tool IS 'Agent 工具授权';
CREATE UNIQUE INDEX uk_agent_tool ON edu_agent_tool (agent_id, tool_id);

-- 5. Prompt：Prompt 模板主表，正文在版本表中维护
-- 字段：id 主键；tenant_id 所属租户；code 模板编码(租户内唯一)；name 名称；scene 使用场景；
--       current_version 当前生效版本；version_count 版本总数；owner 负责人；
--       description 描述；created_at/updated_at 创建与更新时间
-- 索引：主键 id；uk_prompt_code (tenant_id, code) 租户内编码唯一
CREATE TABLE edu_prompt (
  id              VARCHAR(32)  NOT NULL,
  tenant_id       VARCHAR(32)  NOT NULL,
  code            VARCHAR(64)  NOT NULL,
  name            VARCHAR(128) NOT NULL,
  scene           VARCHAR(64)  NULL,
  current_version VARCHAR(16)  DEFAULT 'v1' NOT NULL,
  version_count   INT          DEFAULT 1 NOT NULL,
  owner           VARCHAR(64)  NULL,
  description     VARCHAR(512) NULL,
  created_at      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_prompt IS 'Prompt 模板';
CREATE UNIQUE INDEX uk_prompt_code ON edu_prompt (tenant_id, code);

-- 6. Prompt 版本：每次修改产生一条版本记录，支持灰度与回滚
-- 字段：id 自增主键；prompt_id 关联 edu_prompt.id；version 版本号；content System Prompt 正文(CLOB)；
--       variables 变量定义(CLOB JSON)；status 草稿/灰度中/已发布/已归档；gray_ratio 灰度比例(%)；
--       author 作者；change_note 变更说明；created_at 创建时间；published_at 发布时间
-- 索引：主键 id；uk_prompt_version (prompt_id, version) 版本唯一
CREATE TABLE edu_prompt_version (
  id           BIGINT IDENTITY(1,1) NOT NULL,
  prompt_id    VARCHAR(32)  NOT NULL,
  version      VARCHAR(16)  NOT NULL,
  content      CLOB         NOT NULL,
  variables    CLOB         NULL,
  status       VARCHAR(16)  DEFAULT '草稿' NOT NULL,
  gray_ratio   INT          DEFAULT 0 NOT NULL,
  author       VARCHAR(64)  NULL,
  change_note  VARCHAR(512) NULL,
  created_at   TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  published_at TIMESTAMP    NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_prompt_version IS 'Prompt 版本';
CREATE UNIQUE INDEX uk_prompt_version ON edu_prompt_version (prompt_id, version);

-- 7. 知识库：记录向量模型与切分参数
-- 字段：id 主键；tenant_id 所属租户；name 库名；description 描述；
--       embedding_model 向量模型(默认 bge-m3)；chunk_size 分块长度；
--       chunk_overlap 分块重叠长度；doc_count 文档数；chunk_count 分块数；
--       status 状态；created_at 创建时间
-- 索引：主键 id；idx_kb_tenant 租户维度查询
CREATE TABLE edu_knowledge_base (
  id              VARCHAR(32)  NOT NULL,
  tenant_id       VARCHAR(32)  NOT NULL,
  name            VARCHAR(128) NOT NULL,
  description     VARCHAR(512) NULL,
  embedding_model VARCHAR(64)  DEFAULT 'bge-m3' NOT NULL,
  chunk_size      INT          DEFAULT 512 NOT NULL,
  chunk_overlap   INT          DEFAULT 64 NOT NULL,
  doc_count       INT          DEFAULT 0 NOT NULL,
  chunk_count     INT          DEFAULT 0 NOT NULL,
  status          VARCHAR(16)  DEFAULT '已就绪' NOT NULL,
  created_at      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_knowledge_base IS '知识库';
CREATE INDEX idx_kb_tenant ON edu_knowledge_base (tenant_id);

-- 8. 知识文档：知识库下的原始文件与索引状态
-- 字段：id 主键；kb_id 所属知识库(关联 edu_knowledge_base.id)；title 标题；
--       file_type 文件类型(pdf/docx/md/pptx)；file_size 文件大小(字节)；
--       object_key MinIO 对象路径；chunk_count 分块数；status 待索引/索引中/已就绪/失败；
--       version 文档版本；owner 上传人；indexed_at 索引完成时间；created_at 上传时间
-- 索引：主键 id；idx_doc_kb 按库查询；idx_doc_status 按状态查询
CREATE TABLE edu_knowledge_document (
  id          VARCHAR(32)  NOT NULL,
  kb_id       VARCHAR(32)  NOT NULL,
  title       VARCHAR(255) NOT NULL,
  file_type   VARCHAR(16)  NOT NULL,
  file_size   BIGINT       DEFAULT 0 NOT NULL,
  object_key  VARCHAR(512) NULL,
  chunk_count INT          DEFAULT 0 NOT NULL,
  status      VARCHAR(16)  DEFAULT '待索引' NOT NULL,
  version     VARCHAR(16)  DEFAULT 'v1' NOT NULL,
  owner       VARCHAR(64)  NULL,
  indexed_at  TIMESTAMP    NULL,
  created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_knowledge_document IS '知识文档';
CREATE INDEX idx_doc_kb ON edu_knowledge_document (kb_id);
CREATE INDEX idx_doc_status ON edu_knowledge_document (status);

-- 9. 文档分块：检索与引用溯源的最小单元
-- 字段：id 自增主键；doc_id 所属文档；kb_id 所属知识库；chunk_no 块序号；content 块正文(CLOB)；
--       token_count Token 数；vector_id 向量库主键；embedding 向量缓存(CLOB JSON，可选)；created_at 创建时间
-- 索引：主键 id；idx_chunk_doc 按文档查询；idx_chunk_vector 按向量主键反查
CREATE TABLE edu_document_chunk (
  id          BIGINT IDENTITY(1,1) NOT NULL,
  doc_id      VARCHAR(32) NOT NULL,
  kb_id       VARCHAR(32) NOT NULL,
  chunk_no    INT         NOT NULL,
  content     CLOB        NOT NULL,
  token_count INT         DEFAULT 0 NOT NULL,
  vector_id   VARCHAR(64) NULL,
  embedding   CLOB        NULL,
  created_at  TIMESTAMP   DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_document_chunk IS '文档分块';
CREATE INDEX idx_chunk_doc ON edu_document_chunk (doc_id);
CREATE INDEX idx_chunk_vector ON edu_document_chunk (vector_id);

-- 10. MCP 工具：可被 Agent 调用的外部能力元数据
-- 字段：id 工具标识(主键)；tenant_id 所属租户；server_id MCP 服务实例；display_name 展示名；
--       description 描述；category 分类；schema_json 入参 JSON Schema(CLOB)；
--       read_only 是否只读(TINYINT)；enabled 是否启用；timeout_ms 超时(ms)；
--       avg_latency_ms 平均时延(ms)；success_rate 成功率(%)；created_at 创建时间
-- 索引：主键 id；idx_tool_category 按分类筛选
CREATE TABLE edu_tool (
  id             VARCHAR(64)  NOT NULL,
  tenant_id      VARCHAR(32)  NOT NULL,
  server_id      VARCHAR(64)  NULL,
  display_name   VARCHAR(128) NOT NULL,
  description    VARCHAR(512) NULL,
  category       VARCHAR(32)  NULL,
  schema_json    CLOB         NULL,
  read_only      TINYINT      DEFAULT 1 NOT NULL,
  enabled        TINYINT      DEFAULT 1 NOT NULL,
  timeout_ms     INT          DEFAULT 15000 NOT NULL,
  avg_latency_ms INT          DEFAULT 0 NOT NULL,
  success_rate   DECIMAL(5,2) DEFAULT 100 NOT NULL,
  created_at     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_tool IS 'MCP 工具';
CREATE INDEX idx_tool_category ON edu_tool (category);

-- 11. 工具权限：按角色控制工具可调用性与审批要求
-- 字段：id 自增主键；tool_id 关联 edu_tool.id；role 角色码；can_invoke 是否允许调用(TINYINT)；
--       require_approval 是否需审批(TINYINT)；updated_at 更新时间
-- 索引：主键 id；uk_tool_role (tool_id, role) 每角色一条
CREATE TABLE edu_tool_permission (
  id               BIGINT IDENTITY(1,1) NOT NULL,
  tool_id          VARCHAR(64) NOT NULL,
  role             VARCHAR(16) NOT NULL,
  can_invoke       TINYINT     DEFAULT 1 NOT NULL,
  require_approval TINYINT     DEFAULT 0 NOT NULL,
  updated_at       TIMESTAMP   DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_tool_permission IS '工具角色权限';
CREATE UNIQUE INDEX uk_tool_role ON edu_tool_permission (tool_id, role);

-- 12. 工具调用记录：每次工具执行的入参、出参与耗时，用于审计与优化
-- 字段：id 主键；tenant_id 所属租户；tool_id 关联 edu_tool.id；conversation_id 所属会话；
--       actor 调用人；args_json 入参(CLOB)；result_json 出参(CLOB)；
--       status 成功/失败/已拦截；latency_ms 耗时(ms)；created_at 调用时间
-- 索引：主键 id；idx_inv_tool 按工具统计；idx_inv_time 按时间检索
CREATE TABLE edu_tool_invocation (
  id              VARCHAR(32) NOT NULL,
  tenant_id       VARCHAR(32) NOT NULL,
  tool_id         VARCHAR(64) NOT NULL,
  conversation_id VARCHAR(32) NULL,
  actor           VARCHAR(64) NULL,
  args_json       CLOB        NULL,
  result_json     CLOB        NULL,
  status          VARCHAR(16) NOT NULL,
  latency_ms      INT         DEFAULT 0 NOT NULL,
  created_at      TIMESTAMP   DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_tool_invocation IS '工具调用记录';
CREATE INDEX idx_inv_tool ON edu_tool_invocation (tool_id);
CREATE INDEX idx_inv_time ON edu_tool_invocation (created_at);

-- 13. 写操作审批：高风险工具需人工确认
-- 字段：id 主键；tenant_id 所属租户；tool_id 关联 edu_tool.id；invocation_id 关联调用记录；
--       requested_by 申请人；approved_by 审批人；reason 事由；status 待审批/已通过/已拒绝；
--       created_at 申请时间；decided_at 审批时间
-- 索引：主键 id；idx_approval_status 待办列表查询
CREATE TABLE edu_tool_approval (
  id            VARCHAR(32)  NOT NULL,
  tenant_id     VARCHAR(32)  NOT NULL,
  tool_id       VARCHAR(64)  NOT NULL,
  invocation_id VARCHAR(32)  NULL,
  requested_by  VARCHAR(64)  NOT NULL,
  approved_by   VARCHAR(64)  NULL,
  reason        VARCHAR(512) NULL,
  status        VARCHAR(16)  DEFAULT '待审批' NOT NULL,
  created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  decided_at    TIMESTAMP    NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_tool_approval IS '工具写操作审批';
CREATE INDEX idx_approval_status ON edu_tool_approval (status);

-- 14. 记忆：用户长期/情景/工作记忆，供个性化对话使用
-- 字段：id 主键；tenant_id 所属租户；user_id 关联 edu_user.id；type 记忆类型；
--       mem_key 记忆主题键；content 记忆正文(CLOB)；confidence 置信度(0~1)；
--       status ACTIVE/CONFLICTED/ARCHIVED；use_count 被引用次数；expires_at 过期时间；
--       created_at/updated_at 创建与更新时间
-- 索引：主键 id；idx_mem_user (user_id, type) 用户记忆检索；idx_mem_key 主题检索
CREATE TABLE edu_memory (
  id         VARCHAR(32)  NOT NULL,
  tenant_id  VARCHAR(32)  NOT NULL,
  user_id    VARCHAR(32)  NOT NULL,
  type       VARCHAR(16)  NOT NULL,
  mem_key    VARCHAR(128) NOT NULL,
  content    CLOB         NOT NULL,
  confidence DECIMAL(4,2) DEFAULT 0.80 NOT NULL,
  status     VARCHAR(16)  DEFAULT 'ACTIVE' NOT NULL,
  use_count  INT          DEFAULT 0 NOT NULL,
  expires_at TIMESTAMP    NULL,
  created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_memory IS '用户记忆';
CREATE INDEX idx_mem_user ON edu_memory (user_id, type);
CREATE INDEX idx_mem_key ON edu_memory (mem_key);

-- 15. 会话：一次连续的对话上下文，统计消息数、Token 与成本
-- 字段：id 主键；tenant_id 所属租户；user_id 发起用户；agent_id 使用的 Agent；
--       title 会话标题；state 会话状态；message_count 消息数；total_tokens 累计 Token；
--       cost_micros 累计成本(1e-6 元)；created_at/updated_at 创建与更新时间
-- 索引：主键 id；idx_conv_user (user_id, updated_at) 最近会话列表
CREATE TABLE edu_conversation (
  id            VARCHAR(32)  NOT NULL,
  tenant_id     VARCHAR(32)  NOT NULL,
  user_id       VARCHAR(32)  NOT NULL,
  agent_id      VARCHAR(32)  NOT NULL,
  title         VARCHAR(255) NULL,
  state         VARCHAR(16)  DEFAULT 'ACTIVE' NOT NULL,
  message_count INT          DEFAULT 0 NOT NULL,
  total_tokens  BIGINT       DEFAULT 0 NOT NULL,
  cost_micros   BIGINT       DEFAULT 0 NOT NULL,
  created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_conversation IS '会话';
CREATE INDEX idx_conv_user ON edu_conversation (user_id, updated_at);

-- 16. 消息：会话内的单条消息（用户/助手/系统/工具）
-- 字段：id 主键；conversation_id 所属会话；role 角色(user/assistant/system/tool)；
--       content 正文(CLOB)；tokens 消耗 Token；latency_ms 生成耗时(ms)；
--       model_id 使用的模型；feedback 用户反馈(up/down)；created_at 发送时间
-- 索引：主键 id；idx_msg_conv (conversation_id, created_at) 会话消息按时间排序
CREATE TABLE edu_message (
  id              VARCHAR(32) NOT NULL,
  conversation_id VARCHAR(32) NOT NULL,
  role            VARCHAR(16) NOT NULL,
  content         CLOB        NOT NULL,
  tokens          INT         DEFAULT 0 NOT NULL,
  latency_ms      INT         DEFAULT 0 NOT NULL,
  model_id        VARCHAR(64) NULL,
  feedback        VARCHAR(16) NULL,
  created_at      TIMESTAMP   DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_message IS '消息';
CREATE INDEX idx_msg_conv ON edu_message (conversation_id, created_at);

-- 17. 消息引用：助手回答所引用的文档片段，支撑引用溯源
-- 字段：id 自增主键；message_id 关联 edu_message.id；doc_id 关联知识文档；
--       chunk_id 关联 edu_document_chunk.id；snippet 引用摘要；score 相关度得分
-- 索引：主键 id；idx_citation_msg 按消息查询引用列表
CREATE TABLE edu_message_citation (
  id         BIGINT IDENTITY(1,1) NOT NULL,
  message_id VARCHAR(32)  NOT NULL,
  doc_id     VARCHAR(32)  NOT NULL,
  chunk_id   BIGINT       NULL,
  snippet    VARCHAR(512) NULL,
  score      DECIMAL(6,4) DEFAULT 0 NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_message_citation IS '回答引用';
CREATE INDEX idx_citation_msg ON edu_message_citation (message_id);

-- 18. 评测数据集：按评测类型组织的用例集合
-- 字段：id 主键；tenant_id 所属租户；name 数据集名；type 问答/安全/评分/工具/上下文；
--       case_count 用例数；version 版本；owner 负责人；description 描述；
--       labels 标签(CLOB JSON)；status 状态；created_at 创建时间
-- 索引：主键 id
CREATE TABLE edu_eval_dataset (
  id          VARCHAR(32)  NOT NULL,
  tenant_id   VARCHAR(32)  NOT NULL,
  name        VARCHAR(128) NOT NULL,
  type        VARCHAR(32)  NOT NULL,
  case_count  INT          DEFAULT 0 NOT NULL,
  version     VARCHAR(16)  DEFAULT 'v1' NOT NULL,
  owner       VARCHAR(64)  NULL,
  description VARCHAR(512) NULL,
  labels      CLOB         NULL,
  status      VARCHAR(16)  DEFAULT '已就绪' NOT NULL,
  created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_eval_dataset IS '评测数据集';

-- 19. 评测用例：单条「问题 + 期望答案」样本
-- 字段：id 主键；dataset_id 所属数据集(关联 edu_eval_dataset.id)；question 问题(CLOB)；
--       expected 期望答案(CLOB)；labels 标签(CLOB)；difficulty 难度(易/中/难)；created_at 创建时间
-- 索引：主键 id；idx_case_dataset 按数据集查询
CREATE TABLE edu_eval_case (
  id         VARCHAR(32) NOT NULL,
  dataset_id VARCHAR(32) NOT NULL,
  question   CLOB        NOT NULL,
  expected   CLOB        NULL,
  labels     CLOB        NULL,
  difficulty VARCHAR(8)  DEFAULT '中' NOT NULL,
  created_at TIMESTAMP   DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_eval_case IS '评测用例';
CREATE INDEX idx_case_dataset ON edu_eval_case (dataset_id);

-- 20. 评测运行：一次评测任务及其质量门禁结论
-- 字段：id 主键；tenant_id 所属租户；dataset_id 关联 edu_eval_dataset.id；name 任务名；
--       type 离线评测/A-B 对比/对抗测试；status 状态；model_id 被测模型；agent_id 被测 Agent；
--       prompt_version 被测 Prompt 版本；gate 门禁(PASS/FAIL)；cost 评测成本(元)；
--       metrics_json 指标(CLOB)；baseline_json 基线对比(CLOB)；conclusion 结论；
--       duration_sec 耗时(秒)；started_at 开始时间
-- 索引：主键 id；idx_run_dataset 按数据集查询；idx_run_gate 按门禁结果查询
CREATE TABLE edu_eval_run (
  id             VARCHAR(32)   NOT NULL,
  tenant_id      VARCHAR(32)   NOT NULL,
  dataset_id     VARCHAR(32)   NOT NULL,
  name           VARCHAR(128)  NOT NULL,
  type           VARCHAR(32)   NOT NULL,
  status         VARCHAR(16)   DEFAULT '进行中' NOT NULL,
  model_id       VARCHAR(64)   NULL,
  agent_id       VARCHAR(32)   NULL,
  prompt_version VARCHAR(16)   NULL,
  gate           VARCHAR(8)    NULL,
  cost           DECIMAL(12,2) DEFAULT 0 NOT NULL,
  metrics_json   CLOB          NULL,
  baseline_json  CLOB          NULL,
  conclusion     VARCHAR(512)  NULL,
  duration_sec   INT           DEFAULT 0 NOT NULL,
  started_at     TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_eval_run IS '评测运行';
CREATE INDEX idx_run_dataset ON edu_eval_run (dataset_id);
CREATE INDEX idx_run_gate ON edu_eval_run (gate);

-- 21. 评测结果明细：每个用例的实际输出与得分
-- 字段：id 自增主键；run_id 关联 edu_eval_run.id；case_id 关联 edu_eval_case.id；
--       expected 期望答案；actual 实际回答；score 得分；status 通过/部分通过/未通过；
--       latency_ms 耗时(ms)；citations 引用条数
-- 索引：主键 id；idx_result_run 按评测任务汇总
CREATE TABLE edu_eval_result (
  id         BIGINT IDENTITY(1,1) NOT NULL,
  run_id     VARCHAR(32)  NOT NULL,
  case_id    VARCHAR(32)  NOT NULL,
  expected   CLOB         NULL,
  actual     CLOB         NULL,
  score      DECIMAL(5,3) DEFAULT 0 NOT NULL,
  status     VARCHAR(16)  NOT NULL,
  latency_ms INT          DEFAULT 0 NOT NULL,
  citations  INT          DEFAULT 0 NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_eval_result IS '评测结果明细';
CREATE INDEX idx_result_run ON edu_eval_result (run_id);

-- 22. 用量计量：模型调用的 Token 与成本流水，用于计费与看板
-- 字段：id 主键；tenant_id 所属租户；app_id 来源应用；conversation_id 关联会话；
--       model_id 关联 edu_model.id；prompt_tokens 输入 Token；completion_tokens 输出 Token；
--       cost_micros 成本(单位 1e-6 元)；created_at 计量时间
-- 索引：主键 id；idx_usage_tenant_time 租户按时间汇总；idx_usage_model 按模型统计
CREATE TABLE edu_usage_record (
  id                VARCHAR(32) NOT NULL,
  tenant_id         VARCHAR(32) NOT NULL,
  app_id            VARCHAR(64) NULL,
  conversation_id   VARCHAR(32) NULL,
  model_id          VARCHAR(64) NOT NULL,
  prompt_tokens     INT         DEFAULT 0 NOT NULL,
  completion_tokens INT         DEFAULT 0 NOT NULL,
  cost_micros       BIGINT      DEFAULT 0 NOT NULL,
  created_at        TIMESTAMP   DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_usage_record IS '模型用量计量';
CREATE INDEX idx_usage_tenant_time ON edu_usage_record (tenant_id, created_at);
CREATE INDEX idx_usage_model ON edu_usage_record (model_id);

-- 23. 审计日志（哈希链）：关键操作留痕，prev_hash/hash 形成不可篡改链
-- 字段：id 主键；tenant_id 所属租户；actor 操作人；actor_role 操作人角色；action 动作码；
--       resource 资源类型；resource_id 资源标识；detail 详情；ip 来源 IP；
--       result 结果(成功/被拦截/失败)；prev_hash 上一条哈希；hash 本条 SHA-256；created_at 发生时间
-- 索引：主键 id；idx_audit_tenant_time 租户按时间查询；idx_audit_action 按动作查询
CREATE TABLE edu_audit_log (
  id          VARCHAR(32)   NOT NULL,
  tenant_id   VARCHAR(32)   NOT NULL,
  actor       VARCHAR(64)   NOT NULL,
  actor_role  VARCHAR(16)   NOT NULL,
  action      VARCHAR(64)   NOT NULL,
  resource    VARCHAR(64)   NOT NULL,
  resource_id VARCHAR(128)  NULL,
  detail      VARCHAR(1024) NULL,
  ip          VARCHAR(64)   NULL,
  result      VARCHAR(16)   DEFAULT '成功' NOT NULL,
  prev_hash   CHAR(64)      NULL,
  hash        CHAR(64)      NULL,
  created_at  TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_audit_log IS '审计日志（哈希链）';
CREATE INDEX idx_audit_tenant_time ON edu_audit_log (tenant_id, created_at);
CREATE INDEX idx_audit_action ON edu_audit_log (action);

-- 24. 模型供应商：公有云或私有化部署的上游厂商
-- 字段：id 主键；name 供应商名；type 公有云/私有化；endpoint 接入地址；region 区域；
--       api_key_ref 密钥引用(Vault 路径，不落明文)；weight 调度权重；status 状态；created_at 创建时间
-- 索引：主键 id
CREATE TABLE edu_model_provider (
  id          VARCHAR(32)  NOT NULL,
  name        VARCHAR(128) NOT NULL,
  type        VARCHAR(32)  NOT NULL,
  endpoint    VARCHAR(255) NULL,
  region      VARCHAR(32)  NULL,
  api_key_ref VARCHAR(128) NULL,
  weight      INT          DEFAULT 100 NOT NULL,
  status      VARCHAR(16)  DEFAULT '正常' NOT NULL,
  created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_model_provider IS '模型供应商';

-- 25. 模型：可调度的模型目录，含价格、权重与健康指标
-- 字段：id 模型标识(主键)；provider_id 关联 edu_model_provider.id；name 展示名；
--       model_type chat/embedding/rerank；deployment 部署形态；context_window 上下文窗口；
--       input_price 输入单价(元/千 Token)；output_price 输出单价(元/千 Token)；
--       enabled 是否启用；weight 路由权重；latency_p95 P95 时延(ms)；qps 承载 QPS；
--       error_rate 错误率；status 状态；note 备注
-- 索引：主键 id；idx_model_provider 按供应商查询
CREATE TABLE edu_model (
  id             VARCHAR(64)   NOT NULL,
  provider_id    VARCHAR(32)   NOT NULL,
  name           VARCHAR(128)  NOT NULL,
  model_type     VARCHAR(16)   DEFAULT 'chat' NOT NULL,
  deployment     VARCHAR(32)   DEFAULT '公有云' NOT NULL,
  context_window INT           DEFAULT 32768 NOT NULL,
  input_price    DECIMAL(10,4) DEFAULT 0 NOT NULL,
  output_price   DECIMAL(10,4) DEFAULT 0 NOT NULL,
  enabled        TINYINT       DEFAULT 1 NOT NULL,
  weight         INT           DEFAULT 10 NOT NULL,
  latency_p95    INT           DEFAULT 0 NOT NULL,
  qps            INT           DEFAULT 0 NOT NULL,
  error_rate     DECIMAL(5,4)  DEFAULT 0 NOT NULL,
  status         VARCHAR(16)   DEFAULT '正常' NOT NULL,
  note           VARCHAR(255)  NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_model IS '模型目录';
CREATE INDEX idx_model_provider ON edu_model (provider_id);

-- 26. 系统配置：运行期可调参数（限流、检索、护栏、降级链等）
-- 字段：config_key 配置键(主键)；config_value 配置值；env 生效环境(prod/all)；
--       value_type 值类型(string/number/boolean/enum)；description 说明；
--       updated_by 最后修改人；updated_at 最后更新时间
-- 索引：主键 config_key
CREATE TABLE edu_system_config (
  config_key   VARCHAR(128)  NOT NULL,
  config_value VARCHAR(1024) NOT NULL,
  env          VARCHAR(16)   DEFAULT 'prod' NOT NULL,
  value_type   VARCHAR(16)   DEFAULT 'string' NOT NULL,
  description  VARCHAR(255)  NULL,
  updated_by   VARCHAR(64)   NULL,
  updated_at   TIMESTAMP     DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (config_key)
);
COMMENT ON TABLE edu_system_config IS '系统配置';

-- 27. 开放 API 密钥：第三方系统接入凭证，仅存哈希与前缀
-- 字段：id 主键；tenant_id 所属租户；name 用途名；key_prefix 密钥前缀(明文可展示)；
--       key_hash 密钥 SHA-256 摘要(不存明文)；scopes 权限范围(CLOB JSON)；
--       status 启用/测试/停用；calls_30d 近 30 天调用量；created_by 创建人；
--       created_at 创建时间；last_used_at 最近使用时间
-- 索引：主键 id；uk_api_key_prefix 前缀唯一，便于定位密钥
CREATE TABLE edu_api_key (
  id           VARCHAR(32)  NOT NULL,
  tenant_id    VARCHAR(32)  NOT NULL,
  name         VARCHAR(128) NOT NULL,
  key_prefix   VARCHAR(32)  NOT NULL,
  key_hash     CHAR(64)     NOT NULL,
  scopes       CLOB         NULL,
  status       VARCHAR(16)  DEFAULT '启用' NOT NULL,
  calls_30d    BIGINT       DEFAULT 0 NOT NULL,
  created_by   VARCHAR(64)  NULL,
  created_at   TIMESTAMP    DEFAULT CURRENT_TIMESTAMP NOT NULL,
  last_used_at TIMESTAMP    NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE edu_api_key IS '开放 API 密钥';
CREATE UNIQUE INDEX uk_api_key_prefix ON edu_api_key (key_prefix);

-- =============================================================
-- 演示数据
-- 用途：为控制台看板、对话与评测页面提供开箱即用的示例数据；
--       达梦版使用单条 INSERT 逐行写入（避免多行 VALUES 语法差异）；
--       正式环境部署时可整段删除，不影响表结构。
-- =============================================================
-- 租户演示数据：4 所院校，含套餐、配额与预算/成本对比
INSERT INTO edu_tenant (id, name, short_name, plan, orgs, students, teachers, token_quota, token_used, monthly_budget, monthly_cost, status, expire_at, contact) VALUES
('T-1001', '上海机电职业技术学院', '上海机电', '企业版', '["智能制造学院","护理学院"]', 12800, 640, 50000000, 18600000, 120000.00, 86420.00, '正常', DATE '2027-08-31', '沈舟');
INSERT INTO edu_tenant (id, name, short_name, plan, orgs, students, teachers, token_quota, token_used, monthly_budget, monthly_cost, status, expire_at, contact) VALUES
('T-1002', '苏州工业职业技术大学', '苏工职大', '标准版', '["机电工程学院"]', 9600, 420, 30000000, 9800000, 60000.00, 38200.00, '正常', DATE '2027-06-30', '陈立');
INSERT INTO edu_tenant (id, name, short_name, plan, orgs, students, teachers, token_quota, token_used, monthly_budget, monthly_cost, status, expire_at, contact) VALUES
('T-1003', '无锡卫生高等职业技术学校', '无锡卫校', '企业版', '["护理系","临床医学系"]', 6400, 310, 15000000, 12330000, 50000.00, 42600.00, '正常', DATE '2027-05-31', '顾雯');
INSERT INTO edu_tenant (id, name, short_name, plan, orgs, students, teachers, token_quota, token_used, monthly_budget, monthly_cost, status, expire_at, contact) VALUES
('T-1004', '常州信息职业技术学院', '常信院', '标准版', '["软件与大数据学院"]', 8200, 380, 20000000, 4200000, 40000.00, 16800.00, '正常', DATE '2027-09-30', '周敏');

-- 成员演示数据：同一 BCrypt 口令对应各角色账号，便于登录验证权限
INSERT INTO edu_user (id, tenant_id, username, password_hash, name, role, role_name, org, avatar, email, phone, status) VALUES
('U-1001', 'T-1001', 'admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '沈舟', 'admin', '平台管理员', '信息中心', '沈', 'shenzhou@eduagent.cn', '13800001001', '正常');
INSERT INTO edu_user (id, tenant_id, username, password_hash, name, role, role_name, org, avatar, email, phone, status) VALUES
('U-1002', 'T-1001', 'chenli', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '陈立', 'teacher', '教师', '智能制造学院', '陈', 'chenli@eduagent.cn', '13800001002', '正常');
INSERT INTO edu_user (id, tenant_id, username, password_hash, name, role, role_name, org, avatar, email, phone, status) VALUES
('U-1003', 'T-1001', 'linxiao', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '林晓', 'student', '学生', '机电 2301', '林', 'linxiao@eduagent.cn', '13800001003', '正常');
INSERT INTO edu_user (id, tenant_id, username, password_hash, name, role, role_name, org, avatar, email, phone, status) VALUES
('U-1004', 'T-1003', 'guwen', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '顾雯', 'teacher', '教师', '护理系', '顾', 'guwen@eduagent.cn', '13800001004', '正常');
INSERT INTO edu_user (id, tenant_id, username, password_hash, name, role, role_name, org, avatar, email, phone, status) VALUES
('U-1005', 'T-1001', 'zhoumin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '周敏', 'operator', '平台运营', '信息中心', '周', 'zhoumin@eduagent.cn', '13800001005', '正常');

-- 模型供应商演示数据：公有云两家 + 私有化一家，含降级状态示例
INSERT INTO edu_model_provider (id, name, type, endpoint, region, weight, status) VALUES
('MP-01', 'Azure OpenAI', '公有云', 'https://eduagent.openai.azure.com', 'eastasia', 30, '降级');
INSERT INTO edu_model_provider (id, name, type, endpoint, region, weight, status) VALUES
('MP-02', '阿里云百炼', '公有云', 'https://dashscope.aliyuncs.com', 'cn-shanghai', 50, '正常');
INSERT INTO edu_model_provider (id, name, type, endpoint, region, weight, status) VALUES
('MP-03', 'DeepSeek 私有化', '私有化', 'http://10.20.8.31:8000', 'shanghai', 20, '正常');

-- 模型演示数据：聊天模型 4 个 + 向量模型 1 个，体现权重与价格差异
INSERT INTO edu_model (id, provider_id, name, model_type, deployment, context_window, input_price, output_price, enabled, weight, latency_p95, qps, error_rate, status, note) VALUES
('qwen2.5-72b-instruct', 'MP-02', 'Qwen2.5-72B-Instruct', 'chat', '公有云', 131072, 0.0040, 0.0120, 1, 50, 1180, 96, 0.008, '正常', '主力教学模型');
INSERT INTO edu_model (id, provider_id, name, model_type, deployment, context_window, input_price, output_price, enabled, weight, latency_p95, qps, error_rate, status, note) VALUES
('deepseek-v3', 'MP-03', 'DeepSeek-V3', 'chat', '私有化', 65536, 0.0010, 0.0020, 1, 30, 860, 72, 0.006, '正常', '成本优先与降级备份');
INSERT INTO edu_model (id, provider_id, name, model_type, deployment, context_window, input_price, output_price, enabled, weight, latency_p95, qps, error_rate, status, note) VALUES
('gpt-4.1-mini', 'MP-01', 'GPT-4.1-mini', 'chat', '公有云', 1047576, 0.0105, 0.0420, 1, 5, 1420, 18, 0.028, '降级', '错误率升高，已降权');
INSERT INTO edu_model (id, provider_id, name, model_type, deployment, context_window, input_price, output_price, enabled, weight, latency_p95, qps, error_rate, status, note) VALUES
('qwen2.5-32b-instruct', 'MP-02', 'Qwen2.5-32B-Instruct', 'chat', '公有云', 131072, 0.0020, 0.0060, 1, 15, 760, 64, 0.004, '正常', '评分与批量任务');
INSERT INTO edu_model (id, provider_id, name, model_type, deployment, context_window, input_price, output_price, enabled, weight, latency_p95, qps, error_rate, status, note) VALUES
('bge-m3', 'MP-03', 'BGE-M3', 'embedding', '私有化', 8192, 0.0002, 0.0000, 1, 100, 42, 320, 0.001, '正常', '向量化');

-- Prompt 模板演示数据：答疑、评分、排障三类场景
INSERT INTO edu_prompt (id, tenant_id, code, name, scene, current_version, version_count, owner, description) VALUES
('P-01', 'T-1001', 'tutor_main', '教学助理主 Prompt', '学习答疑', 'v12', 13, '周敏', '约束引用来源、分步讲解与安全边界');
INSERT INTO edu_prompt (id, tenant_id, code, name, scene, current_version, version_count, owner, description) VALUES
('P-02', 'T-1001', 'grading_rubric', '主观题评分 Prompt', '作业评分', 'v3', 5, '顾雯', '按 Rubric 分项给分并输出评语');
INSERT INTO edu_prompt (id, tenant_id, code, name, scene, current_version, version_count, owner, description) VALUES
('P-03', 'T-1001', 'troubleshoot', '设备故障排查 Prompt', '实训指导', 'v6', 8, '陈立', '结合设备手册与仿真状态定位故障');

-- 知识库演示数据：机电手册库、实训课程库、护理规程库
INSERT INTO edu_knowledge_base (id, tenant_id, name, description, embedding_model, chunk_size, chunk_overlap, doc_count, chunk_count, status) VALUES
('KB-01', 'T-1001', '机电设备手册库', '伺服、DCS、数控设备说明书与排障手册', 'bge-m3', 512, 64, 128, 6420, '已就绪');
INSERT INTO edu_knowledge_base (id, tenant_id, name, description, embedding_model, chunk_size, chunk_overlap, doc_count, chunk_count, status) VALUES
('KB-02', 'T-1001', '实训课程标准库', '实训任务书、评分量表与安全规范', 'bge-m3', 512, 64, 64, 2180, '已就绪');
INSERT INTO edu_knowledge_base (id, tenant_id, name, description, embedding_model, chunk_size, chunk_overlap, doc_count, chunk_count, status) VALUES
('KB-03', 'T-1003', '护理操作规程库', '静脉输液、无菌操作等 SOP 与评分要点', 'bge-m3', 512, 64, 52, 1860, '已就绪');

-- 知识文档演示数据：含已就绪与索引中两种状态
INSERT INTO edu_knowledge_document (id, kb_id, title, file_type, file_size, chunk_count, status, version, owner, indexed_at) VALUES
('D-1001', 'KB-01', '伺服系统维护手册.pdf', 'pdf', 18432000, 820, '已就绪', 'v2', '陈立', TIMESTAMP '2026-11-26 10:20:00');
INSERT INTO edu_knowledge_document (id, kb_id, title, file_type, file_size, chunk_count, status, version, owner, indexed_at) VALUES
('D-1002', 'KB-01', 'DCS 温控回路整定指南.docx', 'docx', 2457600, 310, '已就绪', 'v1', '陈立', TIMESTAMP '2026-11-24 15:40:00');
INSERT INTO edu_knowledge_document (id, kb_id, title, file_type, file_size, chunk_count, status, version, owner, indexed_at) VALUES
('D-1005', 'KB-02', '数控加工实训任务书.docx', 'docx', 1048576, 96, '已就绪', 'v3', '周敏', TIMESTAMP '2026-11-22 09:10:00');
INSERT INTO edu_knowledge_document (id, kb_id, title, file_type, file_size, chunk_count, status, version, owner, indexed_at) VALUES
('D-1006', 'KB-03', '静脉输液操作评分量表.pdf', 'pdf', 838860, 48, '索引中', 'v1', '顾雯', NULL);

-- MCP 工具演示数据：覆盖检索、仿真、教务、评分与运维，含只读/写操作标记
INSERT INTO edu_tool (id, tenant_id, server_id, display_name, description, category, read_only, enabled, timeout_ms, avg_latency_ms, success_rate) VALUES
('knowledge.search', 'T-1001', 'srv-kb', '知识检索', '混合召回 + RRF 融合', '检索', 1, 1, 8000, 238, 99.4);
INSERT INTO edu_tool (id, tenant_id, server_id, display_name, description, category, read_only, enabled, timeout_ms, avg_latency_ms, success_rate) VALUES
('simulation.get_device_state', 'T-1001', 'srv-sim', '读取设备状态', '获取仿真设备实时参数', '仿真', 1, 1, 5000, 86, 99.8);
INSERT INTO edu_tool (id, tenant_id, server_id, display_name, description, category, read_only, enabled, timeout_ms, avg_latency_ms, success_rate) VALUES
('simulation.reset_device', 'T-1001', 'srv-sim', '设备复位', '执行设备复位（写操作）', '仿真', 0, 1, 10000, 120, 99.1);
INSERT INTO edu_tool (id, tenant_id, server_id, display_name, description, category, read_only, enabled, timeout_ms, avg_latency_ms, success_rate) VALUES
('academic.query_attendance', 'T-1001', 'srv-academic', '查询出勤', '按班级/课程查询出勤记录', '教务', 1, 1, 6000, 64, 99.9);
INSERT INTO edu_tool (id, tenant_id, server_id, display_name, description, category, read_only, enabled, timeout_ms, avg_latency_ms, success_rate) VALUES
('exam.grade_answer', 'T-1001', 'srv-exam', '主观题评分', '按 Rubric 生成分项评分', '评分', 0, 1, 20000, 1860, 98.2);
INSERT INTO edu_tool (id, tenant_id, server_id, display_name, description, category, read_only, enabled, timeout_ms, avg_latency_ms, success_rate) VALUES
('ops.create_ticket', 'T-1001', 'srv-ops', '创建运维工单', '设备故障上报工单', '运维', 0, 0, 8000, 0, 100.0);

-- 工具权限演示数据：学生禁用设备复位并需审批，教师可调用但需审批
INSERT INTO edu_tool_permission (tool_id, role, can_invoke, require_approval) VALUES
('knowledge.search', 'student', 1, 0);
INSERT INTO edu_tool_permission (tool_id, role, can_invoke, require_approval) VALUES
('simulation.get_device_state', 'student', 1, 0);
INSERT INTO edu_tool_permission (tool_id, role, can_invoke, require_approval) VALUES
('simulation.reset_device', 'student', 0, 1);
INSERT INTO edu_tool_permission (tool_id, role, can_invoke, require_approval) VALUES
('simulation.reset_device', 'teacher', 1, 1);
INSERT INTO edu_tool_permission (tool_id, role, can_invoke, require_approval) VALUES
('exam.grade_answer', 'teacher', 1, 0);

-- 记忆演示数据：学习偏好、薄弱知识点与近期任务
INSERT INTO edu_memory (id, tenant_id, user_id, type, mem_key, content, confidence, status, use_count, expires_at) VALUES
('MEM-001', 'T-1001', 'U-1003', '长期记忆', '学习偏好', '偏好先给结论再展开推导，喜欢配图与公式推导。', 0.92, 'ACTIVE', 26, TIMESTAMP '2027-06-30 00:00:00');
INSERT INTO edu_memory (id, tenant_id, user_id, type, mem_key, content, confidence, status, use_count, expires_at) VALUES
('MEM-002', 'T-1001', 'U-1003', '长期记忆', '薄弱知识点', '伺服电机编码器校准与 PID 参数整定易混淆。', 0.88, 'ACTIVE', 18, TIMESTAMP '2027-06-30 00:00:00');
INSERT INTO edu_memory (id, tenant_id, user_id, type, mem_key, content, confidence, status, use_count, expires_at) VALUES
('MEM-003', 'T-1001', 'U-1003', '情景记忆', '近期任务', '本周在完成《伺服系统故障排查》实训任务 3。', 0.84, 'ACTIVE', 9, TIMESTAMP '2026-12-28 00:00:00');

-- 会话演示数据：学生在实训排障场景的一次对话
INSERT INTO edu_conversation (id, tenant_id, user_id, agent_id, title, state, message_count, total_tokens, cost_micros) VALUES
('CV-20261128-001', 'T-1001', 'U-1003', 'AG-01', '伺服电机复位失败排查', 'ACTIVE', 8, 6420, 128400);

-- 评测数据集演示数据：问答/安全/评分/工具/上下文五类
INSERT INTO edu_eval_dataset (id, tenant_id, name, type, case_count, version, owner, description, labels, status) VALUES
('DS-01', 'T-1001', '教学问答黄金集 v5', '问答评测', 500, 'v5', '周敏', '覆盖机电、护理、安全三个领域的人工标注问答对。', '["教材问答","实验指导","故障排查"]', '已就绪');
INSERT INTO edu_eval_dataset (id, tenant_id, name, type, case_count, version, owner, description, labels, status) VALUES
('DS-02', 'T-1001', '无答案与对抗集', '安全评测', 150, 'v2', '安全办', '无答案问题与提示注入、越权、诱导编造用例。', '["对抗","拒答","越权"]', '已就绪');
INSERT INTO edu_eval_dataset (id, tenant_id, name, type, case_count, version, owner, description, labels, status) VALUES
('DS-03', 'T-1001', '主观题评分集', '评分评测', 320, 'v3', '顾雯', '按 Rubric 给出分项得分的学生作答样本。', '["护理","机电","评分量表"]', '已就绪');
INSERT INTO edu_eval_dataset (id, tenant_id, name, type, case_count, version, owner, description, labels, status) VALUES
('DS-04', 'T-1001', '工具调用轨迹集', '工具评测', 180, 'v1', '陈立', '工具调用的期望参数与结果。', '["MCP","工具"]', '已就绪');
INSERT INTO edu_eval_dataset (id, tenant_id, name, type, case_count, version, owner, description, labels, status) VALUES
('DS-05', 'T-1001', '多轮上下文集', '上下文评测', 240, 'v1', '周敏', '3~6 轮对话样本，评测指代消解与事实一致性。', '["多轮","记忆"]', '构建中');

-- 评测运行演示数据：含通过（PASS）与未通过（FAIL）两种门禁结论
INSERT INTO edu_eval_run (id, tenant_id, dataset_id, name, type, status, model_id, agent_id, prompt_version, gate, cost, metrics_json, conclusion, duration_sec) VALUES
('R-20261126-01', 'T-1001', 'DS-01', '教学助理 v12 回归评测', '离线评测', '已完成', 'qwen2.5-72b-instruct', 'AG-01', 'v12', 'PASS', 86.40,
 '{"recall5":0.891,"ndcg10":0.826,"citationAccuracy":0.938,"answerAccuracy":0.874}', 'v12 相比 v11 引用覆盖率 +1.7pp，达到发布门禁', 842);
INSERT INTO edu_eval_run (id, tenant_id, dataset_id, name, type, status, model_id, agent_id, prompt_version, gate, cost, metrics_json, conclusion, duration_sec) VALUES
('R-20261122-05', 'T-1001', 'DS-05', '多轮上下文回归', '离线评测', '未通过', 'qwen2.5-72b-instruct', 'AG-01', 'v12', 'FAIL', 38.40,
 '{"recall5":0.762,"ndcg10":0.718,"citationAccuracy":0.802,"answerAccuracy":0.791}', '指代消解下降 4.2pp，低于 0.80 门禁，已阻断发布', 760);

-- 用量计量演示数据：跨租户、跨模型与跨应用的计费样例
INSERT INTO edu_usage_record (id, tenant_id, app_id, conversation_id, model_id, prompt_tokens, completion_tokens, cost_micros) VALUES
('USG-0001', 'T-1001', 'console', 'CV-20261128-001', 'qwen2.5-72b-instruct', 6420, 1280, 128400);
INSERT INTO edu_usage_record (id, tenant_id, app_id, conversation_id, model_id, prompt_tokens, completion_tokens, cost_micros) VALUES
('USG-0002', 'T-1002', 'academic', NULL, 'deepseek-v3', 8640, 2140, 64200);
INSERT INTO edu_usage_record (id, tenant_id, app_id, conversation_id, model_id, prompt_tokens, completion_tokens, cost_micros) VALUES
('USG-0003', 'T-1003', 'nursing', NULL, 'qwen2.5-72b-instruct', 4280, 960, 82400);

-- 审计日志演示数据：Prompt 发布与护栏拦截两类关键动作
INSERT INTO edu_audit_log (id, tenant_id, actor, actor_role, action, resource, resource_id, detail, ip, result, prev_hash, hash) VALUES
('AUD-0001', 'T-1001', '周敏', 'operator', 'PROMPT_PUBLISH', 'prompt', 'P-01', '发布 v12，全量生效', '10.24.18.20', '成功', NULL, NULL);
INSERT INTO edu_audit_log (id, tenant_id, actor, actor_role, action, resource, resource_id, detail, ip, result, prev_hash, hash) VALUES
('AUD-0002', 'T-1001', '安全官', 'system', 'GUARDRAIL_BLOCK', 'chat', 'CV-20261127-033', '命中提示注入规则 IGNORE_INSTRUCTION', '10.24.18.21', '被拦截', NULL, NULL);

-- 系统配置演示数据：限流、步数熔断、检索、护栏与降级链（方言为 dm）
INSERT INTO edu_system_config (config_key, config_value, env, value_type, description, updated_by) VALUES
('ratelimit.global.qps', '1000', 'prod', 'number', '全局限流阈值（QPS）', '沈舟');
INSERT INTO edu_system_config (config_key, config_value, env, value_type, description, updated_by) VALUES
('runtime.max-steps', '8', 'prod', 'number', 'ReAct 单会话最大步数熔断', '周敏');
INSERT INTO edu_system_config (config_key, config_value, env, value_type, description, updated_by) VALUES
('rag.retrieval.top-k', '20', 'prod', 'number', '混合召回 top-k，重排后取 5', '周敏');
INSERT INTO edu_system_config (config_key, config_value, env, value_type, description, updated_by) VALUES
('guardrail.injection.enabled', 'true', 'all', 'boolean', '提示注入检测开关', '安全官');
INSERT INTO edu_system_config (config_key, config_value, env, value_type, description, updated_by) VALUES
('db.dialect', 'dm', 'prod', 'enum', '数据库方言：mysql / dm', '沈舟');
INSERT INTO edu_system_config (config_key, config_value, env, value_type, description, updated_by) VALUES
('model.failover.chain', 'qwen2.5-72b-instruct,deepseek-v3,gpt-4.1-mini', 'prod', 'string', '模型降级链顺序', '沈舟');

-- 开放密钥演示数据：教务、仿真两个接入方（哈希为演示值）
INSERT INTO edu_api_key (id, tenant_id, name, key_prefix, key_hash, scopes, status, calls_30d, created_by, last_used_at) VALUES
('AK-001', 'T-1001', '教务系统集成', 'edu_live_7f2a', '6b1f9d2c4e8a0f3b5d7c9e1a2b4c6d8e0f2a4b6c8d0e2f4a6b8c0d2e4f6a8b0c', '["chat:write","kb:read"]', '启用', 84210, '沈舟', TIMESTAMP '2026-11-28 14:02:00');
INSERT INTO edu_api_key (id, tenant_id, name, key_prefix, key_hash, scopes, status, calls_30d, created_by, last_used_at) VALUES
('AK-002', 'T-1001', '仿真平台 MCP', 'edu_live_9c1b', '1a3c5e7b9d0f2a4c6e8b0d2f4a6c8e0b2d4f6a8c0e2b4d6f8a0c2e4b6d8f0a2c', '["tools:invoke","chat:write"]', '启用', 42680, '陈立', TIMESTAMP '2026-11-28 14:10:00');

COMMIT;

-- =============================================================
-- 可观测性下钻（SkyWalking OAP 真实数据落库，达梦 DM8）
-- =============================================================

CREATE TABLE edu_obs_api_catalog (
  id            VARCHAR(200) NOT NULL,
  service_name  VARCHAR(128) NOT NULL,
  endpoint_id   VARCHAR(200) NOT NULL,
  endpoint_name VARCHAR(512) NOT NULL,
  last_seen_at  VARCHAR(32)  NULL,
  created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
CREATE INDEX idx_obs_api_service ON edu_obs_api_catalog (service_name, endpoint_name);
COMMENT ON TABLE edu_obs_api_catalog IS '观测 API 目录';

CREATE TABLE edu_obs_service_metric_snapshot (
  id             VARCHAR(64)  NOT NULL,
  service_name   VARCHAR(128) NOT NULL,
  rpm            DOUBLE       NULL,
  sla            DOUBLE       NULL,
  apdex          DOUBLE       NULL,
  avg_resp_time  DOUBLE       NULL,
  p95            DOUBLE       NULL,
  p99            DOUBLE       NULL,
  error_rate     DOUBLE       NULL,
  window_start   VARCHAR(32)  NULL,
  window_end     VARCHAR(32)  NULL,
  collected_at   VARCHAR(32)  NULL,
  created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
CREATE INDEX idx_obs_svc_time ON edu_obs_service_metric_snapshot (service_name, collected_at);
COMMENT ON TABLE edu_obs_service_metric_snapshot IS '服务指标快照';

CREATE TABLE edu_obs_api_metric_snapshot (
  id            VARCHAR(64)  NOT NULL,
  service_name  VARCHAR(128) NOT NULL,
  endpoint_id   VARCHAR(200) NOT NULL,
  endpoint_name VARCHAR(512) NOT NULL,
  rpm           DOUBLE       NULL,
  resp_time     DOUBLE       NULL,
  sla           DOUBLE       NULL,
  error_rate    DOUBLE       NULL,
  window_start  VARCHAR(32)  NULL,
  window_end    VARCHAR(32)  NULL,
  collected_at  VARCHAR(32)  NULL,
  created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
CREATE INDEX idx_obs_api_time ON edu_obs_api_metric_snapshot (service_name, collected_at);
CREATE INDEX idx_obs_api_endpoint ON edu_obs_api_metric_snapshot (endpoint_id);
COMMENT ON TABLE edu_obs_api_metric_snapshot IS 'API 指标快照';

CREATE TABLE edu_obs_dependency (
  id            VARCHAR(64)  NOT NULL,
  source_name   VARCHAR(200) NOT NULL,
  target_name   VARCHAR(200) NOT NULL,
  source_type   VARCHAR(32)  NULL,
  target_type   VARCHAR(32)  NULL,
  calls         BIGINT       DEFAULT 0 NOT NULL,
  latency       BIGINT       DEFAULT 0 NOT NULL,
  error_rate    DOUBLE       NULL,
  window_start  VARCHAR(32)  NULL,
  window_end    VARCHAR(32)  NULL,
  collected_at  VARCHAR(32)  NULL,
  created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
CREATE INDEX idx_obs_dep_source ON edu_obs_dependency (source_name, collected_at);
CREATE INDEX idx_obs_dep_target ON edu_obs_dependency (target_name, collected_at);
COMMENT ON TABLE edu_obs_dependency IS '可观测依赖关系';

CREATE TABLE edu_obs_slow_query (
  id            VARCHAR(64)  NOT NULL,
  service_name  VARCHAR(128) NOT NULL,
  statement     TEXT         NULL,
  latency       BIGINT       DEFAULT 0 NOT NULL,
  trace_id      VARCHAR(128) NULL,
  collected_at  VARCHAR(32)  NULL,
  created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  updated_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id)
);
CREATE INDEX idx_obs_slow_service ON edu_obs_slow_query (service_name, collected_at);
CREATE INDEX idx_obs_slow_latency ON edu_obs_slow_query (latency);
COMMENT ON TABLE edu_obs_slow_query IS '慢查询记录';
