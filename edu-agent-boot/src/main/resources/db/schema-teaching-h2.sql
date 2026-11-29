-- =============================================================
-- 教育 AI Agent 平台 - 教学模块表结构（H2 演示库，MODE=MySQL）
-- 字段与 MySQL 脚本保持一致，仅方言差异
-- =============================================================

CREATE TABLE IF NOT EXISTS teaching_course (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    classes VARCHAR(255),
    chapters INT DEFAULT 0,
    focus VARCHAR(255),
    sort_order INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS teaching_class (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    grade VARCHAR(32),
    student_count INT DEFAULT 0,
    teacher VARCHAR(64),
    term VARCHAR(32),
    room VARCHAR(64),
    sort_order INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS teaching_student (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    class_id VARCHAR(64),
    class_name VARCHAR(128),
    mastery DECIMAL(5,2) DEFAULT 0.00,
    risk_reason VARCHAR(255),
    last_active VARCHAR(32),
    target_position VARCHAR(64),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_teaching_student_class ON teaching_student (class_id);

CREATE TABLE IF NOT EXISTS teaching_knowledge_point (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    node_type VARCHAR(16),
    pos_x DECIMAL(6,2) DEFAULT 0.00,
    pos_y DECIMAL(6,2) DEFAULT 0.00,
    heat_enabled TINYINT NOT NULL DEFAULT 0,
    heat_order INT DEFAULT 0,
    graph_enabled TINYINT NOT NULL DEFAULT 0,
    node_order INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS knowledge_point_relation (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    source_id VARCHAR(64) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    relation_label VARCHAR(32),
    sort_order INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_kp_relation_source ON knowledge_point_relation (source_id);
CREATE INDEX IF NOT EXISTS idx_kp_relation_target ON knowledge_point_relation (target_id);

CREATE TABLE IF NOT EXISTS mastery_record (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    week_label VARCHAR(16),
    week_start DATE,
    week_index INT DEFAULT 0,
    class_id VARCHAR(64) NOT NULL,
    class_name VARCHAR(128),
    knowledge_point_id VARCHAR(64) NOT NULL,
    knowledge_point_name VARCHAR(128),
    mastery DECIMAL(5,2) DEFAULT 0.00,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_mastery_week ON mastery_record (week_index);
CREATE INDEX IF NOT EXISTS idx_mastery_class ON mastery_record (class_id, week_index);
CREATE INDEX IF NOT EXISTS idx_mastery_point ON mastery_record (knowledge_point_id, week_index);

CREATE TABLE IF NOT EXISTS intervention_plan (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    target_name VARCHAR(128),
    focus VARCHAR(128),
    title VARCHAR(255),
    summary VARCHAR(1024),
    steps_json TEXT,
    expected_mastery VARCHAR(16),
    expected_risk VARCHAR(16),
    expected_hours VARCHAR(16),
    generated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS training_scenario (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    role_name VARCHAR(64),
    scene VARCHAR(128),
    background VARCHAR(1024),
    difficulty VARCHAR(16),
    minutes INT DEFAULT 0,
    skills VARCHAR(255),
    opening VARCHAR(1024),
    steps_json TEXT,
    rubric_json TEXT,
    sort_order INT DEFAULT 0,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS training_session (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    scenario_id VARCHAR(64),
    scenario_title VARCHAR(255),
    student_name VARCHAR(64),
    class_name VARCHAR(128),
    score INT DEFAULT 0,
    level VARCHAR(16),
    pass_flag TINYINT NOT NULL DEFAULT 0,
    round_count INT DEFAULT 0,
    dimensions_json TEXT,
    strengths_json TEXT,
    improvements_json TEXT,
    suggestion VARCHAR(1024),
    evaluated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_training_session_scenario ON training_session (scenario_id);
CREATE INDEX IF NOT EXISTS idx_training_session_student ON training_session (student_name);

CREATE TABLE IF NOT EXISTS lesson_plan (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    template VARCHAR(64),
    class_name VARCHAR(128),
    minutes INT DEFAULT 0,
    course VARCHAR(128),
    topic VARCHAR(255),
    focus VARCHAR(255),
    status VARCHAR(16),
    resource_count INT DEFAULT 0,
    content_json TEXT,
    generated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_lesson_plan_create ON lesson_plan (create_time);

CREATE TABLE IF NOT EXISTS assessment_paper (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    question_count INT DEFAULT 0,
    total_score INT DEFAULT 0,
    duration INT DEFAULT 0,
    difficulty VARCHAR(16),
    covered_knowledge VARCHAR(512),
    blueprint_json TEXT,
    tips_json TEXT,
    generated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_assessment_paper_create ON assessment_paper (create_time);

CREATE TABLE IF NOT EXISTS assessment_question (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    paper_id VARCHAR(64),
    question_no INT,
    question_type VARCHAR(16),
    knowledge VARCHAR(64),
    difficulty VARCHAR(16),
    score INT DEFAULT 0,
    stem VARCHAR(1024),
    options_json TEXT,
    answer VARCHAR(512),
    analysis VARCHAR(2048),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_assessment_question_paper ON assessment_question (paper_id, question_no);
CREATE INDEX IF NOT EXISTS idx_assessment_question_knowledge ON assessment_question (knowledge);

CREATE TABLE IF NOT EXISTS assessment_result (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    paper_id VARCHAR(64) NOT NULL,
    score INT DEFAULT 0,
    earned INT DEFAULT 0,
    total INT DEFAULT 0,
    correct_count INT DEFAULT 0,
    accuracy DECIMAL(5,1) DEFAULT 0.0,
    level VARCHAR(16),
    time_spent VARCHAR(32),
    items_json TEXT,
    error_types_json TEXT,
    knowledge_json TEXT,
    suggestions_json TEXT,
    class_avg DECIMAL(5,1) DEFAULT 0.0,
    beat_rate INT DEFAULT 0,
    graded_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_assessment_result_paper ON assessment_result (paper_id);

CREATE TABLE IF NOT EXISTS learning_path (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    learner VARCHAR(64) NOT NULL,
    class_name VARCHAR(128),
    target VARCHAR(64),
    weeks INT DEFAULT 0,
    progress INT DEFAULT 0,
    core_ability VARCHAR(255),
    radar_json TEXT,
    risks_json TEXT,
    ai_notes_json TEXT,
    generated_at VARCHAR(32),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_learning_path_learner ON learning_path (learner);
CREATE INDEX IF NOT EXISTS idx_learning_path_target ON learning_path (target);

CREATE TABLE IF NOT EXISTS learning_path_stage (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    path_id VARCHAR(64) NOT NULL,
    stage_index INT DEFAULT 0,
    name VARCHAR(64),
    weeks INT DEFAULT 0,
    start_week INT DEFAULT 0,
    progress INT DEFAULT 0,
    goal VARCHAR(1024),
    resources_json TEXT,
    checkpoint VARCHAR(512),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    creator VARCHAR(64),
    updater VARCHAR(64),
    deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_learning_path_stage_path ON learning_path_stage (path_id, stage_index);
