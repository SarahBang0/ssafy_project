<img src="frontend/public/hero/hero-mochi-alpha.png" alt="입찰떡 로고 찰떡" width="120">

# 입찰떡

**나라장터 공고 중 우리 회사에 맞는 것만 골라 주고, 사전규격부터 개찰 결과까지 한곳에서 관리하는 입찰 도우미**

🔗 https://bidtteok.duckdns.org (로그인 없이 공고 검색과 상세를 볼 수 있습니다)

![입찰떡 메인 화면](docs/images/readme/home.png)

| 기간 | 팀 | 역할 |
|---|---|---|
| 2026-11-24 ~ 12-24 (SSAFY 관통 프로젝트) | 방지은 | 백엔드 · AI 서버 · 공고 RAG · 배포 |
| | 김예진 | 프론트엔드 · 디자인 · 사전규격 RAG |

> **AI 기능 안내 (12/22)**: 팀에 배정된 SSAFY GMS 크레딧을 12/17에 다 써서 AI가 멈췄다가, 12/22 강사님이 주신 OpenAI 키(`gpt-6-luna`)로 다시 동작합니다. 이 키는 12/25에 만료되어 그 뒤에는 새 답을 만들지 못할 수 있습니다. 이미 만든 결과는 계속 보이고, AI 밖의 기능은 모두 동작합니다.

## 어떤 문제를 푸나

- 용역 공고만 **하루 약 550건**. 작은 회사는 매일 나라장터를 직접 검색합니다.
- 검색 결과엔 맞지 않는 공고가 섞이고, 하루만 건너뛰어도 맞는 공고를 마감 뒤에 발견합니다.
- 입찰떡: 회사 조건을 한 번 저장하면 **맞는 공고만** 모으고, 본공고보다 먼저 나오는 **사전규격**부터 알려 줍니다.

```mermaid
flowchart LR
  A[사전규격 공개] --> B[본공고 연결 알림] --> C[자격 검사 · AI 질문] --> D[준비 체크리스트] --> E[투찰] --> F[개찰 결과]
```

## 주요 기능

| 기능 | 하는 일 |
|---|---|
| 맞춤 공고 | 관심·제외 키워드 · 예산 · 관심 분류로 공고와 사전규격을 거르고, 맞은 조건을 함께 표시 |
| 공고 · 사전규격 검색 | 공고명 · 수요기관 · 금액 · 마감일 · 분류 조건, 최신 · 마감 임박 · 금액순 |
| 사전규격 → 본공고 연결 | 찜한 사전규격의 본공고가 나오면 이어 주고 알림 |
| 자격 검사 | 공고의 지역 · 면허 제한 × 회사 프로필 → 충족 · 미충족 · 확인 필요 + 근거 |
| 변경 추적 | 정정 공고의 마감 · 금액 · 첨부 변경을 차수별 타임라인으로, AI가 풀어 설명 (배포 서버는 새 해설을 만들지 않고 이미 만든 해설만 보여 줌) |
| AI 질의응답 · 요약 | 공고 · 사전규격 첨부 문서를 읽고 근거와 함께 답함. 근거가 없으면 「확인되지 않음」 |
| 입찰 진행 보드 | 사전규격 → 공고 → 준비 → 투찰 → 결과 단계 이동, 부족한 항목을 체크리스트로 |
| 개찰 결과 | 순위 · 업체 · 투찰금액, 우리 회사 줄 표시 |
| 기관 리뷰 · 커뮤니티 | 수요기관 별점 리뷰(참가 확인 배지), 게시판 · 댓글, 내가 쓴 글 · 댓글 · 리뷰 모아 보기(내 활동), 회사 · 기관 팔로우 |
| 알림 | 맞춤 새 공고 · 본공고 공개 · 마감 임박 · 변경 · 취소 · 새 댓글, 종류별로 끄기 |
| 입찰 현황 | 찜한 공고 진행 단계 · 곧 나올 사전규격 · 마감이 가까운 맞춤 공고 · 최근 본 공고를 한 화면에 |
| 회원 · 회사 | 이메일 · 구글 · 네이버 로그인, 개인 · 기업 회원, 초대 코드로 회사 합류 |

전체 58개 기능과 우선순위: [요구사항 정의서](docs/산출물/01-요구사항-정의서.md)

## 구조

![서버 한 대, 상자 네 개](docs/images/readme/arch-1.png)

| 영역 | 기술 |
|---|---|
| 백엔드 | Java 17 · Spring Boot 3.5 · Spring Security(JWT) · MyBatis · MySQL 8.4 · Gradle |
| 프론트엔드 | Vue 3 · Pinia · Vue Router · Vuetify 3 · Axios · Three.js · Vite |
| AI 서버 | Python 3.12 · FastAPI · LangChain · LangGraph · Chroma |
| 테스트 | JUnit 5 · Mockito · H2 / Vitest · Vue Test Utils / pytest |
| 배포 | AWS EC2 · Docker Compose · Nginx · Let's Encrypt · GitHub Actions |

설계 문서: [ERD](docs/산출물/03-ERD.md) (테이블 34개) · [REST API 명세](docs/산출물/07-REST-API-명세서.md) · Swagger UI(로컬 실행 뒤 `/swagger-ui/index.html`)

## 핵심 설계

| 무엇 | 어떻게 | 결과 |
|---|---|---|
| 데이터 | 조달청 공공데이터 API만 사용 (크롤링 없음). 최근 3개월 초기 적재 + 2시간마다 수집 | 가입자가 0명이어도 검색할 공고가 있음 |
| 빠짐 · 중복 없는 수집 | 앞 회차와 30분 겹쳐 받고 (공고번호, 차수)로 덮어쓰기, 실패 시 3회 재시도, 꺼져 있던 구간은 켤 때 채움 | 정정 공고도 차수별로 한 줄씩 |
| 맞춤 계산 | 회사 조건으로 SQL 한 번에 거르기 → 점수 → 정렬. 점수는 저장하지 않음 | 조건을 바꾸면 바로 반영 |
| 계산은 서버, 설명은 AI | 금액 · 점수 · 자격 판정은 서버가 계산하고, AI는 요약 · 설명 · 준비할 것만 | GMS 크레딧이 떨어진 뒤에도 AI 밖 기능은 그대로 동작 |
| RAG | 첨부 PDF를 조각내 저장 → 뜻 + 낱말로 찾기 → 답에 근거 위치 표시 | 근거가 없으면 「확인되지 않음」으로 답함 |

<details>
<summary>그림으로 보기 (수집 · 맞춤 · AI)</summary>

![공고는 2시간마다 세 단계로 들어와요](docs/images/readme/arch-2.png)
![맞춤 공고는 볼 때마다 계산해요](docs/images/readme/arch-3.png)
![AI는 공고문을 읽고, 근거와 함께 설명만](docs/images/readme/arch-4.png)

</details>

## 개발 방식

| 무엇 | 방법 | 숫자 (12/23) |
|---|---|---|
| 요구사항 | 기능 하나를 TDD 한 번 크기의 세부 요구사항으로 쪼갬 | 기능 58개 → 세부 690개 |
| 테스트 | 서버 로직은 실패하는 테스트 → 구현 → 리뷰 순서, 세부마다 [TDD 기록](docs/tdd/) | 백엔드 4,178개 · 프론트 5,398개 |
| 협업 | 이슈 → 브랜치 → PR → 상대 리뷰 → 머지. PR마다 CI(백 테스트 · 포맷, 프론트 린트 · 테스트 · 빌드) | 머지된 PR 981개 |
| 결정 | 기술 · 범위를 정할 때 대안 3개 이상과 이유를 기록 | [결정 기록](docs/decisions/) 120개 |
| AI 도구 | Claude Code에 요구사항 · 테스트 · 구현 · 리뷰를 역할별로 맡기고 사람이 단계마다 승인 | [하네스 설명](docs/harness.md) |

## 로컬에서 실행

필요한 것: JDK 17 · Node 22.18 이상(또는 24.12 이상) · MySQL 8.4 · [공공데이터포털](https://www.data.go.kr) 인증키(Decoding). AI까지 쓰려면 Python 3.12와 GMS 키.

```bash
# 1. 백엔드 (DB 만들기 · 환경변수 · 초기 적재: docs/runbook/로컬-실행-초기-적재.md)
cd backend && ./gradlew bootRun          # Windows: .\gradlew.bat bootRun

# 2. 프론트엔드 → http://localhost:5173 (/api는 8080으로)
cd frontend && npm install && npm run dev

# 3. AI 서버 (선택, 꺼도 AI 말고는 모두 동작): ai/server/README.md
```

환경변수 (값은 각자 넣고 커밋하지 않습니다)

| 변수 | 어디에 | 무엇 |
|---|---|---|
| `DATA_GO_KR_SERVICE_KEY` | 레포 루트 `.env`에 두고, 백엔드 실행 창으로 옮김 | 공공데이터포털 인증키 (Decoding) |
| `DB_URL` · `DB_USERNAME` · `DB_PASSWORD` · `JWT_SECRET` | 백엔드 실행 창 | MySQL 연결과 토큰 서명 키 ([runbook 3장](docs/runbook/로컬-실행-초기-적재.md)) |
| `AI_BASE_URL` · `AI_INTERNAL_KEY` | 백엔드 실행 창 | AI 서버 주소(예: `http://localhost:8000`)와 내부 키. 비우면 AI 기능만 꺼짐 |

백엔드는 `.env` 파일을 직접 읽지 않고 실행 창의 환경변수만 읽습니다. 켜기 전에 [runbook 3장](docs/runbook/로컬-실행-초기-적재.md)의 `Get-Content … .env` 줄(Windows PowerShell)로 `.env` 값을 환경변수로 옮깁니다. 옮기지 않으면 앱은 켜지지만 키가 비어 공고 수집이 「서비스키가 없습니다」로 실패합니다.

테스트: `cd backend && ./gradlew test` · `cd frontend && npm test` · `cd ai/server && python -m pytest -q`

비밀값은 환경변수로만 읽고 커밋하지 않습니다. 배포는 `main`에 머지되면 GitHub Actions가 서버에 올립니다 ([배포 안내](docs/runbook/배포.md)).

## 레포 구조

```text
ssafy_project/
├── backend/                 Spring Boot (JDK 17) + MyBatis
│   └── src/main/java/com/ssafy/bidalarm/
│       ├── bid/             공고 수집 · 검색 · 상세 · 변경 내역 · 개찰 결과
│       ├── prespec/         사전규격 수집 · 검색 · 상세 · 본공고 연결
│       ├── match/           맞춤 공고 · 사전규격 계산
│       ├── member/ company/ 회원 · 로그인(JWT · OAuth) · 회사 프로필 · 조건
│       ├── watch/ plan/     찜 · 메모 · 입찰 진행 보드 · 체크리스트
│       ├── board/ agency/   게시판 · 댓글 · 기관 상세 · 기관 리뷰
│       ├── follow/ notification/  팔로우 · 알림
│       ├── ai/              AI 서버 호출 (질문 · 요약 · 해설 · 자격 설명)
│       ├── admin/           수집 이력 (관리자)
│       └── global/          로그인 보안 · 공통 응답 · 조달청 API 클라이언트 · 정기 수집
├── frontend/                Vue 3 + Pinia + Vuetify
│   └── src/
│       ├── views/           화면 (홈 · 공고 · 맞춤 · 보드 · 커뮤니티 · 마이페이지 …)
│       ├── components/      화면 조각
│       ├── api/             서버 호출 (Axios)
│       ├── stores/          Pinia 상태 (로그인 · 알림 …)
│       ├── composables/ utils/  공통 로직
│       └── (각 폴더)/__tests__/  Vitest 테스트 (테스트는 폴더마다 옆에 둠)
├── ai/server/               FastAPI AI 서버
│   ├── app/                 API · RAG (공고 bid_adapter · 사전규격 prespec_adapter)
│   ├── bid_rag/ prespec_rag/  공고 · 사전규격 RAG 파이프라인
│   └── tests/               pytest
├── deploy/                  Docker Compose · Nginx · 배포 스크립트
├── docs/
│   ├── 산출물/              제출 산출물 (요구사항 · 유스케이스 · ERD · WBS · 간트 · 화면 · API · AI 활용 · 보고서 · 발표)
│   ├── features.md          기능 · 우선순위 · 차수 (원본)
│   ├── requirements/        세부 요구사항 · 수용 기준
│   ├── tdd/                 세부별 TDD 기록
│   ├── decisions/           결정 기록 (대안 · 선택 · 이유)
│   ├── api-notes.md · samples/  조달청 API 확인 기록 · 실제 응답 샘플
│   ├── runbook/             로컬 실행 · 배포 절차
│   └── log/                 작업 로그 · 트러블슈팅
├── scripts/                 조달청 API 응답 샘플 받기
├── .github/workflows/       CI (PR마다 테스트 · 빌드) · 배포 · PR 알림
└── .claude/ · CLAUDE.md     Claude Code 하네스 (에이전트 · 명령 · 훅, 설명은 docs/harness.md)
```

## 데이터 출처

조달청 나라장터 공공데이터: 입찰공고정보서비스 · 사전규격정보서비스 · 낙찰정보서비스 ([공공데이터포털](https://www.data.go.kr)). 실시간이 아니므로 화면마다 기준 시각을 표시합니다. 입찰에 참여할 때는 나라장터 원문을 꼭 확인해 주세요.

## 팀원별 느낀점

### 김예진 (프론트엔드 · 디자인)

디자인과 프론트엔드를 함께 맡으면서, 시안에서 괜찮아 보이던 화면도 실제 공고 데이터와 여러 화면 폭에서는 다르게 보인다는 것을 배웠습니다. 배포한 사이트를 직접 써 보며 의견을 적고 고치는 일을 되풀이하다 보니, 여백이나 문구 하나를 바꿀 때도 이유를 설명할 수 있어야 한다고 느꼈습니다. AI로 구현할 때도 무엇을 만들고 어디까지 고칠지를 사람이 먼저 정해야 원하는 결과가 나왔습니다. 백엔드를 맡은 지은 님과 PR을 서로 리뷰하며 서버와 화면의 약속을 맞춰 간 과정이 가장 기억에 남습니다.
