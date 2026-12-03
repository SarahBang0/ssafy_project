import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'

// FR-MATCH-01.13 맞춤 목록 상태 (컴포저블). useWatchList와 같은 모양이다.
// 부를 함수(fetcher)를 받는다. 01.10의 getRecommendedBids·getRecommendedPreSpecs 중 하나를 넘겨 쓴다.
// load(params)는 받은 값 그대로 fetcher를 불러 결과·로딩·에러 상태를 내준다. 라우터·화면에 기대지 않는다.
// - 새로 부르기 시작하면 error만 비운다. 결과는 새 응답이 올 때까지 그대로 둔다.
// - 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다. 앞 요청의 성공·실패는 버린다.
// - 401인데 로그인 상태가 비었으면(인터셉터가 로그인으로 보내는 중) error도 loading도 바꾸지 않는다.
// - error에는 받은 ApiError를 그대로 넣는다 (status까지). useBidSearch·useWatchList는 { code, message }만 복사한다.
export function useRecommendedList(fetcher) {
  const loading = ref(false)
  const error = ref(null) // 받은 ApiError 그대로 또는 null
  const items = ref([])
  const page = ref(null)
  const size = ref(null)
  const totalCount = ref(null)
  const collectedAt = ref(null)

  let lastParams = null // retry용. load를 부른 적이 없으면 null
  let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 상태에 반영한다

  function load(params) {
    lastParams = params
    const requestId = ++latestRequest
    loading.value = true
    error.value = null

    fetcher(params).then(
      (body) => {
        if (requestId !== latestRequest) return
        items.value = body.items
        page.value = body.page
        size.value = body.size
        totalCount.value = body.totalCount
        collectedAt.value = body.collectedAt ?? null
        loading.value = false
      },
      (failure) => {
        if (requestId !== latestRequest) return
        if (failure?.status === 401 && !useAuthStore().isLoggedIn) return
        error.value = failure
        loading.value = false
      },
    )
  }

  // 마지막 params로 한 번 더. 불러오는 중이거나 load를 부른 적이 없으면 아무것도 안 한다.
  function retry() {
    if (loading.value || lastParams === null) return
    load(lastParams)
  }

  return { loading, error, items, page, size, totalCount, collectedAt, load, retry }
}
