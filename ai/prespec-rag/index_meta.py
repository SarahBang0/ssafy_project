"""
사전규격 메타데이터 색인 (RAG 1: F2001, F2002)

사용법
  python index_meta.py --show 1     # 색인 텍스트 1건만 출력 (임베딩 안 함, 크레딧 0)
  python index_meta.py --limit 50   # 50건만 먼저 색인해 보기
  python index_meta.py              # 전체 색인 (이미 색인된 건은 건너뜀)
  python index_meta.py --force      # 전체 다시 임베딩 (덮어쓰기, 건수는 그대로)
  python index_meta.py --no-prune   # 목록에 없는 ID 정리 단계를 끈다

전체 색인 끝에는 data/prespec_items.json 목록에 없는 ID를 색인에서 지운다 (--limit일 때는 하지 않음).
"""
import argparse

import config
import prespec_data as pd
import vector_store as vs


def main():
    """F2001, F2002 메타 색인 실행: 목록을 prespec_meta에 색인하고(이미 있는 ID는 임베딩하지 않음), 목록에 없는 ID를 정리한다"""
    parser = argparse.ArgumentParser()
    parser.add_argument("--limit", type=int, help="앞에서부터 N건만 색인")
    parser.add_argument("--force", action="store_true", help="이미 있는 항목도 다시 임베딩")
    parser.add_argument("--show", type=int, metavar="N", help="색인 텍스트 N건만 출력하고 종료")
    parser.add_argument("--no-prune", action="store_true", help="목록에 없는 ID를 색인에서 지우지 않음")
    args = parser.parse_args()

    items = pd.load_items()
    if args.limit:
        items = items[: args.limit]
    print(f"불러온 사전규격: {len(items)}건")

    if args.show:
        for it in items[: args.show]:
            print("\n" + "=" * 60)
            print(f"[청크 ID] {it['bfSpecRgstNo']}")
            print(pd.build_text(it))
            print("[메타데이터]", pd.build_metadata(it))
        return

    store = vs.get_store(config.META_COLLECTION)
    rows = [(it["bfSpecRgstNo"], pd.build_text(it), pd.build_metadata(it)) for it in items]

    def progress(done, total):
        print(f"\r  진행: {done}/{total}", end="", flush=True)

    added = vs.upsert(store, rows, skip_existing=not args.force, on_progress=progress)
    print()
    print(f"이번에 임베딩한 건수: {added}건")
    # 안전장치: 목록에 없는 ID가 색인에 남아 있으면 지운다 (일부만 색인하는 --limit일 때는 건너뜀)
    if args.limit or args.no_prune:
        print("목록에 없는 ID 정리: 건너뜀" + (" (--limit)" if args.limit else " (--no-prune)"))
    else:
        removed = vs.prune(store, {it["bfSpecRgstNo"] for it in items})
        print(f"목록에 없는 ID 정리: {len(removed)}건 삭제" + (f" ({', '.join(removed[:5])} …)" if removed else ""))
    total = vs.count(config.META_COLLECTION)
    print(f"'{config.META_COLLECTION}' 컬렉션 저장 청크 수: {total}건")
    if not args.limit and total != len(items):
        print("⚠️ 불러온 항목 수와 저장된 청크 수가 다릅니다. 확인이 필요합니다.")


if __name__ == "__main__":
    main()
