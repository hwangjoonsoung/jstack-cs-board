#!/usr/bin/env bash
# 테스트용 가짜 플레이북 — 실제 jstack cs 가 보드와 주고받는 순서를 흉내 낸다.
#
#   1~4단계 진행 보고 (분류 칸)
#   유형이 B·C 면 4단계 진행 확인 질문 → 보드에서 [진행하기] / [고칠 점 보내기]
#   5단계 작업 (작업 칸)
#   C 면 SQL 실행 질문, A·B 면 8단계 8888 확인 질문 → 보드에서 답
#   실행 기록 보고 → 답변 칸
#
# 유형은 메일 제목으로 대충 정한다: 회원·결제·취소·등급·금액 → C / 안 돼·않·오류·왜·기능 → B / 그 외 → A
# 실제 jstack 을 붙이면 application-local.yml 의 csboard.playbook.command 를 바꾼다.
set -uo pipefail

TICKET_ID="${1:-?}"
KEYWORD="${2:-}"
: "${CSBOARD_RUN_URL:?CSBOARD_RUN_URL 이 없어요}"
: "${CSBOARD_API_TOKEN:?CSBOARD_API_TOKEN 이 없어요}"
STEP_SECONDS="${FAKE_STEP_SECONDS:-2}"
WAIT_LIMIT="${FAKE_WAIT_SECONDS:-1800}"   # 사람 답을 기다리는 최대 시간(초)

post() {  # post <경로> <JSON>  → 응답 본문
  curl -sS -X POST "$CSBOARD_RUN_URL/$1" \
    -H "X-Api-Token: $CSBOARD_API_TOKEN" -H "Content-Type: application/json" \
    --data-binary "$2"
}

progress() {  # progress <stage> <step> <note> [cs_type]
  post progress "{\"stage\":\"$1\",\"step\":\"$2\",\"note\":\"$3\",\"project\":\"sample-project\",\"cs_type\":\"${4:-}\"}" >/dev/null
  echo "[fake] $2단계 · $3"
  sleep "$STEP_SECONDS"
}

ask() {  # ask <JSON> → 답(action) 을 ANSWER 에, 고칠 점을 ANSWER_TEXT 에
  local res qid waited=0 body
  res=$(post questions "$1")
  qid=$(printf '%s' "$res" | sed -n 's/.*"id":\([0-9][0-9]*\).*/\1/p')
  if [ -z "$qid" ]; then echo "[fake] 질문 올리기 실패: $res"; exit 1; fi
  echo "[fake] 질문 #$qid 올림 · 보드에서 답을 기다려요"
  while [ "$waited" -lt "$WAIT_LIMIT" ]; do
    body=$(curl -sS "$CSBOARD_RUN_URL/questions/$qid" -H "X-Api-Token: $CSBOARD_API_TOKEN")
    case "$body" in
      *'"status":"ANSWERED"'*)
        ANSWER=$(printf '%s' "$body" | sed -n 's/.*"answer_action":"\([a-z]*\)".*/\1/p')
        ANSWER_TEXT=$(printf '%s' "$body" | sed -n 's/.*"answer_text":"\([^"]*\)".*/\1/p')
        echo "[fake] 답 받음: $ANSWER ${ANSWER_TEXT}"
        return 0 ;;
      *'"status":"CANCELLED"'*) echo "[fake] 질문이 닫혀서 끝냄"; exit 0 ;;
    esac
    sleep 3; waited=$((waited + 3))
  done
  echo "[fake] 답을 기다리다 시간 초과"; exit 1
}

case "$KEYWORD" in
  *회원*|*결제*|*취소*|*등급*|*금액*|*미납*) TYPE=C ;;
  *"안 돼"*|*않*|*오류*|*왜*|*기능*)        TYPE=B ;;
  *)                                       TYPE=A ;;
esac
echo "[fake] run=${CSBOARD_RUN_ID:-?} ticket=$TICKET_ID 유형=$TYPE 시작"

progress classifying 1 "메일 찾는 중"
progress classifying 2 "프로젝트 찾는 중"
progress classifying 3 "svn update 중"
progress classifying 4 "요청 항목·유형 판정 중" "$TYPE"

# ---- 4단계: B·C 만 진행 확인 ----
if [ "$TYPE" != "A" ]; then
  if [ "$TYPE" = "C" ]; then
    ITEMS='[{"type":"C","text":"요청한 회원 정보 변경","where":"DB에서 읽어 오는 값","files":"파일 수정 없음 · SQL만 작성","who":"작업 pane"}]'
    TITLE="DB를 바꿔야 해요. 확인용 SELECT와 변경 SQL을 작성할까요?"
  else
    ITEMS='[{"type":"B 변경","text":"요청한 기능 동작 수정","where":"Java 로직에서 판정","files":"src/main/java/…/SampleService.java","who":"작업 pane"}]'
    TITLE="코드를 고쳐야 해요. 아래 파일을 고치는 쪽으로 진행할까요?"
  fi
  for _ in 1 2 3; do
    ask "{\"kind\":\"confirm\",\"step\":\"4\",\"title\":\"$TITLE\",\"items\":$ITEMS,\"split\":\"안 나눔 · 항목 1개\"}"
    [ "$ANSWER" = "proceed" ] && break
    progress classifying 4 "고칠 점 반영해 다시 판정 중" "$TYPE"
  done
fi

progress working 5 "작업 중" "$TYPE"

# ---- 5단계(C) SQL / 8단계(A·B) 8888 확인 ----
if [ "$TYPE" = "C" ]; then
  ask '{"kind":"sql","step":"5","title":"이 SQL을 운영 DB에서 직접 실행해 주세요","sql":[{"label":"1. 확인용 SELECT","code":"SELECT *\n  FROM sample_member\n WHERE member_id = '"'"'[회원 아이디]'"'"';"},{"label":"2. 변경 SQL","code":"UPDATE sample_member\n   SET grade = '"'"'REGULAR'"'"'\n WHERE member_id = '"'"'[회원 아이디]'"'"';"}]}'
else
  progress working 7 "8888에 확인용 서버 띄우는 중" "$TYPE"
  for _ in 1 2 3; do
    ask '{"kind":"check","step":"8","title":"8888에서 바뀐 화면을 확인해 주세요","urls":[{"item":"바뀐 화면","url":"http://localhost:8888/"}]}'
    [ "$ANSWER" = "proceed" ] && break
    progress working 5 "고칠 점 반영 중" "$TYPE"
  done
fi

progress working 9 "정리 · 커밋 로그 작성 중" "$TYPE"

FIRST="요청하신 작업을 완료하였습니다."
[ "$TYPE" = "C" ] && FIRST="요청하신 내용 반영했습니다."
TS=$(date +%Y-%m-%dT%H:%M:%S%z)
post report "$(cat <<JSON
{
  "ts": "${TS}",
  "run_id": "fake-${CSBOARD_RUN_ID:-0}",
  "env": "test",
  "project": "sample-project",
  "request": "테스트 요청 (ticket ${TICKET_ID})",
  "playbook": "cs",
  "pick": "auto",
  "playbook_changed": false,
  "steps": [
    {"no": "1", "name": "메일 찾기", "status": "done", "role": "메일"},
    {"no": "2", "name": "프로젝트 찾기", "status": "done"},
    {"no": "3", "name": "svn update", "status": "done"},
    {"no": "4", "name": "요구사항·유형 판정", "status": "done"},
    {"no": "5", "name": "작업", "status": "done", "role": "구현"},
    {"no": "8", "name": "확인", "status": "done"},
    {"no": "9", "name": "정리", "status": "done"},
    {"no": "10", "name": "완료 메일 초안", "status": "done"}
  ],
  "loops": 0,
  "files_changed": 1,
  "verdict": "ok",
  "outcome": "finished",
  "cs_type": "${TYPE}",
  "commit_log": "fix: 테스트 요청 반영 (ticket ${TICKET_ID})",
  "svn_status": "M  src/main/webapp/WEB-INF/views/sample.jsp",
  "mail_draft": "안녕하세요.\\n크릭인텍 황준성 대리입니다.\\n\\n${FIRST}\\n\\n■ 작업 내용\\n(테스트) 요청하신 내용을 반영했습니다.\\n\\n확인 부탁드리겠습니다.\\n감사합니다."
}
JSON
)" >/dev/null
echo "[fake] 실행 기록 보고 완료"
