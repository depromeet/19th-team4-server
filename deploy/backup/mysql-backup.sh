#!/usr/bin/env bash
# MySQL 컨테이너의 moun DB를 mysqldump로 덤프해 gzip으로 압축하고 S3 백업 버킷에 올린다.
#   deploy/backup/mysql-backup.sh
#
# 매일 04:00(KST)에 실행하도록 cron에 등록한다 (crontab -e). 03:00 Lightsail 자동 스냅샷과 겹치지 않게 한다.
# cron은 호스트 시간대를 따르므로 서버 시간대를 먼저 Asia/Seoul로 맞춘다.
#   sudo timedatectl set-timezone Asia/Seoul
#   0 4 * * * /srv/moun/deploy/backup/mysql-backup.sh >> /var/log/moun/backup.log 2>&1
# 로그 폴더는 처음 한 번 만든다.
#   sudo install -d -o ubuntu -g ubuntu /var/log/moun
#
# 서버의 백업 키는 버킷에 업로드(s3:PutObject)만 할 수 있다.
# 그래서 이 스크립트는 목록 조회나 삭제를 하지 않는다. 오래된 백업은 버킷의 수명 주기 규칙(30일)이 지운다.
set -euo pipefail

# cron은 PATH가 짧아서 docker, aws 위치를 직접 넣는다
export PATH="/usr/local/bin:/usr/bin:/bin:$PATH"

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$DEPLOY_DIR/.env"

log() {
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] $*"
}

# .env 전체를 source하지 않는다. 비밀번호에 특수문자가 있어도 깨지지 않도록 버킷 이름만 읽는다.
BACKUP_BUCKET="$(grep -E '^BACKUP_BUCKET=' "$ENV_FILE" | tail -n 1 | cut -d= -f2-)"
if [[ -z "$BACKUP_BUCKET" ]]; then
    log "실패: $ENV_FILE에 BACKUP_BUCKET이 없습니다"
    exit 1
fi

TIMESTAMP="$(date '+%Y%m%d-%H%M%S')"
S3_KEY="mysql/$(date '+%Y/%m/%d')/moun-$TIMESTAMP.sql.gz"

# 덤프를 다 만든 뒤에 올린다. 덤프가 중간에 실패하면 불완전한 파일을 올리지 않는다.
DUMP_FILE="$(mktemp /var/tmp/moun-backup.XXXXXX)"
trap 'rm -f "$DUMP_FILE"' EXIT
chmod 600 "$DUMP_FILE"

log "덤프 시작"
# 비밀번호는 컨테이너 안의 환경변수로만 넘긴다. 서버의 프로세스 목록에 보이지 않게 하기 위해서다.
docker compose --project-directory "$DEPLOY_DIR" exec -T mysql sh -c '
    MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot \
        --single-transaction --routines --triggers --events \
        --set-gtid-purged=OFF --databases "$MYSQL_DATABASE"
' | gzip > "$DUMP_FILE"

DUMP_SIZE="$(du -h "$DUMP_FILE" | cut -f1)"
log "덤프 완료 ($DUMP_SIZE), 업로드: s3://$BACKUP_BUCKET/$S3_KEY"

aws s3 cp "$DUMP_FILE" "s3://$BACKUP_BUCKET/$S3_KEY" --only-show-errors

log "백업 완료"
