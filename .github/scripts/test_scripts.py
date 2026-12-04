"""area_label.py · review_reply.py · re_review.py 시험 (#433).
실행: python .github/scripts/test_scripts.py  → 마지막 줄 OK면 통과
스크립트를 고치면 이 시험을 돌리고, 새 경우를 한 줄씩 더한다.
"""

import contextlib
import io
import json
import unittest
from unittest import mock

import re_review
from area_label import labels_for, plan
from re_review import has_work, message, waiting
from review_reply import judge


class AreaLabel(unittest.TestCase):
    def test_제목의_FR_영역으로_라벨을_정한다(self):
        for title, want in [
            ("[FR-MATCH-01.8] GET /api/pre-specs/recommended", ["영역: 맞춤 공고"]),
            ("[FR-DATA-05] 수집 이력 (~12/3)", ["영역: 공고 수집"]),
            ("[chore] FR-USER-04 세부 요구사항 정리", ["영역: 회원"]),
            ("[chore] FR-WATCH-01·FR-PLAN-01 화면 문구", ["영역: 입찰 준비 보드", "영역: 찜·메모"]),
            ("[chore] CI 추가", []),
            ("[BUG-172] 검색 정렬이 다름", []),
            ("[NFR-03] 응답 시간", []),
            ("fr-match-01 소문자는 ID가 아님", []),
        ]:
            with self.subTest(title):
                self.assertEqual(labels_for(title), want)

    def test_사전규격_화면은_사전규격_라벨이_된다(self):
        self.assertEqual(labels_for("[FR-PRESPEC-01.1] 사전규격 상세"), ["영역: 사전규격"])

    def test_처음_보는_영역은_코드_그대로_라벨이_된다(self):
        self.assertEqual(labels_for("[FR-REPORT-01] 보고서"), ["영역: REPORT"])

    def test_모자란_라벨만_더하고_다른_영역_라벨은_뗀다(self):
        # (제목, 지금 라벨) → (더할 것, 뗄 것)
        self.assertEqual(
            plan("[FR-MATCH-01.8] x", ["담당: 백엔드"]), (["영역: 맞춤 공고"], [])
        )
        self.assertEqual(plan("[FR-MATCH-01.8] x", ["영역: 맞춤 공고"]), ([], []))
        self.assertEqual(
            plan("[FR-PLAN-01.5] x", ["영역: 맞춤 공고", "차수: 1차 MVP"]),
            (["영역: 입찰 준비 보드"], ["영역: 맞춤 공고"]),
        )

    def test_제목에_FR이_없으면_손으로_단_영역_라벨을_건드리지_않는다(self):
        self.assertEqual(plan("[BUG-172] x", ["영역: 공고 조회"]), ([], []))


def review(who, at, state="APPROVED", body=""):
    return {"user": who, "at": f"2026-12-02T{at}:00Z", "state": state, "body": body}


def comment(who, at):
    return {"user": who, "at": f"2026-12-02T{at}:00Z"}


NOTE = "승인할게요.\n\n**참고 (머지 막지 않음)**\n- 테스트 하나 더"


class ReviewReply(unittest.TestCase):
    def ok(self, *args):
        self.assertEqual(judge("jieun", *args)[0], "success")

    def bad(self, *args):
        self.assertEqual(judge("jieun", *args)[0], "failure")

    def test_리뷰가_없으면_통과(self):
        self.ok([], [], [])

    def test_참고가_없는_승인은_통과(self):
        self.ok([review("yejin", "10:00", body="승인할게요. 참고로 잘 봤어요")], [], [])

    def test_참고가_있는_승인은_답글_전까지_실패(self):
        r = [review("yejin", "10:00", body=NOTE)]
        self.bad(r, [], [])
        self.ok(r, [comment("jieun", "10:05")], [])

    def test_참고_제목의_여러_모양을_알아본다(self):
        for head in [
            "**참고 (머지 막지 않음)**",
            "참고 (머지 막지 않음)",
            "## 참고 (안 고쳐도 돼요)",
            "### 참고",
            "- 참고 (머지 막지 않음): 이름이 달라요",
            "**참고 (이 PR에서 안 고쳐도 돼요)**",
            "**참고**: 이름이 달라요",
        ]:
            with self.subTest(head):
                self.bad([review("yejin", "10:00", body=f"좋아요\r\n\r\n{head}\r\n1. 하나")], [], [])

    def test_할_일이_없다고_적은_참고는_통과(self):
        for head in ["**참고 (고칠 필요 없음)**", "**참고**: 없음", "참고 없음"]:
            with self.subTest(head):
                self.ok([review("yejin", "10:00", body=f"{head}\n- 확인한 것")], [], [])

    def test_변경_요청은_참고가_없어도_답글이_필요하다(self):
        r = [review("yejin", "10:00", state="CHANGES_REQUESTED", body="고쳐 주세요")]
        self.bad(r, [], [])
        self.ok(r, [comment("jieun", "10:30")], [])

    def test_리뷰보다_먼저_단_답글은_세지_않는다(self):
        self.bad([review("yejin", "10:00", body=NOTE)], [comment("jieun", "09:50")], [])

    def test_답글_뒤에_새_참고가_오면_다시_실패(self):
        r = [review("yejin", "10:00", body=NOTE), review("yejin", "11:00", body=NOTE)]
        self.bad(r, [comment("jieun", "10:30")], [])

    def test_답글_뒤의_참고_없는_승인은_그대로_통과(self):
        r = [
            review("yejin", "10:00", state="CHANGES_REQUESTED", body="고쳐 주세요"),
            review("yejin", "11:00", body="확인했어요"),
        ]
        self.ok(r, [comment("jieun", "10:30")], [])

    def test_상대의_답글은_작성자_답글이_아니다(self):
        self.bad([review("yejin", "10:00", body=NOTE)], [comment("yejin", "10:05")], [])

    def test_줄_댓글도_답글이_필요하고_줄_답글도_답글이다(self):
        self.bad([], [], [comment("yejin", "10:00")])
        self.ok([], [], [comment("yejin", "10:00"), comment("jieun", "10:10")])

    def test_줄_댓글에_상대가_단_마무리_답글은_답글을_또_요구하지_않는다(self):
        done = {**comment("yejin", "10:20"), "reply": True}
        self.ok([], [], [comment("yejin", "10:00"), comment("jieun", "10:10"), done])

    def test_작성자가_리뷰로_단_답글도_답글이다(self):
        r = [
            review("yejin", "10:00", body=NOTE),
            review("jieun", "10:20", state="COMMENTED", body="반영했어요"),
        ]
        self.ok(r, [], [])

    def test_작성자_자신의_글과_봇은_답글을_요구하지_않는다(self):
        self.ok([review("jieun", "10:00", state="COMMENTED", body=NOTE)], [], [])
        self.ok([review("github-actions[bot]", "10:00", body=NOTE)], [], [comment("x[bot]", "10:00")])


class ReReview(unittest.TestCase):
    def test_마지막_판정이_변경_요청인_리뷰어에게만_보낸다(self):
        asked = review("yejin", "10:00", state="CHANGES_REQUESTED")
        for name, reviews, want in [
            ("리뷰 없음", [], []),
            ("승인만", [review("yejin", "10:00")], []),
            ("변경 요청", [asked], ["yejin"]),
            ("변경 요청 뒤 승인", [asked, review("yejin", "11:00")], []),
            ("승인 뒤 변경 요청", [review("yejin", "09:00"), asked], ["yejin"]),
            ("변경 요청 뒤 코멘트", [asked, review("yejin", "11:00", state="COMMENTED")], ["yejin"]),
            ("변경 요청을 취소함", [review("yejin", "10:00", state="DISMISSED")], []),
            ("순서가 섞여 와도 시각으로", [review("yejin", "11:00"), asked], []),
        ]:
            with self.subTest(name):
                self.assertEqual(waiting(reviews, "jieun"), want)

    def test_리뷰어가_직접_push하면_자신에게_보내지_않는다(self):
        self.assertEqual(waiting([review("yejin", "10:00", state="CHANGES_REQUESTED")], "yejin"), [])

    def test_develop을_받기만_한_push는_보내지_않는다(self):
        old, fix, merge = ({"sha": s, "parents": n} for s, n in [("old", 1), ("fix", 1), ("merge", 2)])
        for name, pushed, commits, want in [
            ("고친 커밋", {"fix"}, [old, fix], True),
            ("머지 커밋과 develop의 남의 커밋", {"merge", "남의 것"}, [old, merge], False),
            ("고친 커밋과 develop 받기", {"fix", "merge", "남의 것"}, [old, fix, merge], True),
            ("강제 push라 비교하지 못함", None, [fix], True),
        ]:
            with self.subTest(name):
                self.assertEqual(has_work(pushed, commits), want)

    def test_글에_PR_링크와_보낸_사람과_리뷰어가_있다(self):
        pr = {"number": 7, "title": "[chore] 제목", "html_url": "https://x/7"}
        self.assertEqual(
            message(pr, "jieun", ["yejin"]),
            "🔁 다시 승인 요청 · [#7 [chore] 제목](https://x/7) · jieun → 리뷰어 yejin",
        )

    def test_브랜치로_열린_PR을_찾고_Draft와_PR이_없는_브랜치는_보내지_않는다(self):
        def pr(draft):
            return {"number": 7, "title": "제목", "html_url": "https://x/7", "draft": draft, "base": {"ref": "develop"}}

        for name, prs, want in [
            ("열린 PR", [pr(False)], "🔁 다시 승인 요청 · [#7 제목](https://x/7) · jieun → 리뷰어 yejin"),
            ("Draft", [pr(True)], "fix/1 열린 PR이 없어 보내지 않음"),
            ("PR 없음", [], "fix/1 열린 PR이 없어 보내지 않음"),
        ]:

            def gh(*args):
                if "repos/o/r/pulls" in args:
                    self.assertIn("head=o:fix/1", args)
                    return json.dumps(prs)
                return "new" if args[-1] == ".commits[].sha" else json.dumps({"sha": "new", "parents": 1})

            out = io.StringIO()
            with (
                self.subTest(name),
                mock.patch.dict("os.environ", {"GITHUB_REPOSITORY": "o/r", "ACTOR": "jieun"}),
                mock.patch.object(re_review, "gh", gh),
                mock.patch.object(re_review, "fetch", lambda *_: [review("yejin", "10:00", state="CHANGES_REQUESTED")]),
                contextlib.redirect_stdout(out),
            ):
                re_review.main("fix/1", "old", "new", False)
                self.assertEqual(out.getvalue().strip(), want)


if __name__ == "__main__":
    unittest.main()
