# jstack CS 보드

Gmail 로 들어온 CS 요청을 MySQL 에 올리고, 담당자 배정부터 완료까지 한 보드에서 처리한다.
Spring Boot 3.4 · Thymeleaf · MySQL 8 · Spring Security(세션 로그인) · Flyway · Java 21.

> 뼈대만 잡은 상태. 빌드·실행은 해 보지 않았다(처음 돌릴 때 자잘한 오류가 날 수 있음). 하네스(basic_institute 쪽)는 아직 붙이지 않았다.

## 흐름

보드 칸은 jstack cs 플레이북 단계에 맞춘다.

| 칸 | 상태 | 플레이북 단계 | 사람이 하는 일 |
|---|---|---|---|
| 새 요청 | RECEIVED | – | (AI 담당자 자동 배정) [플레이북 실행] |
| 분류 | CLASSIFYING | 1~4단계 | 질문이 오면 답 (프로젝트 고르기, svn 충돌 등) |
| 확인 | CONFIRMING | 4단계 ⏸ | **B·C 만**. 판정표 보고 [진행하기] / [고칠 점 보내기] |
| 작업 | WORKING | 5~8단계 | B 변경 계획 확인, C SQL 직접 실행, 8888 확인 |
| 답변 | ANSWERING → DONE | 9~10단계 | 메일 초안 복사, 직접 커밋·발송 후 [커밋·발송 끝냄] |

- A(문구·파일)는 확인 칸을 거치지 않고 분류에서 바로 작업으로 간다.
- 플레이북이 어느 칸에서든 묻거나 멈추면 카드에 **질문**(주황) / **멈춤**(빨강) 표시가 붙고, 상세 패널에서 답한다.
- 다른 사람이 처리한 건은 [수동 완료] (처리한 사람 + 메모). 완료 건은 [다시 열기].
- 카드를 누르면 상세가 오른쪽에서 밀려 나온다(`/?t={id}`). Esc 나 바깥을 누르면 닫힌다.
- 모든 동작은 `ticket_history` 에 남는다.

## 테스트로 바로 돌리기

필요한 것: Docker(Docker Desktop 또는 OrbStack), JDK 21.

```bash
bash scripts/run-local.sh
```

1. MySQL 을 docker 로 띄운다 (3307 포트, 맥의 3306 과 안 겹침).
2. 준비될 때까지 기다렸다가 `./gradlew bootRun` 으로 앱을 띄운다.
3. 처음 뜰 때 관리자 계정과 예시 CS 메일 4통이 들어가고, 담당자가 자동 배정된다.
4. http://localhost:8090 → `admin@jstack.local` / `test1234!`
5. 건을 열고 [플레이북 실행] → 가짜 플레이북이 분류 → (B·C 면 확인 칸에서 진행 질문) → 작업 → (C 는 SQL, A·B 는 8888 확인 질문) → 답변 칸으로 옮긴다. 질문마다 상세 패널에서 답하면 이어서 간다. 마지막에 [커밋·발송 끝냄] → 완료.

테스트 값은 `application-local.yml`(커밋 안 됨)에 들어 있다. 가짜 플레이북은 `scripts/fake-playbook.sh`.
IntelliJ 에서 `CsBoardApplication` 을 실행해도 같다(MySQL 만 먼저 `docker compose up -d`).
DB 를 비우고 처음부터: `docker compose down -v`.

## 실사용으로 바꿀 때

- `application-local.yml` 의 DB 주소·계정, `csboard.api.token`, 관리자 비밀번호를 바꾼다.
- `csboard.dev.seed-samples` 를 지운다.
- `csboard.playbook.command` 를 실제 jstack 실행 명령으로 바꾼다.
- 테이블은 Flyway 가 `db/migration/V1__init.sql` 로 만든다 (빈 DB 와 계정만 있으면 됨).
- 기본 포트 8090 (IntelliJ 8080, jstack 확인용 8888 과 겹치지 않게).

## 패키지

| 패키지 | 내용 |
|---|---|
| `config` | 보안(세션 로그인 / API 키), 설정값, 첫 관리자 생성 |
| `member` | 회원, 로그인 실패 5회 → 15분 잠금 |
| `ticket` | CS 건 엔티티와 상태 전이, 처리 기록 |
| `mail` | 메일 받기: `POST /api/mails` 또는 `MailSource` 주기 호출 |
| `assign` | 담당자 추천. 지금은 열린 건이 가장 적은 사람 → AI 로 바꿀 자리 |
| `playbook` | 플레이북 실행, jstack 실행 기록 받기·저장 |
| `web` | 보드 / 상세 / 로그인 화면 |

## 로그인

- 폼 로그인 + HttpSession. 세션 30분, 같은 계정 동시 로그인 1개, 로그인 시 세션 ID 교체, CSRF 켜짐.
- 비밀번호 BCrypt. 5번 틀리면 15분 잠금(`csboard.login.*`).
- `/api/**` 는 세션 없이 `X-Api-Token` 헤더로만.
- TODO 2단계 인증(TOTP) — `SecurityConfig` 주석 자리.

## 메일 올리기

지금 쓰는 Gmail 수집기에서 한 번에 여러 통을 올린다. 같은 `messageId` 는 무시된다.

```bash
curl -X POST http://localhost:8090/api/mails \
  -H "X-Api-Token: $CSBOARD_API_TOKEN" -H "Content-Type: application/json" \
  -d '[{"messageId":"18c...","threadId":"18c...","fromAddress":"office@example.org","fromName":"사무국",
        "subject":"초록 마감 연장 반영 요청","body":"...","receivedAt":"2026-12-16T19:40:00+09:00"}]'
```

보드가 직접 당겨오게 하려면 `GmailMailSource.fetchNew()` 를 채우고 `csboard.mail.poll-enabled: true`.

## 플레이북 ↔ 보드

[플레이북 실행] 을 누르면 `playbook_runs` 에 행이 생기고 `csboard.playbook.command` 를 실행한다.
명령에는 환경변수가 붙는다.

| 변수 | 값 |
|---|---|
| `CSBOARD_RUN_ID` | 이번 실행 번호 |
| `CSBOARD_RUN_URL` | `http://localhost:8090/api/runs/{id}` |
| `CSBOARD_REPORT_URL` | `{RUN_URL}/report` (예전 이름) |
| `CSBOARD_API_TOKEN` | API 키 (`X-Api-Token` 헤더) |

`command` 를 비워 두면 아무것도 띄우지 않고 기다린다(직접 `/jstack cs` 를 돌릴 때).

### API (모두 `X-Api-Token` 필요)

| 호출 | 언제 |
|---|---|
| `POST {RUN_URL}/progress` | 단계가 바뀔 때. `{"stage":"classifying\|working","step":"3","note":"svn update 중","project":"aik2023","cs_type":"C"}` |
| `POST {RUN_URL}/questions` | ⏸ 지점. 응답 `{"id":12}` |
| `GET {RUN_URL}/questions/{id}` | 답 기다리기(몇 초마다). `status` 가 `ANSWERED` 면 `answer_action`(proceed / fix / option), `answer_option`, `answer_text` |
| `POST {RUN_URL}/report` | 끝. SKILL.md 4절 실행 기록 + `outcome`, `mail_draft`, `commit_log`, `svn_status`, `cs_type` |

질문 종류(`kind`):

| kind | 플레이북 지점 | 채우는 칸 | 보드 버튼 |
|---|---|---|---|
| `confirm` | 4단계 판정표 (B·C) | `items[]`(type, text, where, files, who), `split` | 진행하기 / 고칠 점 보내고 다시 판정 |
| `ask` | 1·2단계 후보 고르기, B 확인 → B 변경 여부, B 변경 계획 확인 | `options[]`(label, hint), `body`, `list` | 고른 대로 진행 (또는 `proceed_label`) |
| `halt` | 3단계 svn 충돌, 3-1 무관한 변경, 7단계 8888 포트 | `body`, `list`, (선택) `options[]` | 정리했어요 · 다시 시작 |
| `sql` | 5단계 C | `sql[]`(label, code) | SQL 실행함 |
| `check` | 8단계 | `urls[]`(item, url) | 8888에서 확인함 / 고칠 점 보내고 5단계로 |

예시는 `scripts/fake-playbook.sh` 에 다 들어 있다.

### jstack 쪽 바꿀 것

- `CSBOARD_RUN_URL` 이 있으면 ⏸ 지점에서 스킬 pane 대신 보드로 질문을 올리고 답을 조회해서 이어 간다.
- 4단계: A 만 있는 요청은 확인 없이 5단계로. 항목 중 하나라도 B·C 면 `confirm` 질문.
- 4절 실행 기록은 jsonl 에 덧붙이는 대신(또는 함께) `report` 로 보낸다. "넣지 않는 것"(고객 이름·연락처·DB 값·비밀번호)은 그대로 지킨다.
- 보고 없이 프로세스가 끝나면 실행은 "중단", 건은 새 요청으로 돌아간다(다시 실행 가능).

## 남은 일

- [ ] 하네스(basic_institute) 붙이기
- [ ] AI 담당자 배정 (`AssigneeRecommender` 구현 추가, 본문은 데이터로만 넣기)
- [ ] 플레이북 띄우는 방식 정하기 (herdr / Hide pane — cs 는 ⏸ 확인 지점이 있어서 사람이 볼 창 필요)
- [ ] `GmailMailSource` 또는 기존 수집기 → `/api/mails`
- [ ] 2단계 인증
- [ ] 회원 관리 화면 (지금은 첫 관리자만 자동 생성)
