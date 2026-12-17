-- =====================================================================
-- MedOps Lab 数据库初始化脚本 (V1)
-- 说明：为兼容 H2(MODE=MySQL) 与 MySQL8，统一使用标准 DDL，不建外键约束，
--       依靠应用层保证数据一致性；逻辑删除字段 deleted (0=正常 1=删除)。
-- =====================================================================

-- 1. 用户表
CREATE TABLE sys_user (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    username     VARCHAR(64)  NOT NULL,
    password     VARCHAR(128) NOT NULL,
    nickname     VARCHAR(64),
    email        VARCHAR(128),
    avatar       VARCHAR(255),
    role         VARCHAR(32)  NOT NULL DEFAULT 'STUDENT',
    status       TINYINT      NOT NULL DEFAULT 1,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted      TINYINT      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_sys_user_username ON sys_user (username);

-- 2. 学习路线
CREATE TABLE learning_path (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(128) NOT NULL,
    code             VARCHAR(64)  NOT NULL,
    description      TEXT,
    category         VARCHAR(32)  NOT NULL,
    difficulty_level VARCHAR(16)  NOT NULL DEFAULT 'BEGINNER',
    sort_order       INT          NOT NULL DEFAULT 0,
    icon             VARCHAR(64),
    estimated_hours  INT          NOT NULL DEFAULT 0,
    status           TINYINT      NOT NULL DEFAULT 1,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted          TINYINT      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_learning_path_code ON learning_path (code);

-- 3. 学习模块
CREATE TABLE learning_module (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    path_id            BIGINT       NOT NULL,
    name               VARCHAR(128) NOT NULL,
    code               VARCHAR(64)  NOT NULL,
    description        TEXT,
    sort_order         INT          NOT NULL DEFAULT 0,
    estimated_minutes  INT          NOT NULL DEFAULT 0,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted            TINYINT      NOT NULL DEFAULT 0
);
CREATE INDEX idx_learning_module_path ON learning_module (path_id);

-- 4. 知识点
CREATE TABLE knowledge_point (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_id        BIGINT       NOT NULL,
    title            VARCHAR(255) NOT NULL,
    content          TEXT,
    category         VARCHAR(32)  NOT NULL,
    difficulty_level VARCHAR(16)  NOT NULL DEFAULT 'BEGINNER',
    tags             VARCHAR(255),
    sort_order       INT          NOT NULL DEFAULT 0,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted          TINYINT      NOT NULL DEFAULT 0
);
CREATE INDEX idx_knowledge_point_module ON knowledge_point (module_id);

-- 5. 用户学习进度
CREATE TABLE user_learning_progress (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id            BIGINT       NOT NULL,
    path_id            BIGINT       NOT NULL,
    module_id          BIGINT       NOT NULL,
    knowledge_point_id BIGINT,
    status             VARCHAR(16)  NOT NULL DEFAULT 'NOT_STARTED',
    progress_percent   INT          NOT NULL DEFAULT 0,
    last_learned_at    DATETIME,
    completed_at       DATETIME,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted            TINYINT      NOT NULL DEFAULT 0
);
CREATE INDEX idx_progress_user ON user_learning_progress (user_id);
CREATE INDEX idx_progress_user_module ON user_learning_progress (user_id, module_id);

-- 6. 实验环境
CREATE TABLE lab_environment (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(128) NOT NULL,
    code          VARCHAR(64)  NOT NULL,
    type          VARCHAR(32)  NOT NULL,
    description   TEXT,
    initial_state TEXT,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_lab_environment_code ON lab_environment (code);

-- 7. 实验任务
CREATE TABLE lab_task (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    environment_id    BIGINT       NOT NULL,
    title             VARCHAR(255) NOT NULL,
    description       TEXT,
    objective         TEXT,
    expected_commands TEXT,
    score             INT          NOT NULL DEFAULT 100,
    difficulty_level  VARCHAR(16)  NOT NULL DEFAULT 'BEGINNER',
    sort_order        INT          NOT NULL DEFAULT 0,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted           TINYINT      NOT NULL DEFAULT 0
);
CREATE INDEX idx_lab_task_env ON lab_task (environment_id);

-- 8. 实验会话
CREATE TABLE lab_session (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT      NOT NULL,
    environment_id BIGINT      NOT NULL,
    task_id        BIGINT,
    status         VARCHAR(16) NOT NULL DEFAULT 'RUNNING',
    started_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at       DATETIME,
    score          INT,
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted        TINYINT     NOT NULL DEFAULT 0
);
CREATE INDEX idx_lab_session_user ON lab_session (user_id);

-- 9. 实验操作记录
CREATE TABLE lab_operation_record (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    command    VARCHAR(512) NOT NULL,
    input      TEXT,
    output     TEXT,
    exit_code  INT,
    is_correct TINYINT     NOT NULL DEFAULT 0,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_lab_op_session ON lab_operation_record (session_id);

-- 10. 故障模拟场景
CREATE TABLE simulation_scenario (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    name              VARCHAR(128) NOT NULL,
    code              VARCHAR(64)  NOT NULL,
    category          VARCHAR(32)  NOT NULL,
    background        TEXT,
    business_impact   TEXT,
    root_cause        TEXT,
    diagnosis_steps   TEXT,
    recovery_condition TEXT,
    scoring_rule      TEXT,
    difficulty_level  VARCHAR(16)  NOT NULL DEFAULT 'BEGINNER',
    initial_state     TEXT,
    initial_logs      TEXT,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted           TINYINT      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uk_simulation_scenario_code ON simulation_scenario (code);

-- 11. 故障模拟实例
CREATE TABLE simulation_instance (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    scenario_id   BIGINT      NOT NULL,
    user_id       BIGINT      NOT NULL,
    status        VARCHAR(16) NOT NULL DEFAULT 'RUNNING',
    current_state TEXT,
    started_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at      DATETIME,
    score         INT,
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted       TINYINT     NOT NULL DEFAULT 0
);
CREATE INDEX idx_sim_instance_user ON simulation_instance (user_id);

-- 12. 故障模拟事件
CREATE TABLE simulation_event (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    instance_id BIGINT      NOT NULL,
    type        VARCHAR(32) NOT NULL,
    payload     TEXT,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_sim_event_instance ON simulation_event (instance_id);

-- 13. 面试题
CREATE TABLE interview_question (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    category         VARCHAR(32)   NOT NULL,
    type             VARCHAR(16)   NOT NULL DEFAULT 'SINGLE',
    question         TEXT          NOT NULL,
    options          TEXT,
    answer           TEXT,
    analysis         TEXT,
    difficulty_level VARCHAR(16)   NOT NULL DEFAULT 'BEGINNER',
    tags             VARCHAR(255),
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted          TINYINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_interview_question_category ON interview_question (category);

-- 14. 考试记录
CREATE TABLE exam_record (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT      NOT NULL,
    exam_type        VARCHAR(32) NOT NULL,
    total_score      INT         NOT NULL DEFAULT 0,
    score            INT         NOT NULL DEFAULT 0,
    correct_count    INT         NOT NULL DEFAULT 0,
    total_count      INT         NOT NULL DEFAULT 0,
    duration_seconds INT         NOT NULL DEFAULT 0,
    started_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at         DATETIME,
    created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_exam_record_user ON exam_record (user_id);

-- 15. 答题记录
CREATE TABLE user_answer_record (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    exam_record_id BIGINT     NOT NULL,
    user_id       BIGINT      NOT NULL,
    question_id   BIGINT      NOT NULL,
    user_answer   TEXT,
    is_correct    TINYINT     NOT NULL DEFAULT 0,
    score         INT         NOT NULL DEFAULT 0,
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_answer_record_exam ON user_answer_record (exam_record_id);

-- 16. 用户能力评分
CREATE TABLE user_ability_score (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    dimension  VARCHAR(32) NOT NULL,
    score      INT         NOT NULL DEFAULT 0,
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_ability_user_dim ON user_ability_score (user_id, dimension);

-- 17. 错题记录
CREATE TABLE user_error_record (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT      NOT NULL,
    question_id      BIGINT      NOT NULL,
    question_type    VARCHAR(16) NOT NULL,
    wrong_answer     TEXT,
    correct_answer   TEXT,
    review_count     INT         NOT NULL DEFAULT 0,
    last_reviewed_at DATETIME,
    created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_error_record_user ON user_error_record (user_id);
