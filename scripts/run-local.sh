#!/usr/bin/env bash
# 테스트 실행: MySQL 띄우고 → 준비될 때까지 기다리고 → 앱 실행.
# 사용: ./scripts/run-local.sh   (끝내기: Ctrl+C, DB 내리기: docker compose down)
set -euo pipefail
cd "$(dirname "$0")/.."

if ! command -v docker >/dev/null 2>&1; then
  echo "docker 가 없어요. Docker Desktop(또는 OrbStack)을 설치·실행한 뒤 다시 실행하세요." >&2
  exit 1
fi

if [ ! -f application-local.yml ]; then
  cp application-local.yml.example application-local.yml
  echo "application-local.yml 을 예시로 만들었어요."
fi

echo "MySQL 시작…"
docker compose up -d mysql

printf "MySQL 준비 기다리는 중"
for _ in $(seq 1 60); do
  status=$(docker inspect -f '{{.State.Health.Status}}' "$(docker compose ps -q mysql)" 2>/dev/null || echo starting)
  if [ "$status" = "healthy" ]; then echo " 완료"; break; fi
  printf "."; sleep 2
done
if [ "${status:-}" != "healthy" ]; then
  echo; echo "MySQL 이 준비되지 않았어요: docker compose logs mysql 로 확인하세요." >&2
  exit 1
fi

chmod +x gradlew scripts/*.sh
echo "앱 시작 → http://localhost:8090  (admin@jstack.local / test1234!)"
exec ./gradlew bootRun
