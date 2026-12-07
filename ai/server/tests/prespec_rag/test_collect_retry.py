from prespec_rag import doc_index

from tests.prespec_rag.test_collect_queries import ITEM, QUERIES, env  # noqa: F401


def test_색인에_실패한_문서가_있으면_같은_검색어로_다시_수집할_때_그_문서를_다시_받는다(env, monkeypatch):  # noqa: F811
    results = iter([doc_index.FAILED, doc_index.INDEXED])

    def flaky_index(store, cand):
        env.embed += 1
        return next(results), 0

    monkeypatch.setattr(doc_index, "_index_one", flaky_index)
    doc_index.collect(ITEM, "질문", on_status=lambda s: None, queries=QUERIES)
    env.reset()

    report = doc_index.collect(ITEM, "질문", on_status=lambda s: None, queries=QUERIES)
    assert report["skipped"] is False
    assert (env.download, env.embed) == (1, 1)

    env.reset()
    report = doc_index.collect(ITEM, "질문", on_status=lambda s: None, queries=QUERIES)
    assert report["skipped"] is True
    assert (env.download, env.embed) == (0, 0)
