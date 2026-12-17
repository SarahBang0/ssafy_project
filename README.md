<img src="frontend/public/hero/hero-mochi-alpha.png" alt="입찰떡 로고 찰떡" width="140">

# 입찰떡

**나라장터 입찰 공고 중 우리 회사 조건에 맞는 것만 골라 주고, 사전규격부터 개찰까지 따라가는 웹 서비스**

🔗 https://bidtteok.duckdns.org (로그인 없이 공고 검색과 상세를 볼 수 있습니다)

SSAFY 관통 프로젝트 · 방지은(백엔드·AI 서버·공고 RAG·배포) · 김예진(프론트엔드·디자인·사전규격 RAG)

## 어떤 문제를 푸나

관공서 용역을 따려는 작은 회사는 매일 나라장터를 직접 검색합니다. 그런데 용역 공고만 하루 약 550건이 올라옵니다. 검색 결과에는 맞지 않는 공고가 섞여 있고, 바쁜 날을 건너뛰면 딱 맞는 공고를 마감 뒤에 발견합니다.

입찰떡은 조건을 한 번 저장하면 맞는 공고만 모아 줍니다. 본공고보다 먼저 나오는 **사전규격**부터 보여 주고, 공고가 바뀌거나 마감이 다가오면 알려 줍니다.

```mermaid
flowchart LR
  A[사전규격 공개] --> B[본공고 연결 알림] --> C[자격 검사 · AI 질문] --> D[준비 체크리스트] --> E[투찰] --> F[개찰 결과]
```

## 주요 기능

| 기능 | 하는 일 |
|---|---|
| 맞춤 공고 | 관심·제외 키워드, 예산 범위, 관심 분류로 공고와 사전규격을 거르고, 맞은 조건을 함께 보여 줍니다 |
| 사전규격 → 본공고 연결 | 찜한 사전규격의 본공고가 나오면 이어 주고 알립니다 |
| 자격 검사 | 공고의 지역·면허 제한과 회사 프로필을 비교해 충족·미충족·확인 필요로 보여 줍니다 |
| 변경 추적 | 정정 공고에서 마감·금액·첨부가 어떻게 바뀌었는지 차수별로 보여 주고 AI가 풀어 설명합니다 |
| AI 질의응답 | 공고와 사전규격의 첨부 문서를 읽고, 근거 문서와 함께 답합니다. 근거가 없으면 확인되지 않는다고 답합니다 |
| 입찰 진행 보드 | 찜한 건을 사전규격 → 공고 → 준비 → 투찰 → 결과 단계로 옮기고 체크리스트로 관리합니다 |
| 개찰 결과 | 개찰이 끝난 공고의 순위·업체·투찰금액을 보여 주고, 우리 회사 줄을 표시합니다 |
| 기관 리뷰·커뮤니티 | 수요기관 별점과 리뷰, 게시판, 댓글, 회사·기관 팔로우 |
| 알림 | 맞춤 새 공고, 본공고 공개, 마감 임박, 변경·취소, 새 댓글 등을 알리고 종류별로 끌 수 있습니다 |
| 회원·회사 | 이메일·구글·네이버 로그인, 초대 코드로 회사 합류, 비밀번호 찾기 |

전체 기능과 우선순위: [docs/features.md](docs/features.md)

## 구조

```mermaid
flowchart LR
  U[브라우저] -->|HTTPS| N[Nginx<br/>Vue 화면]
  N -->|/api| S[Spring Boot]
  S --> D[(MySQL)]
  S -->|내부 호출| AI[FastAPI<br/>AI 서버]
  AI -->|읽기 전용| D
  AI --> V[(Chroma)]
  AI --> L[LLM · 임베딩<br/>SSAFY GMS]
  G[조달청 공공데이터 API] -->|2시간마다 수집| S
```

| 영역 | 기술 |
|---|---|
| 백엔드 | Java 17 · Spring Boot 3.5 · Spring Security(JWT) · MyBatis · MySQL 8.4 · Gradle |
| 프론트엔드 | Vue 3 · Pinia · Vue Router · Vuetify 3 · Axios · Three.js · Vite |
| AI 서버 | Python 3.12 · FastAPI · LangChain · LangGraph · Chroma |
| 테스트 | JUnit 5 · Mockito · H2 / Vitest · Vue Test Utils / pytest |
| 배포 | AWS EC2 · Docker Compose · Nginx · Let's Encrypt · GitHub Actions |

## 이렇게 만들었습니다

- **근본 데이터는 공공데이터입니다.** 조달청 API로 최근 3개월치를 먼저 넣고 2시간마다 이어 받습니다. 가입자가 0명이어도 검색할 공고가 있습니다. 크롤링은 하지 않습니다.
- **빠지거나 겹치지 않게 수집합니다.** 앞 회차와 30분 겹쳐 받아 (공고번호, 차수)로 덮어쓰고, 실패하면 3회까지 다시 시도합니다. 서버가 꺼져 있던 구간은 다시 켤 때 채웁니다.
- **계산은 서버가, 설명은 AI가 합니다.** 금액·점수·자격 판정은 서버가 계산합니다. AI가 실패해도 나머지 기능은 그대로 동작합니다.
- **서버 로직은 테스트부터 씁니다.** 실패하는 테스트 → 구현 → 리뷰 순서로 만들고, 세부 기능마다 [기록](docs/tdd/)을 남겼습니다.
- **화면은 직접 써 보며 여러 번 고쳤습니다.** 색·글꼴·간격을 미리 정해 두고 모든 화면에 똑같이 썼습니다. 배포한 사이트를 큰 화면·노트북·휴대폰 크기로 찍어 둘이 함께 보고, 불편한 점을 세 번에 걸쳐 고쳤습니다. 휴대폰이나 「움직임 줄이기」를 켠 화면에서는 3D 찰떡 대신 가벼운 그림을 보여 줍니다.
- **정한 이유를 남깁니다.** 기술과 범위를 정할 때마다 대안과 이유를 [결정 기록](docs/decisions/)에 적었습니다.

겪은 문제 하나: 배포 서버에서만 분류 목록이 약 4초 걸렸습니다. 같은 데이터로 하나씩 바꿔 재 보니 MySQL 메모리(128MB)가 공고 테이블(270MB)보다 작은 것이 원인이었고, 설정 한 줄로 **약 0.25초**가 됐습니다. 다른 사례: [트러블슈팅](docs/log/troubleshooting.md)

## 로컬에서 실행

필요한 것: JDK 17, Node 22.18 이상(또는 24.12 이상), MySQL 8.4, [공공데이터포털](https://www.data.go.kr) 인증키(Decoding). AI 기능까지 쓰려면 Python 3.12와 GMS 키.

1. **DB와 백엔드**: DB 만들기, 환경변수, 초기 적재까지 순서대로 [로컬 실행 안내](docs/runbook/로컬-실행-초기-적재.md)에 있습니다. 환경변수를 넣은 창에서 실행합니다.
   ```bash
   cd backend
   ./gradlew bootRun        # Windows: .\gradlew.bat bootRun
   ```
   API 문서: http://localhost:8080/swagger-ui/index.html
2. **프론트엔드**: http://localhost:5173 (`/api`는 8080으로 넘어갑니다)
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
3. **AI 서버 (선택)**: [ai/server/README.md](ai/server/README.md). 켜지 않아도 AI 말고는 모두 동작합니다.

비밀값은 환경변수로만 읽고 커밋하지 않습니다.

```bash
cd backend && ./gradlew test             # 백엔드 테스트
cd frontend && npm test                  # 프론트엔드 테스트
cd ai/server && python -m pytest -q      # AI 서버 테스트 (가상환경에서)
```

배포: `main`에 머지되면 GitHub Actions가 서버에 올립니다. 절차는 [배포 안내](docs/runbook/배포.md)에 있습니다.

## 폴더와 문서

| 위치 | 내용 |
|---|---|
| `backend/` · `frontend/` · `ai/server/` | 백엔드 · 프론트엔드 · AI 서버 소스 |
| `deploy/` | 배포 구성 (Docker Compose · Nginx · 배포 스크립트) |
| [docs/산출물/](docs/산출물/README.md) | 제출 산출물 (요구사항 · 유스케이스 · ERD · WBS · 화면 설계 · API 명세) |
| [docs/requirements/](docs/requirements/) | 세부 요구사항과 수용 기준 |
| [docs/api-notes.md](docs/api-notes.md) | 조달청 API 확인 기록 |
| [docs/conventions.md](docs/conventions.md) | 커밋 · 브랜치 · PR 규칙 |
| [docs/harness.md](docs/harness.md) | 개발 환경 준비와 Claude Code 하네스 |

## 데이터 출처

조달청 나라장터 공공데이터: 입찰공고정보서비스 · 사전규격정보서비스 · 낙찰정보서비스 ([공공데이터포털](https://www.data.go.kr)). 실시간이 아니므로 화면마다 기준 시각을 표시합니다. 입찰에 참여할 때는 나라장터 원문을 꼭 확인해 주세요.
