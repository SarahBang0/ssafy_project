import pytest

from app.checklist import to_checklist


def _cite(n, **over):
    base = {
        "n": n,
        "title": f"규격서{n}.pdf",
        "loc": "3쪽",
        "url": f"https://x/{n}",
        "source_type": "규격서",
        "chunk_id": f"c{n}",
        "text": "본문",
        "score": 0.5,
        "source_n": n + 3,
    }
    base.update(over)
    return base


def _result(answer="", citations=None, notice="", doc_notice=""):
    return {
        "answer": answer,
        "citations": citations if citations is not None else [],
        "notice": notice,
        "doc_notice": doc_notice,
    }


def _items(out):
    return {s["name"]: s["items"] for s in out["sections"]}


def test_세_칸이_고정_순서로_나오고_항목은_표시를_뗀다():
    answer = (
        "## 제출 서류\n- [ ] 사업자등록증\n- [ ] 법인등기부\n\n"
        "## 투입 인력\n- [ ] 책임자 1명\n\n"
        "## 수행 실적\n- [ ] 유사 사업 실적\n"
    )

    out = to_checklist(_result(answer))

    assert [s["name"] for s in out["sections"]] == ["제출 서류", "투입 인력", "수행 실적"]
    assert [s["items"] for s in out["sections"]] == [
        ["사업자등록증", "법인등기부"],
        ["책임자 1명"],
        ["유사 사업 실적"],
    ]


def test_칸_순서가_뒤바뀌고_제목이_달라도_고정_순서와_이름으로_나온다():
    answer = (
        "## 수행 실적\n- [ ] 실적A\n\n"
        "## 1. 제출 서류 목록\n- [ ] 서류A\n\n"
        "## 투입인력\n- [ ] 인력A\n"
    )

    out = to_checklist(_result(answer))

    assert [s["name"] for s in out["sections"]] == ["제출 서류", "투입 인력", "수행 실적"]
    assert [s["items"] for s in out["sections"]] == [["서류A"], ["인력A"], ["실적A"]]


def test_세_칸_밖_제목은_버리고_같은_칸이_두_번이면_처음_블록만_쓴다():
    answer = (
        "## 제출 서류\n- [ ] 첫째\n\n"
        "## 기타\n- [ ] 기타항목\n\n"
        "## 제출 서류\n- [ ] 둘째\n"
    )

    out = to_checklist(_result(answer))

    assert len(out["sections"]) == 3
    assert _items(out)["제출 서류"] == ["첫째"]
    assert "기타항목" not in [i for s in out["sections"] for i in s["items"]]


def test_항목_표시_종류만_항목으로_인정하고_나머지_줄은_버린다():
    answer = (
        "## 제출 서류\n"
        "- [x] 가\n- [X] 나\n- 다\n* 라\n  - 마\n-바\n---\n일반 문장\n"
    )

    out = to_checklist(_result(answer))

    assert _items(out)["제출 서류"] == ["가", "나", "다", "라", "마"]


def test_빈_항목과_확인되지_않음_항목은_버리고_답에_없는_칸은_빈_목록이다():
    answer = (
        "## 제출 서류\n- [ ] \n- [ ] 서류A\n\n"
        "## 투입 인력\n- 규격서에서 확인되지 않음\n"
    )

    out = to_checklist(_result(answer))

    assert _items(out) == {"제출 서류": ["서류A"], "투입 인력": [], "수행 실적": []}


def test_근거_표시는_그대로_두고_근거는_네_키만_남긴다():
    answer = "## 제출 서류\n- [ ] 사업자등록증 [근거 2]\n"
    cites = [_cite(1), _cite(2)]

    out = to_checklist(_result(answer, cites))

    assert _items(out)["제출 서류"] == ["사업자등록증 [근거 2]"]
    assert out["citations"] == [
        {"n": 1, "title": "규격서1.pdf", "location": "3쪽", "url": "https://x/1"},
        {"n": 2, "title": "규격서2.pdf", "location": "3쪽", "url": "https://x/2"},
    ]
    assert all(set(c) == {"n", "title", "location", "url"} for c in out["citations"])


def test_근거에_loc가_없고_url이_빈_문자열이면_location은_빈_문자열_url은_None이다():
    cite = _cite(1, url="")
    del cite["loc"]

    out = to_checklist(_result("", [cite]))

    assert out["citations"][0]["location"] == ""
    assert out["citations"][0]["url"] is None


@pytest.mark.parametrize(
    "result, notice, doc_notice",
    [
        (_result(notice="", doc_notice=""), None, None),
        (_result(notice="안내", doc_notice="규격서 없음"), "안내", "규격서 없음"),
        ({"answer": "", "citations": [], "notice": "안내"}, "안내", None),
    ],
    ids=["빈문자열은_None", "문구는_그대로", "doc_notice_키_없음"],
)
def test_notice와_docNotice는_빈_값이면_None이고_아니면_그대로다(result, notice, doc_notice):
    out = to_checklist(result)

    assert out["notice"] == notice
    assert out["docNotice"] == doc_notice


def test_답과_근거가_비어_있어도_세_칸은_빈_목록으로_나온다():
    out = to_checklist(_result("", []))

    assert [s["name"] for s in out["sections"]] == ["제출 서류", "투입 인력", "수행 실적"]
    assert [s["items"] for s in out["sections"]] == [[], [], []]
    assert out["citations"] == []
