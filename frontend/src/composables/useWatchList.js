import { ref } from 'vue'

// FR-WATCH-03.7 찜 목록 상태 (빈 껍데기). 동작은 Green 단계에서 채운다.
export function useWatchList() {
  const loading = ref(false)
  const error = ref(null)
  const items = ref([])
  const totalCount = ref(null)
  const page = ref(null)
  const size = ref(null)
  const collectedAt = ref(null)

  function load() {}
  function retry() {}

  return { loading, error, items, totalCount, page, size, collectedAt, load, retry }
}
