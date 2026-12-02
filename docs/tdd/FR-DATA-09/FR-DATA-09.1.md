# FR-DATA-09.1 사전규격 Client: 요청·응답
이슈 #323 · PR #363 · 수용 기준 [DATA.md 「FR-DATA-09.1」](../../requirements/DATA.md) · 커밋 수용 기준 d6c2b5f / Red 2b34b83 / Green 378ffba · `--fast`

## 빈틈 질문 (케이스 표 전, 2026-12-02)
| 질문 | 대안 | 고른 것 | 이유 |
|---|---|---|---|
| 포털 관문 XML 오류(`returnReasonCode`)를 받으면? | A 공고처럼 코드 있는 예외 / B 수용 기준대로 호출 예외 / C DATA-05로 미룸 | A | 30(키)·22(한도)를 구분해야 원인을 찾고 DATA-05가 쓸 수 있음. 공고 Client와 동작이 같음 |
| 사전규격 주소 설정·빈 위치 | A 새 설정값 `g2b.prespec-base-url` + 새 설정 클래스 / B 공고 `G2bClientConfig`에 빈 추가 / C `G2bClientProperties`에 칸 추가 | A | 공고 파일·테스트를 고치지 않음 (정한 것 5번) |

## 테스트 케이스 표 (2026-12-02 승인)
| # | 분류 | 상황 | 동작 | 기대 |
|---|---|---|---|---|
| 1 | 정상 | 서비스키 `a+b/c=` | `fetchPage("202611251400","202612021400", 2, 999)` | 경로 `…/ao/HrcspSsstndrdInfoService/getPublicPrcureThngInfoServc`, `type=json`·`inqryDiv=1`·`numOfRows=999`·`pageNo=2`·시작·끝·`ServiceKey=a%2Bb%2Fc%3D`, `%25` 없음 |
| 2 | 정상 | 샘플 `…__20260907-day.json` | 파싱 | `00`·241·1·10, 10건, 첫 건 `bfSpecRgstNo` `R26BD00271675`. `…-999.json`도 예외 없이 241건 |
| 3 | 정상 | 한 건에 `chgDt` `""`, 값 `null` 필드 | 파싱 | `""`·`null` 그대로(정제 없음), 원문 JSON을 파싱하면 입력 객체와 같음 |
| 4 | 예외 | `response.header.resultCode` `22`, `body` 없음 | 파싱 | 코드 있는 예외 `22`·메시지 |
| 5 | 예외 | 샘플 `…__inqryDiv2-20260921-day.json` (`ResponseError`, `08`) | 파싱 | 코드 있는 예외 `08` |
| 6 | 예외 | 포털 XML `returnReasonCode` `30` | 파싱 | 코드 있는 예외 `30` |
| 7 | 예외 | ① HTTP 500 ② 타임아웃 ③ 본문 `not json` ④ `00`인데 `body` 없음 | 호출 | 호출 예외, 메시지·cause에 서비스키(원문·인코딩) 없음 |
| 8 | 경계 | `items` ① 없음 ② `[]` ③ `""` ④ `null` ⑤ 객체 1개 | 파싱 | ①~④ 빈 목록, ⑤ 1건 |
| 9 | 예외 | 서비스키 `null`·`""` | 호출 | 설정 예외, HTTP 요청 없음 |
| 10 | 정상 | 설정을 주지 않음 | 빈 생성 | 사전규격 주소 기본값 `https://apis.data.go.kr/1230000/ao/HrcspSsstndrdInfoService` (공고 주소와 따로) |

## 결과
테스트 19/19 통과 (전체 백엔드 923) · 리뷰 ✅ 반려 0 · Red 뒤 테스트 변경 1건: 케이스 10 러너에서 `G2bClientConfig` 대신 `G2bClientProperties.defaults()` 빈 (`ApplicationContextRunner`에 변환기가 없어 `@Value Duration` "5s"가 안 바뀜, 지은 승인, 리뷰 "허용, 공고 주소 쪽 검증만 기본값 비교로 약해짐") · 리팩터링 제안 3건(상수 위치, 공고 코드와 중복 2건) 적용 안 함 → [backlog 방지은 12/02](../../backlog.md) · 막힌 것: test-writer가 spotless 실패 보고 → JDK 17 `--rerun-tasks`로 해결 ([troubleshooting.md 11/28](../../log/troubleshooting.md)과 같음)
- 리뷰 반영 (12/02, #363 예진 리뷰 참고 1번): 케이스 10 러너를 다시 진짜 `G2bClientConfig`로 올림. 러너에 Spring Boot 변환기(`ApplicationConversionService`)를 넣어 `@Value Duration`이 바뀌게 함 → 공고 주소 비교가 다시 실제 설정을 검증한다. 새 Client 타임아웃 테스트·설정 공통화(참고 2번)는 backlog 공통화 줄에 묶음
