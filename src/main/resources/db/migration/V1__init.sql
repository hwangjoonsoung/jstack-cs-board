-- 회원 (세션 로그인)
CREATE TABLE members (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    email           VARCHAR(190) NOT NULL,
    password_hash   VARCHAR(100) NOT NULL,
    name            VARCHAR(50)  NOT NULL,
    role            VARCHAR(20)  NOT NULL,          -- ADMIN / MEMBER
    enabled         BIT(1)       NOT NULL DEFAULT 1,
    failed_count    INT          NOT NULL DEFAULT 0,
    locked_until    DATETIME(6)  NULL,
    created_at      DATETIME(6)  NOT NULL,
    CONSTRAINT uk_members_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Gmail 에서 가져온 CS 건
CREATE TABLE cs_tickets (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    gmail_message_id    VARCHAR(190)  NOT NULL,
    gmail_thread_id     VARCHAR(190)  NULL,
    from_address        VARCHAR(320)  NOT NULL,
    from_name           VARCHAR(200)  NULL,
    subject             VARCHAR(500)  NOT NULL,
    body                MEDIUMTEXT    NULL,
    received_at         DATETIME(6)   NOT NULL,
    status              VARCHAR(30)   NOT NULL,     -- RECEIVED / ASSIGNED / PLAYBOOK_RUNNING / WAITING_CONFIRM / DONE
    assignee_id         BIGINT        NULL,
    assign_source       VARCHAR(10)   NULL,         -- AI / MANUAL
    assign_reason       VARCHAR(500)  NULL,
    project_name        VARCHAR(100)  NULL,
    cs_type             VARCHAR(10)   NULL,         -- A / B / C (jstack cs 4단계 유형)
    urgent              BIT(1)        NOT NULL DEFAULT 0,
    completed_at        DATETIME(6)   NULL,
    completion_method   VARCHAR(10)   NULL,         -- PLAYBOOK / MANUAL
    completed_by_name   VARCHAR(100)  NULL,
    completion_memo     VARCHAR(1000) NULL,
    created_at          DATETIME(6)   NOT NULL,
    updated_at          DATETIME(6)   NOT NULL,
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_cs_tickets_message UNIQUE (gmail_message_id),
    CONSTRAINT fk_cs_tickets_assignee FOREIGN KEY (assignee_id) REFERENCES members (id),
    INDEX idx_cs_tickets_status (status),
    INDEX idx_cs_tickets_received (received_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- CS 건에 일어난 일 (누가 언제 무엇을)
CREATE TABLE ticket_history (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id   BIGINT        NOT NULL,
    action      VARCHAR(30)   NOT NULL,
    actor_name  VARCHAR(100)  NOT NULL,
    memo        VARCHAR(1000) NULL,
    created_at  DATETIME(6)   NOT NULL,
    CONSTRAINT fk_ticket_history_ticket FOREIGN KEY (ticket_id) REFERENCES cs_tickets (id),
    INDEX idx_ticket_history_ticket (ticket_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 플레이북 실행 1회 = 1행. jstack SKILL.md 4절 실행 기록(JSON)을 그대로 받아 저장한다.
CREATE TABLE playbook_runs (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id           BIGINT        NOT NULL,
    started_by_id       BIGINT        NULL,
    status              VARCHAR(20)   NOT NULL,     -- RUNNING / SUCCEEDED / FAILED
    started_at          DATETIME(6)   NOT NULL,
    finished_at         DATETIME(6)   NULL,
    run_key             VARCHAR(40)   NULL,         -- jstack run_id
    env                 VARCHAR(20)   NULL,
    project             VARCHAR(200)  NULL,
    request_summary     VARCHAR(500)  NULL,
    playbook            VARCHAR(40)   NULL,
    pick                VARCHAR(20)   NULL,
    playbook_changed    BIT(1)        NULL,
    loops               INT           NULL,
    files_changed       INT           NULL,
    verdict             VARCHAR(10)   NULL,         -- ok / partial / no
    cause               VARCHAR(100)  NULL,
    note                VARCHAR(1000) NULL,
    gates_json          JSON          NULL,
    violations_json     JSON          NULL,
    mail_draft          TEXT          NULL,         -- 10단계 완료 메일 초안
    commit_log          VARCHAR(500)  NULL,         -- 9단계 커밋 로그 제안
    svn_status          TEXT          NULL,
    failure_reason      VARCHAR(500)  NULL,
    raw_report          JSON          NULL,
    CONSTRAINT fk_playbook_runs_ticket FOREIGN KEY (ticket_id) REFERENCES cs_tickets (id),
    CONSTRAINT fk_playbook_runs_member FOREIGN KEY (started_by_id) REFERENCES members (id),
    INDEX idx_playbook_runs_ticket (ticket_id, started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 실행 기록의 steps[] 한 줄씩
CREATE TABLE playbook_run_steps (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    run_id      BIGINT        NOT NULL,
    seq         INT           NOT NULL,
    step_no     VARCHAR(10)   NULL,
    name        VARCHAR(100)  NULL,
    status      VARCHAR(30)   NULL,                 -- done / skipped_optional / skipped / not_reached
    role        VARCHAR(50)   NULL,
    part        VARCHAR(200)  NULL,
    substitute  VARCHAR(500)  NULL,
    CONSTRAINT fk_playbook_run_steps_run FOREIGN KEY (run_id) REFERENCES playbook_runs (id),
    INDEX idx_playbook_run_steps_run (run_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
