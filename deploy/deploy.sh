#!/usr/bin/env bash
# .env의 PUBLIC_API_IMAGE 이미지를 받아 public-api를 다시 띄우고, 헬스 체크가 UP이 될 때까지 기다린다.
#   deploy/deploy.sh
#
# 보통은 GitHub Actions 배포 워크플로(.github/workflows/deploy.yml)가 서버에 SSH로 접속해 실행한다.
# 워크플로가 실행 전에 .env를 다시 만들고 GHCR에 로그인해 둔다.
# 서버에서 직접 실행할 때는 .env의 PUBLIC_API_IMAGE를 배포할 이미지로 바꾼 뒤 실행한다.
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
HEALTH_URL="http://127.0.0.1:8080/actuator/health"

log() {
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] $*"
}

compose() {
    docker compose --project-directory "$DEPLOY_DIR" "$@"
}

# 받은 뒤에는 서버에 GHCR 로그인 정보를 남기지 않는다
trap 'docker logout ghcr.io >/dev/null 2>&1 || true' EXIT

log "이미지 받기"
compose pull public-api
docker logout ghcr.io >/dev/null 2>&1 || true

# 서버에서는 빌드하지 않고 받은 이미지로만 띄운다. MySQL은 설정이 바뀌지 않았으면 그대로 둔다.
log "public-api 다시 띄우기"
compose up -d --no-build

log "헬스 체크: $HEALTH_URL"
for _ in $(seq 1 40); do
    if grep -q '"status":"UP"' <<<"$(curl -fsS --max-time 3 "$HEALTH_URL" 2>/dev/null || true)"; then
        log "배포 완료: $(compose ps --format '{{.Image}}' public-api)"
        # 쓰지 않는 이전 배포 이미지(태그가 붙은 것 포함)는 지운다. 디스크가 차지 않게 한다.
        docker image prune -af >/dev/null
        exit 0
    fi
    sleep 3
done

log "실패: 120초 안에 헬스 체크가 UP이 되지 않았습니다"
compose logs --tail 50 public-api
exit 1
