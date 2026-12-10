# FR-USER-07.7 네이버 가입 세 갈래

이슈 #1299 · PR #1371 (#1370 위에 쌓음) · 수용 기준 [USER.md 「FR-USER-07.7」](../../requirements/USER.md) · 커밋 Red 735982ec / Green 20b0aef6

## 빈틈 질문

- 네이버 가입도 비밀번호가 없어 07.3 `validateSignupRoute`(이메일·비밀번호 포함)를 그대로 못 쓴다 → 07.6에서 만든 비밀번호 없는 검사를 같이 쓴다.
- 입력 400과 확인표 오류 중 무엇이 먼저 → 지금 네이버 가입 순서 그대로(이름·회사명 등 입력 400 먼저). 수용 기준은 「확인표가 초대 코드보다 먼저」만 정한다.
- 사용자가 07.6·07.7을 「끝까지 돌리고 PR만 마지막에 승인」으로 골랐다 (12/10).

## 테스트 케이스 표 (2026-12-10 승인)

`POST` 네이버 가입 통합 테스트 (`NaverSignupTest` 방식). 요청 칸은 10.13 네이버 가입 요청(`ticket`·`name`·`companyName`)에 `memberType`·`inviteCode`를 더한다.

| # | 분류 | 상황 | 기대 | 기준 |
|---|---|---|---|---|
| 1 | 정상 (회귀 보호) | 맞는 확인표 · `memberType` 없음 · 회사명 「가나상사」 | 새 회사 OWNER · `COMPANY` · 네이버 연결 행 | 1 |
| 2 | 정상 | 대표 ACTIVE인 회사 X 초대 코드 · `memberType=COMPANY` · 회사명 없음 | X의 MEMBER · `COMPANY` · 새 회사 없음 · 네이버 연결 행 · 응답 회사 이름 X | 2 |
| 3 | 정상 | `memberType=PERSONAL` · 회사명·코드 없음 · 이름 「홍길동」 | 「홍길동」 회사 하나 · OWNER · `PERSONAL` · 네이버 연결 행 | 2 |
| 4 | 예외 | 틀린 확인표 + 틀린 코드 | 400 `INVALID_NAVER_TICKET`, 회사·회원·연결 행 없음 | 3 |
| 5 | 예외 | 맞는 확인표 + 없는 코드 | 400 `INVITE_CODE_INVALID`, 회사·회원·연결 행 없음 | 3 |
| 6 | 예외 | `memberType=COMPANY` · 회사명·코드 둘 다 없음 | 400 `INVALID_INPUT` + 07.3 메시지 | 4 |

Red(12/10): 테스트 6개(`NaverSignupRouteTest`), 2~6번 실패(회사명이 꼭 있어야 해서 400 `INVALID_INPUT`), 1번은 처음부터 통과(회귀 보호).

## 결과

테스트 6개 추가, 백엔드 전체 3,804개 통과 · 리뷰 ✅ 반려 0 · 리팩터링 제안(`NaverSignupRequest`의 쓰지 않는 3인자 생성자 지우기) 적용 안 함 · 범위 밖 없음. 07.6의 `validateRoute`·`SignupCompany`를 그대로 쓴다.
