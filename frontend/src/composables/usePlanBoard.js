import { ref } from 'vue'
import { getBoard } from '@/api/plans'

// FR-PLAN-01.9 보드 상태 (컴포저블). useWatchList와 같은 모양이다.
// load()로 보드(FR-PLAN-01.1)를 한 번 부르고 결과·로딩·에러 상태를 내준다. 라우터·화면에 기대지 않는다.
// - now는 부르기 시작할 때 한 번 만든다. 화면이 모든 카드에 이 값을 같이 내려준다.
// - 새로 부르기 시작하면 error만 비운다. 결과는 새 응답이 올 때까지 그대로 둔다.
// - 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다. 앞 요청의 성공·실패는 버린다.
export function usePlanBoard() {
  const loading = ref(false)
  const error = ref(null) // { code, message } 또는 null
  const items = ref([])
  const collectedAt = ref(null)
  const now = ref(new Date())

  let started = false // retry용. load를 부른 적이 없으면 false
  let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 상태에 반영한다

  function load() {
    started = true
    const requestId = ++latestRequest
    now.value = new Date()
    loading.value = true
    error.value = null

    getBoard().then(
      (body) => {
        if (requestId !== latestRequest) return
        items.value = body.items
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

  // 한 번 더. 불러오는 중이거나 load를 부른 적이 없으면 아무것도 안 한다.
  function retry() {
    if (loading.value || !started) return
    load()
  }

  return { loading, error, items, collectedAt, now, load, retry }
}
