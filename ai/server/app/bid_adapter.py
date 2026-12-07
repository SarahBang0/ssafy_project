DOC_NOTICE = "읽을 수 있는 공고서가 없어 공고 정보만 보고 답했어요."


class BidAdapter:
    """원본 공고 RAG(bid_rag)를 RagFn 모양으로 감싼다."""

    def __init__(self, reader, *, data_dir, llm=None, embeddings=None, http_get=None, sleep=None):
        raise NotImplementedError

    def __call__(self, target_no: str, question: str):
        raise NotImplementedError
