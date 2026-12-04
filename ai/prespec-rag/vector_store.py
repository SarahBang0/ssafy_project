"""
NF2005 [Vector Store 영역] 컬렉션 생성·조회·색인 (도메인 지식 없음)
"""
from typing import Callable, Iterable

import chromadb
from langchain_chroma import Chroma

import config
from providers import get_embeddings


def get_store(collection: str, embeddings=None) -> Chroma:
    return Chroma(
        collection_name=collection,
        embedding_function=embeddings or get_embeddings(),
        persist_directory=str(config.CHROMA_DIR),
    )


def count(collection: str) -> int:
    """임베딩 없이 저장된 청크 수만 센다 (화면 표시용, F2002)"""
    if not config.CHROMA_DIR.exists():
        return 0
    client = chromadb.PersistentClient(path=str(config.CHROMA_DIR))
    try:
        return client.get_collection(collection).count()
    except Exception:  # 컬렉션이 아직 없음
        return 0


def existing_ids(store: Chroma, ids: list[str]) -> set[str]:
    """F2002, NF2001 이미 있는 청크: 이미 저장된 청크 ID만 골라낸다 (다시 임베딩하지 않게)"""
    if not ids:
        return set()
    return set(store.get(ids=ids, include=[])["ids"])


def upsert(
    store: Chroma,
    rows: Iterable[tuple[str, str, dict]],
    batch_size: int = config.EMBED_BATCH_SIZE,
    skip_existing: bool = True,
    on_progress: Callable[[int, int], None] | None = None,
) -> int:
    """F2001, F2002, F2005 청크 저장: rows는 (청크ID, 텍스트, 메타데이터) 목록
    같은 청크ID로 다시 넣으면 덮어쓰기만 일어난다 (중복 저장 없음).
    skip_existing=True면 이미 있는 ID는 임베딩하지 않아 크레딧을 아낀다.
    """
    rows = list(rows)
    added = 0
    for start in range(0, len(rows), batch_size):
        batch = rows[start:start + batch_size]
        if skip_existing:
            have = existing_ids(store, [r[0] for r in batch])
            batch = [r for r in batch if r[0] not in have]
        if batch:
            ids, texts, metas = zip(*batch)
            store.add_texts(texts=list(texts), metadatas=list(metas), ids=list(ids))
            added += len(batch)
        if on_progress:
            on_progress(min(start + batch_size, len(rows)), len(rows))
    return added


def prune(store: Chroma, keep_ids: set[str]) -> list[str]:
    """F2002 색인 정리: keep_ids에 없는 청크를 지운다 (임베딩 없음). 지운 ID 목록을 돌려준다."""
    stale = [i for i in store.get(include=[])["ids"] if i not in keep_ids]
    for start in range(0, len(stale), 500):
        store.delete(ids=stale[start:start + 500])
    return stale
