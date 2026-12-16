-- 보드 칸을 jstack cs 흐름(새 요청/분류/확인/작업/답변)으로 바꾼다.

ALTER TABLE cs_tickets
    ADD COLUMN current_step VARCHAR(10)  NULL AFTER status,
    ADD COLUMN step_note    VARCHAR(200) NULL AFTER current_step;

-- 예전 상태값 옮기기
UPDATE cs_tickets SET status = 'RECEIVED'  WHERE status = 'ASSIGNED';
UPDATE cs_tickets SET status = 'WORKING'   WHERE status = 'PLAYBOOK_RUNNING';
UPDATE cs_tickets SET status = 'ANSWERING' WHERE status = 'WAITING_CONFIRM';

-- 플레이북이 보드에 묻는 것 (⏸ 지점). 플레이북은 답이 올 때까지 이 행을 조회하며 기다린다.
CREATE TABLE run_questions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    run_id          BIGINT        NOT NULL,
    ticket_id       BIGINT        NOT NULL,
    kind            VARCHAR(20)   NOT NULL,     -- confirm / ask / halt / sql / check
    step            VARCHAR(10)   NULL,
    title           VARCHAR(300)  NOT NULL,
    payload         JSON          NOT NULL,     -- 본문, 목록, 선택지, 항목 표, SQL, 확인 주소
    status          VARCHAR(20)   NOT NULL,     -- OPEN / ANSWERED / CANCELLED
    answer_action   VARCHAR(20)   NULL,         -- proceed / fix / option
    answer_option   INT           NULL,
    answer_text     VARCHAR(1000) NULL,
    answered_by     VARCHAR(100)  NULL,
    created_at      DATETIME(6)   NOT NULL,
    answered_at     DATETIME(6)   NULL,
    CONSTRAINT fk_run_questions_run FOREIGN KEY (run_id) REFERENCES playbook_runs (id),
    CONSTRAINT fk_run_questions_ticket FOREIGN KEY (ticket_id) REFERENCES cs_tickets (id),
    INDEX idx_run_questions_ticket (ticket_id, status),
    INDEX idx_run_questions_run (run_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
