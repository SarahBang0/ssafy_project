# FR-USER-01.3 가입
이슈 #191 · PR #225 (01.2 위에서 만들고 그 머지 뒤 develop 대상) · 수용 기준 [USER.md 「FR-USER-01.3」](../../requirements/USER.md) · 결정 [D-57](../../decisions/D-57-가입-규칙과-응답.md) · 커밋 Red 431458d / Green b956de9 · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-01)
수용 기준·정한 것 4·5·9·13번이 응답·중복·트랜잭션을 정해 사람에게 물을 빈틈은 없었다. 지휘자가 정하고 알린 것:
| 빈틈 | 정한 것 | 이유 |
|---|---|---|
| 동시 가입(조회 통과 뒤 UK 위반) 시험 방법 | 테스트에서만 `existsByEmail`이 늘 false인 가짜 매퍼를 `@Primary`로 끼움 | Mockito inline이 이 PC에서 멈춤. H2에서 `DuplicateKeyException`이 오는지도 같이 확인 (「확인 필요」) |
| 성공 응답에 `accessToken`이 없다는 검사 | 하지 않음 | 01.4가 토큰을 더할 때 테스트를 고치지 않게 |
| 409 에러 코드 | `global/ErrorCode`에 `EMAIL_ALREADY_EXISTS`(409, 「이미 가입된 이메일이에요」) | 07 명세 |

## 테스트 케이스 표 (2026-12-01 승인)
| # | 분류 | 상황 (Given) | 동작 (When) | 기대 (Then) |
|---|---|---|---|---|
| 1 | 정상 | 빈 DB, `{ " New@B.com ", "abcd1234", " 홍길동 ", " 가나다건설 " }` | Access 없이 `POST /api/auth/signup` | 201, `data.member` = {id, name 홍길동, email new@b.com, role OWNER, companyId, companyName 가나다건설} |
| 2 | 정상 | #1 | 가입 | `company` 1행(name 가나다건설, 나머지 NULL·기본값), `member` 1행(OWNER·ACTIVE·company_id = 새 회사) |
| 3 | 정상 | #1 | 가입 | `password_hash`가 `$2` 시작, 원문과 다름, `matches` true |
| 4 | 경계 | 두 사람이 같은 비밀번호 | 각각 가입 | 해시가 서로 다름 |
| 5 | 예외 | `a@b.com` 회원 있음 | `" A@B.COM "` 가입 | 409 `EMAIL_ALREADY_EXISTS` 「이미 가입된 이메일이에요」, 행 수 그대로 |
| 6 | 예외 | INACTIVE `gone@b.com` | 같은 이메일 가입 | 409, 행 수 그대로 |
| 7 | 예외 | 중복 조회가 늘 '없음'인 가짜 + 이미 있는 이메일 | 가입 | 409, 회사 행도 남지 않음 (롤백) |
| 8 | 예외 | 비밀번호 규칙 위반 / 회사명 빈 값 | 가입 | 400 `INVALID_INPUT` + 그 칸 메시지, 저장 없음 |
| 9 | 정상 | #1 | 가입 | 응답 본문에 `password`·`passwordHash` 없음 |
| 10 | 정상 | 유효 입력 + 만료 Access 헤더 | 가입 | 201 |

## 결과
테스트 11/11 통과 (케이스 8을 비밀번호·회사명 둘로 나눔, 전체 525) · 리뷰 ✅ 반려 0 · 리팩터링 제안 2건(주석 중복, `OWNER` 글자 두 곳) 적용 안 함 · 범위 밖 없음 · H2에서 UK 위반이 `DuplicateKeyException`으로 오고 409·회사 행 롤백 확인 (`SignupRaceTest`, MySQL은 미확인) · 생성 id를 받는 `GeneratedId` 그릇 클래스 추가 (MyBatis가 record를 못 채움)
- → MySQL 확인 (12/01 #225 예진 리뷰, 로컬 MySQL 8.4): 같은 새 이메일로 10개 동시 가입 → 201 하나 + 409(`EMAIL_ALREADY_EXISTS`) 아홉, 500 없음, 회원·회사 각 1행 (회사 AUTO_INCREMENT는 10 오름 = 10개 모두 중복 조회를 통과한 뒤 UK에서 막히고 롤백). 위 「MySQL은 미확인」이 풀림
