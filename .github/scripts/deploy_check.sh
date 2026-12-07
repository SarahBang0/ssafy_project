#!/usr/bin/env bash
# 배포 구성을 실제로 켜 보는 검사 (OPS-01.2, 워크플로 deploy-check.yml).
# 값은 모두 그 자리에서 만든 검사용이고 GitHub Secrets를 쓰지 않는다. 수집을 꺼서 조달청 API도 부르지 않는다.
set -euo pipefail
cd "$(dirname "$0")/../../deploy"

ok() { echo "✅ $1"; }
fail() {
  echo "❌ $1" >&2
  docker compose ps >&2 || true
  docker compose logs --tail 60 >&2 || true
  exit 1
}
eq() { [ "$2" = "$3" ] || fail "$1: 기대 '$3', 실제 '$2'"; ok "$1"; }

# 인증서가 검사용이라 -k로 경고를 넘긴다.
code() { curl -sk -m 10 -o /dev/null -w '%{http_code}' "$@" || true; }
body() { curl -sk -m 10 "$@"; }
sql() {
  docker compose exec -T -e MYSQL_PWD="$DB_PASSWORD" db \
    mysql -ubidalarm --default-character-set=utf8mb4 -N -e "$1" bidalarm
}
wait_open() {
  for _ in $(seq 36); do
    [ "$(code https://localhost/api/home)" = 200 ] && return 0
    sleep 5
  done
  fail "3분 안에 /api/home이 200이 되지 않음"
}

echo "── 꼭 필요한 값이 빠지면 이름을 알려 준다"
# AI 서버 값 4개는 FR-AI-01.11. GMS는 부르지 않으므로 가짜 값이다
names=(DOMAIN DB_PASSWORD DB_ROOT_PASSWORD JWT_SECRET DATA_GO_KR_SERVICE_KEY AI_INTERNAL_KEY AI_DB_PASSWORD GMS_KEY GMS_BASE_URL)
DB_PASSWORD=$(openssl rand -hex 16)
values=(localhost "$DB_PASSWORD" "$(openssl rand -hex 16)" "$(openssl rand -hex 32)" check-only "$(openssl rand -hex 32)" "$(openssl rand -hex 16)" check-only http://127.0.0.1:9)
write_env() { # $1 = 비워 둘 이름
  : > .env
  for i in "${!names[@]}"; do
    if [ "${names[$i]}" = "${1:-}" ]; then
      echo "${names[$i]}=" >> .env
    else
      echo "${names[$i]}=${values[$i]}" >> .env
    fi
  done
  echo "COLLECT_ENABLED=false" >> .env
}
for name in "${names[@]}"; do
  grep -qx "$name=" .env.example || fail ".env.example에 빈 $name= 줄이 없음"
  write_env "$name"
  if out=$(docker compose config --quiet 2>&1); then fail "$name이 비었는데 통과함"; fi
  grep -q "$name" <<< "$out" || fail "$name이 빠졌다는 안내가 없음: $out"
  ok "$name"
done
if grep -vE '^(#|$)' .env.example | grep -vE '^[A-Z_]+=$'; then fail ".env.example에 값이 있음"; fi
write_env

echo "── deploy.sh로 처음 켜기"
# 비밀 파일이 이미지에 들어가지 않는지 보려고 가짜를 둔다 (.gitignore에 있는 이름이다).
echo "canary: 1" > ../backend/src/main/resources/application-secret.yml
./deploy.sh "$DEPLOY_REF" || fail "deploy.sh가 실패함"
docker compose cp app:/app/app.jar /tmp/app.jar
if unzip -l /tmp/app.jar | grep -q application-secret; then fail "이미지에 비밀 파일이 들어감"; fi
ok "비밀 파일이 이미지에 없음"

echo "── 화면과 API"
eq "/ 200" "$(code https://localhost/)" 200
index=$(body https://localhost/)
grep -q '<div id="app">' <<< "$index" || fail "/가 화면의 index.html이 아님"
for path in /bids/1 /swagger-ui/index.html /v3/api-docs; do
  eq "$path 200" "$(code "https://localhost$path")" 200
  eq "$path = index.html" "$(body "https://localhost$path")" "$index"
done
eq "없는 파일 404" "$(code https://localhost/assets/none.js)" 404
grep -q '"success":true' <<< "$(body https://localhost/api/home)" || fail "/api/home이 API 응답이 아님"
ok "/api/home JSON"
eq "/api/watches 401" "$(code https://localhost/api/watches)" 401
eq "http → https" "$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' http://localhost/bids/1)" \
  "301 https://localhost/bids/1"

echo "── 바깥에서 닫힌 포트"
for port in 3306 8080 8000; do
  if (exec 3<> "/dev/tcp/127.0.0.1/$port") 2> /dev/null; then fail "$port가 열려 있음"; fi
  ok "$port 닫힘"
done

echo "── 시간대와 한글"
eq "DB 시각 = UTC + 9시간" "$(sql 'SELECT TIMESTAMPDIFF(MINUTE, UTC_TIMESTAMP(), NOW())')" 540
eq "테이블 설명의 한글" "$(sql "SELECT column_comment FROM information_schema.columns
  WHERE table_schema = 'bidalarm' AND table_name = 'company' AND column_name = 'business_no'")" "사업자번호 (선택)"
eq "가입 201" "$(code -H 'Content-Type: application/json' https://localhost/api/auth/signup \
  -d '{"email":"check@example.com","password":"check1234","name":"검사","companyName":"검사회사"}')" 201
eq "앱이 쓴 시각과 DB 시각이 같은 시간대" "$(sql 'SELECT ABS(TIMESTAMPDIFF(MINUTE, NOW() + INTERVAL 14 DAY, expires_at)) < 10
  FROM refresh_token')" 1

echo "── 컨테이너를 지우고 다시 켜도 남는다"
docker compose exec -T certbot touch /etc/letsencrypt/keep
docker compose down
docker compose up -d --build
wait_open
eq "DB 데이터" "$(sql "SELECT name FROM member WHERE email = 'check@example.com'")" "검사"
docker compose exec -T certbot test -f /etc/letsencrypt/keep || fail "인증서 폴더가 지워짐"
ok "인증서 폴더"

echo "── 진짜 인증서가 있으면 그것을 쓴다"
docker compose exec -T certbot sh -c 'mkdir -p /etc/letsencrypt/live/localhost'
openssl req -x509 -nodes -newkey rsa:2048 -days 1 -subj "/CN=localhost/O=real-check" \
  -keyout /tmp/privkey.pem -out /tmp/fullchain.pem 2> /dev/null
for file in privkey.pem fullchain.pem; do docker compose cp "/tmp/$file" "certbot:/etc/letsencrypt/live/localhost/$file"; done
docker compose restart nginx
wait_open
subject=$(openssl s_client -connect localhost:443 < /dev/null 2> /dev/null | openssl x509 -noout -subject)
grep -q real-check <<< "$subject" || fail "바뀐 인증서를 쓰지 않음: $subject"
ok "인증서 바꿔 쓰기"

echo "모두 통과"
