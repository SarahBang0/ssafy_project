import { ref, watch } from 'vue'

import { getChangedBidNos } from '@/api/bidChanges'

// FR-BID-05 공고 카드 목록의 「변경됨」. source: () => 공고 카드 배열(없으면 null).
// 목록이 바뀔 때마다 서버에 한 번 묻고, 변경 내역이 있는 공고번호 Set을 돌려준다.
// 배지는 보조 정보라 실패하면 배지 없이 둔다.
const MAX_BID_NOS = 100 // 서버 상한 (BID.md FR-BID-05.4 4번)

export function useChangedBids(source) {
  const changed = ref(new Set())
  let latest = 0

  watch(
    () => (source() ?? []).map((bid) => bid.bidNoticeNo).filter(Boolean),
    async (bidNos) => {
      const seq = ++latest
      if (bidNos.length === 0) {
        changed.value = new Set()
        return
      }
      try {
        const body = await getChangedBidNos([...new Set(bidNos)].slice(0, MAX_BID_NOS))
        if (seq !== latest) return
        changed.value = new Set(Array.isArray(body?.changedBidNos) ? body.changedBidNos : [])
      } catch {
        if (seq === latest) changed.value = new Set()
      }
    },
    { immediate: true },
  )

  return changed
}
