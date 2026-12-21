import { ref } from 'vue'
import { searchBids } from '@/api/bids'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import { toSearchParams } from '@/utils/searchQuery'

// FR-BID-02.16 검색 상태 (컴포저블).
// search(조건)로 공고 검색을 부르고 결과·로딩·에러 상태를 내준다. 라우터·화면에 기대지 않는다.
// - 조건은 02.9 toSearchParams로 요청 파라미터로 바꿔 02.10 searchBids에 넘긴다. 한 쪽 개수 size=8을 붙인다 (FR-BID-02.25).
// - 새 검색을 시작하면 error만 비운다. 결과는 새 응답이 올 때까지 그대로 둔다.
// - 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다. 앞 요청의 성공·실패는 버린다.
// - 같은 조건 거르기·안내(토스트)는 하지 않는다.
// FR-BID-02.37: 사전규격 탭은 인자로 getPreSpecs를 넘겨 같은 상태 모양을 쓴다 (조건에서 분류·협상·기관 코드는 화면이 뺀다). 안 주면 공고 검색이다.
export function useBidSearch(fetchPage = searchBids) {
  const loading = ref(false)
  const error = ref(null) // { code, message } 또는 null
  const items = ref([])
  const totalCount = ref(null)
  const page = ref(null)
  const size = ref(null)
  const collectedAt = ref(null)

  let lastCondition = null // retry용. search를 부른 적이 없으면 null
  let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 상태에 반영한다

  function search(condition) {
    // 먼저 바꾼다: 여기서 던져도 loading이 true로 남지 않는다 (리뷰 제안)
    const params = { ...toSearchParams(condition), size: LIST_PAGE_SIZE }
    lastCondition = condition
    const requestId = ++latestRequest
    loading.value = true
    error.value = null

    fetchPage(params).then(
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

  // 마지막 조건으로 한 번 더. 불러오는 중이거나 search를 부른 적이 없으면 아무것도 안 한다.
  function retry() {
    if (loading.value || lastCondition === null) return
    search(lastCondition)
  }

  return { loading, error, items, totalCount, page, size, collectedAt, search, retry }
}
