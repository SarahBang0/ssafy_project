#!/bin/sh
# Nginx가 켜지기 전에 인증서를 정한다 (nginx 이미지가 /docker-entrypoint.d의 스크립트를 차례로 실행한다).
# 진짜 인증서가 있으면 그것을, 없으면 임시 인증서를 만들어 쓴다. 임시 인증서는 브라우저가 경고를 띄운다.
set -eu

certs=/etc/nginx/certs
live=/etc/letsencrypt/live/$DOMAIN
mkdir -p "$certs"

use_real_cert() {
  [ -f "$live/fullchain.pem" ] && [ -f "$live/privkey.pem" ] || return 1
  ln -sf "$live/fullchain.pem" "$certs/fullchain.pem"
  ln -sf "$live/privkey.pem" "$certs/privkey.pem"
}

if use_real_cert; then
  echo "인증서: $live"
else
  echo "인증서: 아직 없어 임시 인증서를 쓴다"
  rm -f "$certs/fullchain.pem" "$certs/privkey.pem"
  openssl req -x509 -nodes -newkey rsa:2048 -days 30 -subj "/CN=$DOMAIN" \
    -keyout "$certs/privkey.pem" -out "$certs/fullchain.pem" 2> /dev/null
fi

# certbot이 연장한 인증서를 쓰도록 6시간마다 다시 읽는다.
(
  while sleep 6h; do
    use_real_cert || true
    nginx -s reload || true
  done
) &
