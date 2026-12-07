"""ChromaDB 컬렉션과 임베딩.

컬렉션 하나 bid_docs(공고 첨부 청크). 컬렉션을 만들 때 임베딩 모델명을 컬렉션 메타데이터에 적어 두고,
다른 모델로 같은 컬렉션에 넣으려 하면 막는다 (차원·의미가 섞이지 않게).
"""
import chromadb
from langchain_chroma import Chroma

BID_DOCS = "bid_docs"


class StoreError(RuntimeError):
    pass


def make_embeddings(model, api_key, base_url):
    from langchain_openai import OpenAIEmbeddings
    # 프록시(GMS)를 거치므로 토큰 배열 대신 문자열을 그대로 보낸다
    return OpenAIEmbeddings(model=model, api_key=api_key, base_url=base_url, max_retries=3,
                            check_embedding_ctx_length=False)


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
