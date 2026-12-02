# FR-MATCH-01.5 `GET /api/bids/recommended`
이슈 #384 · PR #408 (#405 위에 쌓음) · 수용 기준 [MATCH.md 「FR-MATCH-01.5」](../../requirements/MATCH.md) (정한 것 9·12·13번) · 커밋 Red `884fe72` / Green `17a62e5` · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
새로 물은 것 없음. 페이지 규칙(정한 것 9번, 검색과 같음), 로그인 필수·공개 규칙(13번), `watched`를 컨트롤러가 마커로 채우는 것(01.4 빈틈 질문)이 이미 정해져 있다.

지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 컨트롤러 | `match/controller/RecommendedBidController` (`@RequestMapping("/api/bids")` + `@GetMapping("/recommended")`), `watchedBidMarker.mark(member, service.recommend(member, page, size))`, Swagger 요약·예시 | MATCH 구현 메모 (`match/controller`), 홈·검색과 같은 모양 |
| 입력 | `match/dto/RecommendedBidRequest(@Min(1) Integer page, @Min(1) @Max(100) Integer size)`를 `@Valid`로, 빈 값이면 1·20 | 검색 `BidSearchRequest`와 같은 방식 (정한 것 9번) |
| 보안 | `SecurityConfig`의 공개 규칙(`GET /api/bids/*`) 앞에 `GET /api/bids/recommended` 로그인 필수 한 줄. 그래서 로그인 없이 `page=abc`는 401이 먼저 | 정한 것 13번, 다른 보호 API와 같은 순서 |
| 테스트 | `match/controller/RecommendedBidControllerTest` (`@WebMvcTest`, 서비스·`WatchMapper` 가짜, 마커 진짜) + `match/controller/RecommendedBidSecurityTest` (`@SpringBootTest`, 진짜 토큰, 서비스 가짜) | 검색 컨트롤러 테스트·`ProtectedApiAuthTest`와 같은 방식 |

## 테스트 케이스 표 (2026-12-02 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 예외 | 헤더 없음 / 깨진 토큰 / 만료 토큰 | `GET /api/bids/recommended` | 셋 다 401 `UNAUTHORIZED` 공통 응답, 서비스 안 불림 (기준 1, 보안 테스트. 깨진·만료 토큰은 **회귀 보호**: 토큰 필터가 공개 주소에서도 401을 낸다, 12/02 Red 뒤 표시) |
| 2 | 정상 | 유효 토큰(회원 1·회사 10), 서비스가 카드 A(점수 2) 반환 | 파라미터 없이 호출 | 200 `{ success: true, data: { preSpecs, items, page, size, totalCount, collectedAt }, error: null }`, `score`는 JSON 정수 2, `collectedAt`은 `+09:00`, 서비스에 (회원, 1, 20) (기준 2·6) |
| 3 | 경계 | 2번과 같음 | `page=`·`size=` 빈 값 | 서비스에 (1, 20) (기준 2) |
| 4 | 경계 | 2번과 같음 | `page=3&size=100` / `size=1` | 200, 서비스에 (3, 100) / (1, 1) (기준 3) |
| 5 | 예외 | 2번과 같음 | `page=0`·`-1`·`abc`, `size=0`·`101` | 다섯 경우 모두 400 `INVALID_INPUT`, 서비스 안 불림 (기준 3. `abc`는 **회귀 보호**: 숫자 변환 실패라 Spring이 원래 400. 12/02 Red에서 껍데기에 `@Min`·`@Max`가 있어 다섯 값이 처음부터 통과해, 사용자 결정으로 껍데기에서 검사를 빼고 Green이 넣게 함) |
| 6 | 정상 | 서비스가 A·B 반환, 회사 10은 A만 찜 | 호출 | A `watched: true`·B `false` (01.5 빈틈 줄, 정한 것 12번) |
| 7 | 예외 | 서비스가 401 `UNAUTHORIZED`(비활성 회원)를 던짐 | 호출 | 401 공통 응답 (01.4 기준 6이 그대로 나감) |
| 8 | 경계 | 유효 토큰, 맞춤·상세 서비스 둘 다 가짜 | `GET /api/bids/recommended` | 맞춤 서비스만 불리고 상세 서비스는 안 불림 (기준 4, 보안 테스트) |
| 9 | 정상 | 헤더 없음 | `GET /api/bids` · `/api/bids/categories` · `/api/bids/R26BK00000001` | 셋 다 401이 아님 (기준 5, 회귀 보호: 지금도 공개) |
| 10 | 예외 | 헤더 없음 | `GET /api/bids/recommended?page=abc` | 401 (인증이 입력 검사보다 먼저, 정한 것) |

## 결과
테스트 19개(케이스 10개, 1·4·5·9번을 나눔: 컨트롤러 11 · 보안 8) 모두 통과 · 전체 1145 통과 · spotlessCheck 통과 · 회귀 보호 6개(깨진·만료 토큰, `page=abc`, 공개 주소 3개) · Red 첫 실행에서 껍데기의 `@Min`·`@Max` 때문에 케이스 5가 처음부터 통과해, 사용자 결정으로 껍데기에서 검사를 빼고 다시 Red (13개 실패) · Green 1회 · 리뷰 전 지휘자가 Swagger 예시 두 곳을 실제에 맞춤(`score` 80 → 2, 401 문구 「로그인이 필요해요」) · reviewer ✅ 승인 (반려 0) · 리팩터링 제안 없음 · 범위 밖 없음 · 막힌 것 없음

## 12/02 요구사항 변경: 바뀐 응답 모양 반영
01.4(#405)가 12/02 화면 구조 변경으로 응답에서 `preSpecs` 칸을 뺐다 (PR #412, MATCH 정한 것 15번). 01.5의 수용 기준은 그대로다. `sort` 3가지는 처음에 이 PR에서 하려 했으나 #408을 빨리 머지하려고 새 세부 FR-MATCH-01.9(#414)로 나눴다 (12/02 사용자 결정).

| 바꾼 것 | 커밋 | 이유 |
|---|---|---|
| 01.4 브랜치 받기 | `f0b56a3` | 응답 레코드가 다섯 칸으로 바뀜 |
| 컨트롤러·보안 테스트의 응답 생성을 다섯 칸으로, `$.data.preSpecs` 있음 → 없음 | `b2c7c3f` | 요구사항 변경이라 고침 (통과시키려는 수정이 아님). 다른 단언은 그대로 |
| Swagger 200 예시에서 `"preSpecs": []` 삭제 | `4577ad6` | 화면이 보는 예시와 실제 응답을 맞춤 |

### 결과 (변경분)
컨트롤러·보안 테스트 19개 통과 · 전체 1179 통과 · spotlessCheck 통과 · reviewer ✅ (반려 0, 리팩터링 제안 없음, 테스트 변경은 응답 모양에 따른 것뿐) · 범위 밖 없음.
