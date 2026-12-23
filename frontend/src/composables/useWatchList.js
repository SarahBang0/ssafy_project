import { ref } from 'vue'
import { getWatches } from '@/api/watches'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'

// FR-WATCH-03.7 찜 목록 상태 (컴포저블). useBidSearch와 같은 모양이다.
// load(쪽, 거르기)로 내 찜 목록(FR-WATCH-01.5)을 마감 가까운 순으로 부르고 결과·로딩·에러 상태를 내준다. 라우터·화면에 기대지 않는다.
// - 쪽 크기는 size=8을 보낸다 (FR-BID-02.25, 전에는 보내지 않고 서버 기본값을 썼다). 응답의 size를 그대로 받는다.
// - FR-WATCH-03.10: 거르기 { status, type }는 값이 있을 때만 보낸다. 응답 counts(탭 건수)는 { all, active, closed, stopped }가 모두 수일 때만 쓰고 아니면 null.
// - FR-MYPAGE-01.22: 단계 거르기는 서버에 없어 화면이 거르므로, 그때만 size(100)를 넘겨 한 번에 많이 받는다. 안 주면 8.
// - 새로 부르기 시작하면 error만 비운다. 결과는 새 응답이 올 때까지 그대로 둔다.
//   단 counts는 실패하면 비운다: 고른 탭 · 종류와 다른 앞 응답의 건수가 남지 않게 (03.10 수용 기준 2번 「오류면 건수 없이 탭만」, PR #1160 리뷰)
// - 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다. 앞 요청의 성공·실패는 버린다.
const COUNT_KEYS = ['all', 'active', 'closed', 'stopped']

export function readCounts(value) {
  if (!value || typeof value !== 'object') return null
  return COUNT_KEYS.every((key) => Number.isFinite(value[key])) ? { ...value } : null
}

export function useWatchList() {
  const loading = ref(false)
  const error = ref(null) // { code, message } 또는 null
  const items = ref([])
  const totalCount = ref(null)
  const counts = ref(null)
  const page = ref(null)
  const size = ref(null)
  const collectedAt = ref(null)

  let lastArgs = null // retry용. load를 부른 적이 없으면 null
  let latestRequest = 0 // 요청마다 올리는 번호. 마지막 번호의 응답만 상태에 반영한다

  function load(targetPage, { status, type, size: pageSize } = {}) {
    lastArgs = [targetPage, { status, type, size: pageSize }]
    const requestId = ++latestRequest
    loading.value = true
    error.value = null

    const params = { page: targetPage, size: pageSize ?? LIST_PAGE_SIZE, sort: 'closeAt' }
    if (status) params.status = status
    if (type) params.type = type

    getWatches(params).then(
      (body) => {
        if (requestId !== latestRequest) return
        items.value = body.items
        page.value = body.page
        size.value = body.size
        totalCount.value = body.totalCount
        counts.value = readCounts(body.counts)
        collectedAt.value = body.collectedAt
        loading.value = false
      },
      (failure) => {
        if (requestId !== latestRequest) return
        error.value = { code: failure.code, message: failure.message }
        counts.value = null
        loading.value = false
      },
    )
  }

  // 마지막 조건으로 한 번 더. 불러오는 중이거나 load를 부른 적이 없으면 아무것도 안 한다.
  function retry() {
    if (loading.value || lastArgs === null) return
    load(...lastArgs)
  }

  return { loading, error, items, totalCount, counts, page, size, collectedAt, load, retry }
}
