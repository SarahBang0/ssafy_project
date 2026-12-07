# FR-NOTI-01.5 새 댓글

이슈 #850 · PR (미정) (01.4 위에 쌓음) · 수용 기준 [NOTI.md 「FR-NOTI-01.5」](../../requirements/NOTI.md) · 커밋 Red (미정) / Green (미정) · `--fast`

## 빈틈 질문

- 새로 물을 빈틈 없음 (정한 것 9·14와 수용 기준이 자세함). 지은 님이 「01.3~01.6을 빠른 모드로 이어서, 마지막에 PR 한 번에 승인」으로 정해 케이스 표는 따로 승인받지 않았다 (12/07).
- 정한 것(작은 선택): 알림 부품 `CommentNotifier.notifyNewComment(postId, commentId, writerId)`를 `notification` 패키지에 두고, `CommentCreateService.create`가 댓글을 저장하고 다시 읽은 뒤 한 줄로 부른다 (정한 것 9의 「호출 한 줄」). 실패는 `CommentCreateService`에서 잡아 WARN 한 줄(예외 클래스 이름과 글·댓글 id만, 내용 없음)로 남긴다. `CommentCreateService`에는 `@Transactional`이 없어 알림 실패가 댓글을 되돌리지 않는다.

## 테스트 케이스 표

A가 쓴 글이 기본. 쓰기는 `POST` 댓글 API(컨트롤러) 또는 `CommentCreateService`.

| # | 분류 | 상황 | 동작 | 기대 | 기준 |
|---|---|---|---|---|---|
| 1 | 정상 | B가 A의 글에 댓글 | 댓글 쓰기 | A에게 1건: `COMMENT_NEW`, 대상 = 댓글 id, 이동 = 글 id | 1 |
| 2 | 정상 | B가 댓글 둘 | 댓글 쓰기 2번 | A에게 2건 | 1 |
| 3 | 예외 | A가 자기 글에 댓글 / 자기 댓글에 답글 | 댓글 쓰기 | 알림 없음 | 2 |
| 4 | 정상 | C의 댓글에 B가 답글 | 답글 쓰기 | A에게 1건, C에게는 없음 | 2 |
| 5 | 예외 | A가 탈퇴(INACTIVE) | B가 댓글 쓰기 | 알림 없음, 댓글은 저장 | 3 |
| 6 | 예외 | 알림 저장이 예외를 던짐 | 댓글 쓰기 (컨트롤러) | 201, 댓글 저장됨 | 4 |

## 결과

(미정)
