#!/usr/bin/env bash
# 배포 서버에서 새 코드를 받아 올린다 (OPS-01.2).
#   ./deploy.sh            main을 올린다
#   ./deploy.sh develop    연습 배포
#   ./deploy.sh v1.0       앞 버전으로 되돌린다
# 빌드가 모두 성공한 뒤에만 컨테이너를 바꾼다. 실패하면 켜져 있던 사이트는 그대로다.
set -euo pipefail
cd "$(dirname "$0")"

ref=${1:-main}

echo "1/4 코드 받기: $ref"
git fetch --quiet origin "$ref"
git checkout --quiet --detach FETCH_HEAD
git log -1 --format='    %h %s'

echo "2/4 설정 확인"
docker compose config --quiet

echo "3/4 빌드 (메모리를 아끼려고 하나씩)"
docker compose build app
docker compose build ai
docker compose build nginx

echo "4/4 켜기"
docker compose up --detach --no-build --remove-orphans

# 3분까지 5초마다 확인한다. 화면·백엔드·DB가 모두 살아 있어야 200이 온다.
for _ in $(seq 36); do
  if docker compose exec -T nginx curl -fsSk -m 5 -o /dev/null https://127.0.0.1/api/home 2> /dev/null; then
    docker image prune --force > /dev/null
    echo "완료: 사이트가 열립니다"
    exit 0
  fi
  sleep 5
done

echo "실패: 3분 안에 사이트가 열리지 않았습니다. 'docker compose ps'와 'docker compose logs app'을 보세요." >&2
exit 1
