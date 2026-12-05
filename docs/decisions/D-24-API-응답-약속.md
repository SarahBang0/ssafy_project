# D-24 API 응답·경로 약속: 목록 모양 · collectedAt · Refresh 쿠키 Path · {bidNo} (2026-11-25)

07 명세 「할 일」의 백·프론트 약속 4개. 결정: 방지은 (제안: 김예진, 확인은 PR #28 리뷰). 모두 **A** 선택.

## 1. 목록 응답 모양
- 대안: **A. `data: { items, page, size, totalCount }`** / B. Spring `Page` 그대로(`content`·`totalElements`…) / C. `{ items, hasNext }`
- 이유: 검색·맞춤·찜·게시판·알림 목록이 프론트 공통 페이지 컴포넌트 하나를 쓴다. MyBatis라 `Page`를 직접 만들어야 해 B의 이점이 작고, C는 "총 N건"을 못 보여 준다.
- 정한 것: `page`가 0부터인지 1부터인지는 07 명세 첫 목록 API 작성 때 적는다. 대가: 목록마다 count 쿼리 하나.

## 2. 수집 기준 시각
- 대안: **A. 공공데이터 응답 `data` 안 `collectedAt`** / B. 공통 응답 바깥 `meta` / C. 별도 API `GET /api/collect-status`
- 이유: 실시간이 아닌 데이터는 기준 시각을 함께 준다 (NFR-04). B는 백·프론트 약속 `{ success, data, error }`를 바꿔야 하고, C는 요청이 두 번이라 어긋날 수 있다.
- 정한 것: 값은 마지막 **성공** 수집 회차의 끝 시각(`collect_log`), ISO 8601 + `+09:00`. 홈·검색·상세·맞춤 응답에만. 목록이면 `data: { items, page, size, totalCount, collectedAt }`.

## 3. Refresh 쿠키 Path
- 대안: **A. `/api/auth`** / B. `/api/auth/refresh` / C. `/`
- 이유: 재발급·로그아웃 둘 다 쿠키가 가야 한다. B는 로그아웃에서 Refresh를 못 지우고(FR-USER-02), C는 모든 요청에 실린다.
- 정한 것: HttpOnly. SameSite·Secure는 배포 환경(OPS-01) 정할 때 적는다.

## 4. `/api/bids/{bidNo}`
- 대안: **A. 공고번호만, 응답은 최신 차수** / B. `공고번호-차수` / C. 공고번호 + 선택 `?ord=`
- 이유: `03-ERD` "현재 공고 = MAX(차수)", FR-DATA-02 "최신 차수만 보인다"와 맞고, 찜이 공고번호에 붙어 변경공고에도 주소가 그대로다. C는 1차에 쓸 화면이 없다.
- 정한 것: 응답에 차수 `bidNoticeOrd`. 화면 주소 `/bids/:bidNo`. 옛 차수는 2차 변경 내역(BID-05).

## 영향
`docs/산출물/07-REST-API-명세서.md` 규칙, BID-01~03·MATCH-01·USER-02 API, 프론트 공통 페이지 컴포넌트·"○시 기준"·라우트.

- → 3번의 SameSite·Secure는 D-82 3번으로 정함 (2026-12-03)
