import { ref, shallowRef } from 'vue'

import { useAuthStore } from '@/stores/auth'

// FR-MYPAGE-01.2 입찰 관리 요약의 구역 하나가 쓰는 요청 상태 (컴포저블). 구역마다 하나씩 만든다.
// 화면에 들어올 때 load()를 한 번 부르고, 실패하면 「다시 시도」가 retry()로 그 구역만 다시 부른다.
// - phase: 'loading' | 'ready' | 'error'. data는 마지막으로 반영한 응답이다.
// - 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다 (앞 요청의 성공·실패는 버린다).
// - 401인데 로그인 상태가 비었으면(인터셉터가 로그인으로 보내는 중) 오류를 띄우지 않고 로딩으로 둔다.
// - retry()는 실패 상태일 때만, 이미 다시 부르는 중이 아닐 때만 한 번 부른다 (연타 방지).
// - reload()는 상태와 상관없이 phase를 'loading'으로 돌리고 다시 부른다 (FR-MATCH-01.25: 조건을 저장하면 두 박스를 새로 부른다). 앞 요청의 응답은 버린다.
export function useSummaryRequest(fetcher) {
  const auth = useAuthStore()
  const phase = ref('loading')
  const data = shallowRef(null)
  const retrying = ref(false)

  let latestRequest = 0

  async function load() {
    const requestId = ++latestRequest
    try {
      const result = await fetcher()
      if (requestId !== latestRequest) return
      data.value = result
      phase.value = 'ready'
    } catch (error) {
      if (requestId !== latestRequest) return
      phase.value = error?.status === 401 && !auth.isLoggedIn ? 'loading' : 'error'
    } finally {
      if (requestId === latestRequest) retrying.value = false
    }
  }

  function retry() {
    if (phase.value !== 'error' || retrying.value) return
    retrying.value = true
    load()
  }

  function reload() {
    phase.value = 'loading'
    retrying.value = false
    load()
  }

  return { phase, data, retrying, load, retry, reload }
}
