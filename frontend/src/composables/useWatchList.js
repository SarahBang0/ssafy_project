import { ref } from 'vue'
import { getWatches } from '@/api/watches'

// FR-WATCH-03.7 찜 목록 상태 (컴포저블). useBidSearch와 같은 모양이다.
// load(쪽)으로 내 찜 목록(FR-WATCH-01.5)을 마감 가까운 순으로 부르고 결과·로딩·에러 상태를 내준다. 라우터·화면에 기대지 않는다.
// - 쪽 크기(size)는 보내지 않는다. 서버 기본값을 쓰고 응답의 size를 그대로 받는다.
// - 새로 부르기 시작하면 error만 비운다. 결과는 새 응답이 올 때까지 그대로 둔다.
// - 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다. 앞 요청의 성공·실패는 버린다.
export function useWatchList() {
  const loading = ref(false)
  const error = ref(null) // { code, message } 또는 null
  const items = ref([])
  const totalCount = ref(null)
  const page = ref(null)
  const size = ref(null)
  const collectedAt = ref(null)

  let lastPage = null // retry용. load를 부른 적이 없으면 null
  let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 상태에 반영한다

  function load(targetPage) {
    lastPage = targetPage
    const requestId = ++latestRequest
    loading.value = true
    error.value = null

    getWatches({ page: targetPage, sort: 'closeAt' }).then(
      (body) => {
        if (requestId !== latestRequest) return
        items.value = body.items
        page.value = body.page
        size.value = body.size
        totalCount.value = body.totalCount
        collectedAt.value = body.collectedAt
        loading.value = false
      },
      (failure) => {
        if (requestId !== latestRequest) return
        error.value = { code: failure.code, message: failure.message }
        loading.value = false
      },
    )
  }

  // 마지막 쪽으로 한 번 더. 불러오는 중이거나 load를 부른 적이 없으면 아무것도 안 한다.
  function retry() {
    if (loading.value || lastPage === null) return
    load(lastPage)
  }

  return { loading, error, items, totalCount, page, size, collectedAt, load, retry }
}
