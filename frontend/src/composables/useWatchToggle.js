import { reactive } from 'vue'

import { unwatchBid, unwatchPreSpec, watchBid, watchPreSpec } from '@/api/watches'
import { useAuthStore } from '@/stores/auth'
import { useWatchRemoveStore } from '@/stores/watchRemove'

// 하트 토글 (FR-WATCH-01.5). 부른 쪽(화면)마다 상태가 따로다.
// 번호별로 누른 값을 덮어써서, 같은 번호 카드가 여럿이어도 같이 바뀌고 같이 되돌아간다.
const API = {
  bid: { watch: watchBid, unwatch: unwatchBid, notFound: 'BID_NOT_FOUND' },
  preSpec: { watch: watchPreSpec, unwatch: unwatchPreSpec, notFound: 'PRE_SPEC_NOT_FOUND' },
}

// kind: 'bid' | 'preSpec'
export function useWatchToggle(kind) {
  const api = API[kind]
  const auth = useAuthStore()
  const removeConfirm = useWatchRemoveStore()
  const overrides = reactive(new Map())
  const pending = reactive(new Set())
  // 세대 번호: reset()이 올린다. 요청이 끝났을 때 번호가 달라졌으면 그 요청은 옛 화면 값에 대한 것이라 아무것도 건드리지 않는다.
  let generation = 0

  function isWatched(no, serverWatched) {
    return overrides.has(no) ? overrides.get(no) : serverWatched
  }

  function isPending(no) {
    return pending.has(no)
  }

  // 결과: null 성공(또는 401로 로그인이 비워져 안내 없음) | 'login-required' | 'not-found' | 'watch-failed' | 'unwatch-failed'
  // | 'canceled' 해제 확인 창에서 풀지 않았다 (FR-WATCH-01.10, 안내 없음)
  async function toggle(no, serverWatched) {
    if (!auth.isLoggedIn) return 'login-required'
    // 진행 중이면 요청도 값 변경도 없다 (연타)
    if (pending.has(no)) return null

    const before = isWatched(no, serverWatched)
    // 해제는 먼저 묻는다. 찜하기는 기다림 없이 바로 채운다.
    if (before) {
      if (!(await removeConfirm.ask())) return 'canceled'
      // 답을 기다리는 사이에 상태가 바뀌었을 수 있다
      if (!auth.isLoggedIn) return 'login-required'
      if (pending.has(no)) return null
    }

    const startedGeneration = generation
    const hadOverride = overrides.has(no)
    const previous = overrides.get(no)
    overrides.set(no, !before)
    pending.add(no)
    try {
      await (before ? api.unwatch(no) : api.watch(no))
      return null
    } catch (error) {
      // 요청 중에 화면이 서버 값을 다시 불러왔으면 되돌릴 것도 알릴 것도 없다
      if (startedGeneration !== generation) return null
      // 누르기 전 상태로 되돌린다 (덮어쓴 값이 없었으면 서버값을 다시 따른다)
      if (hadOverride) overrides.set(no, previous)
      else overrides.delete(no)
      // 재발급 실패로 로그인이 비워진 401은 안내를 열지 않는다 (실패 종류 없음)
      if (error?.status === 401 && !auth.isLoggedIn) return null
      if (error?.status === 404 && error.code === api.notFound) return 'not-found'
      return before ? 'unwatch-failed' : 'watch-failed'
    } finally {
      pending.delete(no)
    }
  }

  // 화면이 서버 값을 다시 불러오면 덮어쓴 값을 지우고 세대를 올린다 (진행 중 요청의 pending 정리는 그대로)
  function reset() {
    generation += 1
    overrides.clear()
  }

  return { isWatched, isPending, toggle, reset }
}
