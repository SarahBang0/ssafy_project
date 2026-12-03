import { ref } from 'vue'

// FR-MATCH-01.13 맞춤 목록 상태 (컴포저블). 빈 껍데기: 아직 부를 함수를 부르지 않는다.
export function useRecommendedList(fetcher) {
  void fetcher
  const loading = ref(false)
  const error = ref(null)
  const items = ref([])
  const page = ref(null)
  const size = ref(null)
  const totalCount = ref(null)
  const collectedAt = ref(null)

  function load(params) {
    void params
  }

  function retry() {}

  return { loading, error, items, page, size, totalCount, collectedAt, load, retry }
}
