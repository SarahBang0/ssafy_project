"""ChromaDB 컬렉션과 임베딩 (설계 2.3).

컬렉션 2개: bid_meta(공고당 1청크, ID=공고번호) / bid_docs(공고 첨부 + 공통 규정).
컬렉션을 만들 때 임베딩 모델명을 컬렉션 메타데이터에 적어 두고,
다른 모델로 같은 컬렉션에 넣으려 하면 막는다 (차원·의미가 섞이지 않게).
"""
import chromadb
from langchain_chroma import Chroma
from langchain_core.embeddings import DeterministicFakeEmbedding

BID_META = "bid_meta"
BID_DOCS = "bid_docs"
FAKE_MODEL = "fake-embedding-64"


class StoreError(RuntimeError):
    pass


def make_embeddings(model, api_key=None, base_url=None, fake=False):
    """fake=True면 API 키 없이 쓰는 가짜 임베딩 (테스트용, 의미 검색은 안 됨)."""
    if fake:
        return DeterministicFakeEmbedding(size=64), FAKE_MODEL
    if not api_key:
        raise StoreError("LLM 키 설정이 없습니다. .env를 확인하세요")  # F2012 문구, 값은 표시 안 함
    from langchain_openai import OpenAIEmbeddings
    return OpenAIEmbeddings(model=model, api_key=api_key, base_url=base_url, max_retries=3), model


def open_collection(name, embeddings, model_name, persist_dir):
    """컬렉션을 열거나 만든다. 만든 모델과 지금 모델이 다르면 StoreError."""
    client = chromadb.PersistentClient(path=str(persist_dir))
    store = Chroma(
        collection_name=name,
        embedding_function=embeddings,
        client=client,
        collection_metadata={"hnsw:space": "cosine", "embedding_model": model_name},
    )
    made_with = (store._collection.metadata or {}).get("embedding_model")
    if made_with and made_with != model_name:
        raise StoreError(
            f"'{name}' 컬렉션은 {made_with}로 만들어졌는데 지금 모델은 {model_name}입니다. "
            f"{persist_dir} 폴더를 지우고 다시 색인하세요"
        )
    return store


def count(store):
    return store._collection.count()


def all_ids(store):
    return set(store._collection.get(include=[])["ids"])
