# 07. REST API 명세서

- 출처: 노션 「기능명세서 v2」 1차·2차 API 표 · 「설계」 API 규칙 (2026-11-24 사본). 차수는 `docs/features.md` 기준으로 다시 나눴다.
- **설계 단계**에는 이 표로 백·프론트 약속을 맞춘다. **구현부터는 Swagger UI가 실제 명세**이고, 이 표는 처음 설계 기록으로 남긴다 (2026-11-02 결정, NFR-09).
- 작성: 방지은 · 검토: 김예진 ("이 화면에 필요한 데이터가 다 오는지").

## 규칙

- 모든 경로는 `/api/...`로 시작하고, Controller `@RequestMapping("/api/<도메인>")`에 쓴다 (D-22).
- 아래 표의 URL은 **서버 경로**다. 프론트 `api/` 모듈은 `baseURL: '/api'`라 `/bids`처럼 `/api`를 빼고 호출한다 (D-22).
- 리소스는 복수형 명사. 목록 페이징은 `page`, `size`, `sort`로 통일.
- 공통 응답 `{ success, data, error }`. 날짜는 ISO 8601 + `+09:00` (`CLAUDE.md` 백·프론트 약속).
- 인증: JWT. Access는 메모리, Refresh는 HttpOnly 쿠키 (D-13).
- 실시간이 아닌 데이터는 수집 기준 시각을 함께 내려 준다: 공공데이터 응답(홈·검색·상세·맞춤)의 `data`에 `collectedAt` (마지막 성공 수집 끝 시각, D-24 2번).
- 목록 응답은 `data: { items, page, size, totalCount }` (D-24 1번). 공공데이터 목록이면 `collectedAt`도 함께.
- Refresh 쿠키 Path는 `/api/auth` (재발급·로그아웃 둘 다 쿠키가 가야 한다, D-24 3번).
- `{bidNo}`는 공고번호만 받고 최신 차수로 응답한다. 응답에 차수 `bidNoticeOrd`를 넣는다 (D-24 4번).

```json
{ "success": true, "data": { }, "error": null }
{ "success": false, "data": null, "error": { "code": "BID_NOT_FOUND", "message": "..." } }
```

## 1차 API

✏️ = 11/24 결정(D-02~D-10)으로 노션 v2와 달라질 행. (정할 것)은 `features.md` 8장 결정 뒤에 채운다.

| 기능 | Method | URL | 인증 | FR |
|---|---|---|---|---|
| 가입 (새 회사 + 대표) ✏️ | POST | `/api/auth/signup` | — | USER-01 |
| 이메일 중복 확인 | GET | `/api/auth/email-check?email=` | — | USER-01 |
| 로그인 | POST | `/api/auth/login` | — | USER-02 |
| 토큰 재발급 | POST | `/api/auth/refresh` | Refresh | USER-02 |
| 로그아웃 | POST | `/api/auth/logout` | ✅ | USER-02 |
| 내 정보 조회·수정 | GET / PATCH | `/api/members/me` | ✅ | USER-05 |
| 비밀번호 변경 | PATCH | `/api/members/me/password` | ✅ | USER-05 |
| 탈퇴 | DELETE | `/api/members/me` | ✅ | USER-05 |
| 홈 | GET | `/api/home` | — | BID-01 |
| 공고 검색 | GET | `/api/bids?keyword=&agency=&minPrice=&maxPrice=&closeFrom=&closeTo=&category=&negotiation=&includeClosed=&page=&size=&sort=` | — | BID-02 |
| 공고 상세 | GET | `/api/bids/{bidNo}` | — | BID-03 |
| 회사 프로필 ✏️ | GET / PUT | `/api/companies/me` | ✅ (수정은 대표) | USER-03 |
| 회사 조건 ✏️ | GET / PUT | `/api/companies/me/conditions` | ✅ (수정은 대표) | USER-04 |
| 맞춤 목록 (사전규격 포함) ✏️ | GET | `/api/bids/recommended?page=&size=` → `data: { preSpecs(최대 5, 첫 페이지만·나머지 `[]`), items, page, size, totalCount, collectedAt }` (D-27) | ✅ | MATCH-01 |
| 찜 / 해제 ✏️ | POST / DELETE | `/api/watches/{bidNo}` · 사전규격 찜 경로 (정할 것) | ✅ | WATCH-01 |
| 메모 | PATCH | `/api/watches/{bidNo}/memo` | ✅ | WATCH-02 |
| 내 찜 목록 | GET | `/api/watches?sort=closeAt` | ✅ | WATCH-03 |
| 보드 ✏️ | GET | `/api/plans` | ✅ | PLAN-01 |
| 단계 변경 ✏️ | PATCH | `/api/plans/{watchId}/stage` | ✅ | PLAN-01 |
| 체크리스트 | GET / POST | `/api/plans/{watchId}/checklist` | ✅ | PLAN-02 |
| 체크 항목 수정·삭제 | PATCH / DELETE | `/api/checklist-items/{itemId}` | ✅ | PLAN-02 |
| 사전규격 목록·상세 ✏️ | (정할 것) | | — | DATA-09 |
| 수집 이력 (Should) | GET | `/api/admin/collect-logs` | 관리자 | ADMIN-01 |

수집은 API가 아니라 스케줄러(배치)로 돈다.

## 2차 API

| 기능 | Method | URL | 인증 | FR |
|---|---|---|---|---|
| 게시글 목록 | GET | `/api/posts?category=&q=&page=&size=` | — | BOARD-02 |
| 게시글 작성 | POST | `/api/posts` | ✅ | BOARD-01 |
| 게시글 상세·수정·삭제 | GET / PUT / DELETE | `/api/posts/{postId}` | 수정·삭제 ✅ | BOARD-01 |
| 댓글 목록·작성 | GET / POST | `/api/posts/{postId}/comments` | 작성 ✅ | BOARD-04 |
| 댓글 수정·삭제 | PUT / DELETE | `/api/comments/{commentId}` | ✅ | BOARD-04 |
| 공고 관련 글 (Should) | GET | `/api/bids/{bidNo}/posts` | — | BID-04 |
| 팔로우 / 취소 | POST / DELETE | `/api/members/{memberId}/follow` | ✅ | FOLLOW-01 |
| 팔로워·팔로잉 | GET | `/api/members/{memberId}/followers`, `/followings` | — | FOLLOW-01 |
| 회원 카드 | GET | `/api/members/{memberId}` | — | FOLLOW-01 |
| 기관 상세 | GET | `/api/agencies/{agencyCode}` | — | REVIEW-01 |
| 리뷰 목록·작성 | GET / POST | `/api/agencies/{agencyCode}/reviews` | 작성 ✅ | REVIEW-02 |
| 리뷰 수정·삭제 | PUT / DELETE | `/api/reviews/{reviewId}` | ✅ | REVIEW-02 |
| 리뷰 요약 (회사 단위 평균) ✏️ | GET | `/api/agencies/{agencyCode}/reviews/summary` | — | REVIEW-03 |
| 변경 내역 | GET | `/api/bids/{bidNo}/changes` | — | BID-05 |
| 지원 가능 판정 ✏️ | (정할 것) | | ✅ | BID-06 |
| 알림 목록 | GET | `/api/notifications?page=&size=` | ✅ | NOTI-02 |
| 안 읽은 수 | GET | `/api/notifications/unread-count` | ✅ | NOTI-02 |
| 읽음 처리 | PATCH | `/api/notifications/{id}/read`, `/api/notifications/read-all` | ✅ | NOTI-02 |
| 질의응답 | POST | `/api/ai/chat` (body: message, target, history) | ✅ | AI-01 |
| 핵심 카드 (Should) | GET | `/api/bids/{bidNo}/summary` | — | AI-02 |

노션 v2에 있던 `/api/bids/{bidNo}/match-reason`(AI-03), `/api/ai/search-filters`(AI-04)는 기능이 제외돼 뺐다 (D-05).

## 할 일

- [ ] 1차 행마다 요청·응답 필드 채우기 (화면 설계서와 함께)
- [ ] 에러 코드 목록 (예: `BID_NOT_FOUND`, `UNAUTHORIZED`)
- [ ] `agencyCode`가 API에 있는지 확인 (없으면 내부 id) — 5회차 DDL의 "(확인 필요)"
- [x] 목록 응답 모양 → D-24 1번 (안: `data: { items, page, size, totalCount }`, 예진 제안) — 검색·맞춤·찜·게시판·알림 목록이 같은 페이지 컴포넌트를 쓴다
- [x] 수집 기준 시각 필드 이름 → D-24 2번 (안: `collectedAt`, 예진 제안) — 공공데이터 화면의 "○시 기준" (NFR-04)
- [x] Refresh 쿠키 Path → D-24 3번 (안: `/api/auth`, 예진 제안) — `/api/auth/refresh`로 좁히면 로그아웃 요청에 쿠키가 안 가서 토큰을 못 지운다 (`CLAUDE.md` 백·프론트 약속)
- [x] `{bidNo}` 경로 → D-24 4번 (안: 공고번호만 받고 응답은 최신 차수, 예진 제안) — 03-ERD "현재 공고 = MAX(차수)", 화면 주소 `/bids/:bidNo`
