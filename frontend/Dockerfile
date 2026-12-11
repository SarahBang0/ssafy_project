# 배포용 화면 이미지 (OPS-01.2): 화면을 빌드해서 Nginx에 넣는다. Nginx 설정은 deploy/nginx에 있다.
FROM node:24-slim AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# 구글 로그인 버튼 (FR-USER-10.7, BUG-1168). 비어 있으면 버튼을 그리지 않는다. 값은 deploy/compose.yml이 넘긴다
ARG VITE_GOOGLE_CLIENT_ID=
ENV VITE_GOOGLE_CLIENT_ID=$VITE_GOOGLE_CLIENT_ID
# 네이버 로그인 버튼 (FR-USER-10.17). 구글과 같은 방식
ARG VITE_NAVER_CLIENT_ID=
ENV VITE_NAVER_CLIENT_ID=$VITE_NAVER_CLIENT_ID
RUN npm run build

FROM nginx:1.30-alpine
# 임시 인증서를 만들 때 쓴다 (05-cert.sh)
RUN apk add --no-cache openssl
COPY --from=build /src/dist /usr/share/nginx/html
# conf는 compose.yml의 additional_contexts (deploy/nginx)
COPY --from=conf default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=conf --chmod=755 05-cert.sh /docker-entrypoint.d/05-cert.sh
