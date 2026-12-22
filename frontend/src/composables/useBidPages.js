import { ref } from 'vue'

// FR-BOARD-03.9 「관련 공고」 검색 결과와 찜한 공고 목록이 같이 쓰는 20건씩 이어 받기.
// fetchPage(page)는 `{ items: 공고 배열, received: 서버가 준 줄 수, totalCount }`를 주는 함수다.
export const BID_PAGE_SIZE = 20

export function useBidPages() {
  // 'loading' | 'ready' | 'error' (첫 줄이 나오기 전까지의 상태)
  const phase = ref('loading')
  const items = ref([])
  // 'idle' | 'loading' | 'error' (줄이 있는 상태에서 다음 쪽)
  const moreState = ref('idle')
  const hasMore = ref(false)
  const now = ref(new Date())

  let generation = 0
  let fetchPage = null
  let nextPage = 1
  const seen = new Set()

  async function receive() {
    const mine = generation
    const page = nextPage
    let result
    try {
      result = await fetchPage(page)
    } catch {
      if (mine !== generation) return
      if (items.value.length) moreState.value = 'error'
      else phase.value = 'error'
      return
    }
    if (mine !== generation) return

    const fresh = result.items.filter((bid) => {
      if (seen.has(bid.bidNoticeNo)) return false
      seen.add(bid.bidNoticeNo)
      return true
    })
    nextPage = page + 1
    hasMore.value = result.received > 0 && page * BID_PAGE_SIZE < result.totalCount
    now.value = new Date()
    items.value = [...items.value, ...fresh]
    // 새로 늘어난 줄이 없는데 남은 쪽이 있으면 이어서 받는다 (모두 취소 · 중복인 쪽)
    if (!fresh.length && hasMore.value) {
      await receive()
      return
    }
    phase.value = 'ready'
    moreState.value = 'idle'
  }

  function start(fetcher) {
    generation++
    fetchPage = fetcher
    nextPage = 1
    seen.clear()
    items.value = []
    phase.value = 'loading'
    moreState.value = 'idle'
    hasMore.value = false
    receive()
  }

  // 실패한 뒤에 다시 부르면 실패한 그 쪽만 다시 받는다
  function loadMore() {
    if (phase.value !== 'ready' || !hasMore.value || moreState.value === 'loading') return
    moreState.value = 'loading'
    receive()
  }

  // 진행 중인 응답(첫 쪽 · 다음 쪽)을 모두 버린다
  function cancel() {
    generation++
    hasMore.value = false
    moreState.value = 'idle'
  }

  return { phase, items, moreState, hasMore, now, start, loadMore, cancel }
}
