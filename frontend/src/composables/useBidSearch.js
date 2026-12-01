import { ref } from 'vue'

// FR-BID-02.16 검색 상태 (컴포저블).
// 빈 껍데기: 상태 모양과 함수 시그니처만 있고 아무것도 부르지 않는다 (TDD Red).
export function useBidSearch() {
  const loading = ref(false)
  const error = ref(null)
  const items = ref([])
  const totalCount = ref(null)
  const page = ref(null)
  const size = ref(null)
  const collectedAt = ref(null)

  function search(_condition) {}

  function retry() {}

  return { loading, error, items, totalCount, page, size, collectedAt, search, retry }
}
