import { computed, ref, watch } from 'vue'

import { getWatchCounts } from '@/api/watches'
import { readCounts } from '@/composables/useWatchList'

// FR-MYPAGE-01.35 찜한 공고 탭 건수 { all, active, closed, stopped, preSpec }. 모르는 값은 null이고 화면은 그 숫자만 비운다.
// 응답 counts는 type만 반영한다. 그래서 지금 목록이 알려 주는 쪽은 목록 응답에서 얻고, 반대쪽만 size=1로 따로 묻는다.
// - 사전규격 탭: 사전규격 건수는 목록의 totalCount, 나머지 네 건수는 type 없는 요청의 counts
// - 다른 탭: 네 건수는 목록의 counts, 사전규격 건수는 type=PRE_SPEC 요청의 totalCount
// 새 값이 올 때까지 앞 값을 둔다 (탭을 옮길 때 숫자가 깜빡이지 않게). 실패하면 그쪽 값만 비운다.
const EMPTY = { all: null, active: null, closed: null, stopped: null }

export function useWatchTabCounts({ isPreSpec, loading, error, counts, totalCount }) {
  const statusCounts = ref(null)
  const preSpecCount = ref(null)

  // 목록 응답에서
  watch([loading, error, counts, totalCount], () => {
    if (loading.value) return
    if (isPreSpec()) preSpecCount.value = error.value ? null : totalCount.value
    else statusCounts.value = counts.value
  })

  // 반대쪽은 따로. 겹치면 마지막 요청만 반영한다
  let latestRequest = 0
  async function refreshCounts() {
    const requestId = ++latestRequest
    const wantsStatus = isPreSpec()
    let body = null
    try {
      body = await getWatchCounts(wantsStatus ? {} : { type: 'PRE_SPEC' })
    } catch {
      // 숫자만 비운다. 목록은 그대로 보인다
    }
    if (requestId !== latestRequest) return
    if (wantsStatus) statusCounts.value = readCounts(body?.counts)
    else preSpecCount.value = Number.isFinite(body?.totalCount) ? body.totalCount : null
  }

  const tabCounts = computed(() => ({
    ...(statusCounts.value ?? EMPTY),
    preSpec: preSpecCount.value,
  }))

  return { tabCounts, refreshCounts }
}
