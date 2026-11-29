-- =============================================================
-- 教育 AI Agent 平台 - 教学模块表结构（MySQL 5.7+）
-- 字符集统一 utf8mb4_general_ci
-- 覆盖：班级、学生、知识点、知识点关系、掌握度周快照、干预方案、
--       实训场景、实训会话、教案、试卷、试题、批改结果、学习路径、路径阶段
-- =============================================================

-- 教学课程表
CREATE TABLE IF NOT EXISTS teaching_course (
    id VARCHAR(64) NOT NULL COMMENT '课程 ID',
    name VARCHAR(128) NOT NULL COMMENT '课程名称',
    classes VARCHAR(255) DEFAULT NULL COMMENT '授课班级',
    chapters INT DEFAULT 0 COMMENT '章节数',
    focus VARCHAR(255) DEFAULT NULL COMMENT '当前教学重点',
    sort_order INT DEFAULT 0 COMMENT '排序号',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学课程表';

-- 教学班级表
CREATE TABLE IF NOT EXISTS teaching_class (
    id VARCHAR(64) NOT NULL COMMENT '班级 ID',
    name VARCHAR(128) NOT NULL COMMENT '班级名称',
    grade VARCHAR(32) DEFAULT NULL COMMENT '年级',
    student_count INT DEFAULT 0 COMMENT '班级人数',
    teacher VARCHAR(64) DEFAULT NULL COMMENT '任课教师',
    term VARCHAR(32) DEFAULT NULL COMMENT '学期',
    room VARCHAR(64) DEFAULT NULL COMMENT '实训场地',
    sort_order INT DEFAULT 0 COMMENT '排序号',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学班级表';

-- 教学学生表
CREATE TABLE IF NOT EXISTS teaching_student (
    id VARCHAR(64) NOT NULL COMMENT '学生 ID',
    name VARCHAR(64) NOT NULL COMMENT '学生姓名',
    class_id VARCHAR(64) DEFAULT NULL COMMENT '班级 ID',
    class_name VARCHAR(128) DEFAULT NULL COMMENT '班级名称',
    mastery DECIMAL(5,2) DEFAULT 0.00 COMMENT '当前掌握度',
    risk_reason VARCHAR(255) DEFAULT NULL COMMENT '预警原因',
    last_active VARCHAR(32) DEFAULT NULL COMMENT '最近活跃时间',
    target_position VARCHAR(64) DEFAULT NULL COMMENT '目标岗位',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_teaching_student_class (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学学生表';

-- 知识点表
CREATE TABLE IF NOT EXISTS teaching_knowledge_point (
    id VARCHAR(64) NOT NULL COMMENT '知识点 ID',
    name VARCHAR(128) NOT NULL COMMENT '知识点名称',
    node_type VARCHAR(16) DEFAULT NULL COMMENT '节点类型：course / unit / skill',
    pos_x DECIMAL(6,2) DEFAULT 0.00 COMMENT '图谱横坐标',
    pos_y DECIMAL(6,2) DEFAULT 0.00 COMMENT '图谱纵坐标',
    heat_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否参与热力图：0 否、1 是',
    heat_order INT DEFAULT 0 COMMENT '热力图列顺序',
    graph_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否参与知识图谱：0 否、1 是',
    node_order INT DEFAULT 0 COMMENT '图谱节点顺序',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='知识点表';

-- 知识点关系表
CREATE TABLE IF NOT EXISTS knowledge_point_relation (
    id VARCHAR(64) NOT NULL COMMENT '关系 ID',
    source_id VARCHAR(64) NOT NULL COMMENT '起点知识点 ID',
    target_id VARCHAR(64) NOT NULL COMMENT '终点知识点 ID',
    relation_label VARCHAR(32) DEFAULT NULL COMMENT '关系标签：包含 / 前置 / 关联 / 约束',
    sort_order INT DEFAULT 0 COMMENT '绘制顺序',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_kp_relation_source (source_id),
    KEY idx_kp_relation_target (target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='知识点关系表';

-- 掌握度周快照表
CREATE TABLE IF NOT EXISTS mastery_record (
    id VARCHAR(64) NOT NULL COMMENT '快照 ID',
    week_label VARCHAR(16) DEFAULT NULL COMMENT '周标签（MM-dd）',
    week_start DATE DEFAULT NULL COMMENT '周起始日期',
    week_index INT DEFAULT 0 COMMENT '周序号',
    class_id VARCHAR(64) NOT NULL COMMENT '班级 ID',
    class_name VARCHAR(128) DEFAULT NULL COMMENT '班级名称',
    knowledge_point_id VARCHAR(64) NOT NULL COMMENT '知识点 ID',
    knowledge_point_name VARCHAR(128) DEFAULT NULL COMMENT '知识点名称',
    mastery DECIMAL(5,2) DEFAULT 0.00 COMMENT '平均掌握度',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_mastery_week (week_index),
    KEY idx_mastery_class (class_id, week_index),
    KEY idx_mastery_point (knowledge_point_id, week_index)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='掌握度周快照表';

-- 教学干预方案表
CREATE TABLE IF NOT EXISTS intervention_plan (
    id VARCHAR(64) NOT NULL COMMENT '方案 ID',
    target_name VARCHAR(128) DEFAULT NULL COMMENT '目标班级',
    focus VARCHAR(128) DEFAULT NULL COMMENT '聚焦知识点',
    title VARCHAR(255) DEFAULT NULL COMMENT '方案标题',
    summary VARCHAR(1024) DEFAULT NULL COMMENT '方案摘要',
    steps_json TEXT COMMENT '步骤明细 JSON',
    expected_mastery VARCHAR(16) DEFAULT NULL COMMENT '预期掌握度提升',
    expected_risk VARCHAR(16) DEFAULT NULL COMMENT '预期预警人数变化',
    expected_hours VARCHAR(16) DEFAULT NULL COMMENT '预期投入课时',
    generated_at VARCHAR(32) DEFAULT NULL COMMENT '生成时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学干预方案表';

-- 实训场景表
CREATE TABLE IF NOT EXISTS training_scenario (
    id VARCHAR(64) NOT NULL COMMENT '场景 ID',
    title VARCHAR(255) NOT NULL COMMENT '场景标题',
    role_name VARCHAR(64) DEFAULT NULL COMMENT '学员扮演角色',
    scene VARCHAR(128) DEFAULT NULL COMMENT '实训地点',
    background VARCHAR(1024) DEFAULT NULL COMMENT '场景背景',
    difficulty VARCHAR(16) DEFAULT NULL COMMENT '难度：入门 / 进阶',
    minutes INT DEFAULT 0 COMMENT '预计时长（分钟）',
    skills VARCHAR(255) DEFAULT NULL COMMENT '考察技能，英文逗号分隔',
    opening VARCHAR(1024) DEFAULT NULL COMMENT '对方开场白',
    steps_json TEXT COMMENT '分步对话 JSON',
    rubric_json TEXT COMMENT '评分量表 JSON',
    sort_order INT DEFAULT 0 COMMENT '排序号',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='实训场景表';

-- 实训会话表
CREATE TABLE IF NOT EXISTS training_session (
    id VARCHAR(64) NOT NULL COMMENT '会话 ID',
    scenario_id VARCHAR(64) DEFAULT NULL COMMENT '场景 ID',
    scenario_title VARCHAR(255) DEFAULT NULL COMMENT '场景标题',
    student_name VARCHAR(64) DEFAULT NULL COMMENT '学员姓名',
    class_name VARCHAR(128) DEFAULT NULL COMMENT '学员班级',
    score INT DEFAULT 0 COMMENT '总分',
    level VARCHAR(16) DEFAULT NULL COMMENT '等级',
    pass_flag TINYINT NOT NULL DEFAULT 0 COMMENT '是否通过：0 否、1 是',
    round_count INT DEFAULT 0 COMMENT '对话轮次',
    dimensions_json TEXT COMMENT '维度得分 JSON',
    strengths_json TEXT COMMENT '优势项 JSON',
    improvements_json TEXT COMMENT '改进项 JSON',
    suggestion VARCHAR(1024) DEFAULT NULL COMMENT '综合建议',
    evaluated_at VARCHAR(32) DEFAULT NULL COMMENT '评测时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_training_session_scenario (scenario_id),
    KEY idx_training_session_student (student_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='实训会话表';

-- 教案表
CREATE TABLE IF NOT EXISTS lesson_plan (
    id VARCHAR(64) NOT NULL COMMENT '教案 ID',
    title VARCHAR(255) NOT NULL COMMENT '教案标题',
    template VARCHAR(64) DEFAULT NULL COMMENT '教学模板',
    class_name VARCHAR(128) DEFAULT NULL COMMENT '授课班级',
    minutes INT DEFAULT 0 COMMENT '课时（分钟）',
    course VARCHAR(128) DEFAULT NULL COMMENT '课程',
    topic VARCHAR(255) DEFAULT NULL COMMENT '教学主题',
    focus VARCHAR(255) DEFAULT NULL COMMENT '教学重点',
    status VARCHAR(16) DEFAULT NULL COMMENT '状态：已采用 / 待确认',
    resource_count INT DEFAULT 0 COMMENT '配套资源数量',
    content_json TEXT COMMENT '教案正文 JSON',
    generated_at VARCHAR(32) DEFAULT NULL COMMENT '生成时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_lesson_plan_create (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教案表';

-- 试卷表
CREATE TABLE IF NOT EXISTS assessment_paper (
    id VARCHAR(64) NOT NULL COMMENT '试卷 ID',
    title VARCHAR(255) NOT NULL COMMENT '试卷标题',
    question_count INT DEFAULT 0 COMMENT '题目数量',
    total_score INT DEFAULT 0 COMMENT '总分',
    duration INT DEFAULT 0 COMMENT '建议时长（分钟）',
    difficulty VARCHAR(16) DEFAULT NULL COMMENT '难度取向',
    covered_knowledge VARCHAR(512) DEFAULT NULL COMMENT '覆盖知识点，英文逗号分隔',
    blueprint_json TEXT COMMENT '题型蓝图 JSON',
    tips_json TEXT COMMENT '组卷提示 JSON',
    generated_at VARCHAR(32) DEFAULT NULL COMMENT '生成时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_assessment_paper_create (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='试卷表';

-- 试题表
CREATE TABLE IF NOT EXISTS assessment_question (
    id VARCHAR(64) NOT NULL COMMENT '题目 ID',
    paper_id VARCHAR(64) DEFAULT NULL COMMENT '所属试卷 ID；为空表示题库题目',
    question_no INT DEFAULT NULL COMMENT '试卷内题号',
    question_type VARCHAR(16) DEFAULT NULL COMMENT '题型',
    knowledge VARCHAR(64) DEFAULT NULL COMMENT '知识点',
    difficulty VARCHAR(16) DEFAULT NULL COMMENT '难度',
    score INT DEFAULT 0 COMMENT '分值',
    stem VARCHAR(1024) DEFAULT NULL COMMENT '题干',
    options_json TEXT COMMENT '选项 JSON',
    answer VARCHAR(512) DEFAULT NULL COMMENT '标准答案',
    analysis VARCHAR(2048) DEFAULT NULL COMMENT '解析',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_assessment_question_paper (paper_id, question_no),
    KEY idx_assessment_question_knowledge (knowledge)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='试题表';

-- 批改结果表
CREATE TABLE IF NOT EXISTS assessment_result (
    id VARCHAR(64) NOT NULL COMMENT '批改记录 ID',
    paper_id VARCHAR(64) NOT NULL COMMENT '试卷 ID',
    score INT DEFAULT 0 COMMENT '百分制得分',
    earned INT DEFAULT 0 COMMENT '实际得分',
    total INT DEFAULT 0 COMMENT '卷面总分',
    correct_count INT DEFAULT 0 COMMENT '答对题数',
    accuracy DECIMAL(5,1) DEFAULT 0.0 COMMENT '正确率',
    level VARCHAR(16) DEFAULT NULL COMMENT '等级',
    time_spent VARCHAR(32) DEFAULT NULL COMMENT '用时',
    items_json TEXT COMMENT '逐题明细 JSON',
    error_types_json TEXT COMMENT '错因统计 JSON',
    knowledge_json TEXT COMMENT '知识点正确率 JSON',
    suggestions_json TEXT COMMENT '讲评建议 JSON',
    class_avg DECIMAL(5,1) DEFAULT 0.0 COMMENT '班级平均分',
    beat_rate INT DEFAULT 0 COMMENT '超过班级平均的比例',
    graded_at VARCHAR(32) DEFAULT NULL COMMENT '批改时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_assessment_result_paper (paper_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='批改结果表';

-- 个性化学习路径表
CREATE TABLE IF NOT EXISTS learning_path (
    id VARCHAR(64) NOT NULL COMMENT '路径 ID',
    learner VARCHAR(64) NOT NULL COMMENT '学员姓名',
    class_name VARCHAR(128) DEFAULT NULL COMMENT '学员班级',
    target VARCHAR(64) DEFAULT NULL COMMENT '目标岗位',
    weeks INT DEFAULT 0 COMMENT '规划周期（周）',
    progress INT DEFAULT 0 COMMENT '路径完成度',
    core_ability VARCHAR(255) DEFAULT NULL COMMENT '岗位核心能力',
    radar_json TEXT COMMENT '能力雷达 JSON',
    risks_json TEXT COMMENT '风险提示 JSON',
    ai_notes_json TEXT COMMENT 'AI 提示 JSON',
    generated_at VARCHAR(32) DEFAULT NULL COMMENT '生成时间',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_learning_path_learner (learner),
    KEY idx_learning_path_target (target)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='个性化学习路径表';

-- 学习路径阶段表
CREATE TABLE IF NOT EXISTS learning_path_stage (
    id VARCHAR(64) NOT NULL COMMENT '阶段 ID',
    path_id VARCHAR(64) NOT NULL COMMENT '所属路径 ID',
    stage_index INT DEFAULT 0 COMMENT '阶段序号',
    name VARCHAR(64) DEFAULT NULL COMMENT '阶段名称',
    weeks INT DEFAULT 0 COMMENT '阶段周数',
    start_week INT DEFAULT 0 COMMENT '起始周',
    progress INT DEFAULT 0 COMMENT '阶段完成度',
    goal VARCHAR(1024) DEFAULT NULL COMMENT '阶段目标',
    resources_json TEXT COMMENT '学习资源 JSON',
    checkpoint VARCHAR(512) DEFAULT NULL COMMENT '检查点标准',
    create_time DATETIME DEFAULT NULL COMMENT '创建时间',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    creator VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    updater VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除、1 已删除',
    PRIMARY KEY (id),
    KEY idx_learning_path_stage_path (path_id, stage_index)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学习路径阶段表';
