import { beforeEach, describe, expect, it, vi } from 'vitest'
import { computed } from 'vue'

import ApiError from '@/api/ApiError'
import { unwatchBid, unwatchPreSpec, watchBid, watchPreSpec } from '@/api/watches'
import { confirmRemove } from '@/components/watch/__tests__/watchTestHelpers'
import { useAuthStore } from '@/stores/auth'
import { useWatchRemoveStore } from '@/stores/watchRemove'
import { useWatchToggle } from '../useWatchToggle.js'

// FR-WATCH-01.5 하트 토글 (docs/tdd/FR-WATCH-01/FR-WATCH-01.5.md 케이스 7~18)
// 찜 API(01.5 API 모듈)는 목이다. 요청마다 손에 쥔 deferred를 돌려주고 테스트가 원하는 때 푼다.
vi.mock('@/api/watches', () => ({
  watchBid: vi.fn(),
  unwatchBid: vi.fn(),
  watchPreSpec: vi.fn(),
  unwatchPreSpec: vi.fn(),
}))

const NO = 'R26BK01736987'

beforeEach(() => {
  vi.resetAllMocks()
})

function login() {
  useAuthStore().setLogin({ accessToken: 'access-token', member: { id: 1 } })
}

// 다음 한 번의 호출을 응답이 오지 않은 채로 붙잡는다
function hold(apiFn) {
  const request = {}
  apiFn.mockReturnValueOnce(
    new Promise((resolve, reject) => {
      request.resolve = resolve
      request.reject = reject
    }),
  )
  return request
}

const apiError = (code, status) => new ApiError({ code, message: `${code} 메시지`, status })

describe('useWatchToggle bid (FR-WATCH-01.5)', () => {
  it('[7] 로그인 상태에서 찜하지 않은 하트를 누르면 응답 전에 isWatched가 true가 된다', () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(watchBid)

    toggle.toggle(NO, false)

    expect(toggle.isWatched(NO, false)).toBe(true)
  })

  it('[7] 누르면 watchBid가 그 번호로 한 번 불린다', () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(watchBid)

    toggle.toggle(NO, false)

    expect(watchBid).toHaveBeenCalledTimes(1)
    expect(watchBid).toHaveBeenCalledWith(NO)
    expect(unwatchBid).not.toHaveBeenCalled()
  })

  it('[7] 성공하면 결과 null을 돌려주고 true 그대로 둔다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)

    const result = toggle.toggle(NO, false)
    request.resolve({ watchId: 1, stage: 'NOTICE' })

    expect(await result).toBeNull()
    expect(toggle.isWatched(NO, false)).toBe(true)
  })

  it('[7] isWatched를 읽는 computed가 누르는 순간 바뀐다 (반응형)', () => {
    login()
    const toggle = useWatchToggle('bid')
    const watched = computed(() => toggle.isWatched(NO, false))
    hold(watchBid)
    expect(watched.value).toBe(false)

    toggle.toggle(NO, false)

    expect(watched.value).toBe(true)
  })

  it('[8] 찜한 하트를 누르고 「해제」를 답하면 isWatched가 false가 된다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(unwatchBid)

    toggle.toggle(NO, true)
    await confirmRemove()

    expect(toggle.isWatched(NO, true)).toBe(false)
  })

  it('[8] 누르면 unwatchBid가 그 번호로 한 번 불린다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(unwatchBid)

    toggle.toggle(NO, true)
    await confirmRemove()

    expect(unwatchBid).toHaveBeenCalledTimes(1)
    expect(unwatchBid).toHaveBeenCalledWith(NO)
    expect(watchBid).not.toHaveBeenCalled()
  })

  it('[8] 해제가 성공하면 결과 null을 돌려주고 false 그대로 둔다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(unwatchBid)

    const result = toggle.toggle(NO, true)
    await confirmRemove()
    request.resolve(null)

    expect(await result).toBeNull()
    expect(toggle.isWatched(NO, true)).toBe(false)
  })

  it.each([
    ['찜 실패 (네트워크)', 'watch-failed', apiError('NETWORK_ERROR', undefined), watchBid, false],
    ['찜 실패 (500)', 'watch-failed', apiError('INTERNAL_ERROR', 500), watchBid, false],
    [
      '해제 실패 (네트워크)',
      'unwatch-failed',
      apiError('NETWORK_ERROR', undefined),
      unwatchBid,
      true,
    ],
    ['해제 실패 (500)', 'unwatch-failed', apiError('INTERNAL_ERROR', 500), unwatchBid, true],
  ])(
    '[9] %s이면 결과 %s를 돌려주고 누르기 전 값으로 되돌린다',
    async (_label, expected, error, apiFn, serverWatched) => {
      login()
      const toggle = useWatchToggle('bid')
      const request = hold(apiFn)

      const result = toggle.toggle(NO, serverWatched)
      if (serverWatched) await confirmRemove()
      request.reject(error)

      expect(await result).toBe(expected)
      expect(toggle.isWatched(NO, serverWatched)).toBe(serverWatched)
    },
  )

  it('[10] 실패한 뒤 같은 하트를 다시 눌러 성공하면 결과가 null이다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const first = hold(watchBid)
    const failed = toggle.toggle(NO, false)
    first.reject(apiError('INTERNAL_ERROR', 500))
    await failed
    const second = hold(watchBid)

    const result = toggle.toggle(NO, false)
    second.resolve({ watchId: 1, stage: 'NOTICE' })

    expect(await result).toBeNull()
  })

  it('[11] 요청 중에 같은 하트를 다시 눌러도 요청이 더 나가지 않는다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(watchBid)

    toggle.toggle(NO, false)
    await toggle.toggle(NO, false)

    expect(watchBid).toHaveBeenCalledTimes(1)
    expect(unwatchBid).not.toHaveBeenCalled()
  })

  it('[11] 요청 중에 다시 눌러도 하트 값은 그대로(true)다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(watchBid)

    toggle.toggle(NO, false)
    await toggle.toggle(NO, false)

    expect(toggle.isWatched(NO, false)).toBe(true)
  })

  it('[11] 요청이 끝나면 같은 하트를 다시 누를 수 있다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)
    const first = toggle.toggle(NO, false)
    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await first
    hold(unwatchBid)

    toggle.toggle(NO, false)
    await confirmRemove()

    expect(unwatchBid).toHaveBeenCalledTimes(1)
    expect(unwatchBid).toHaveBeenCalledWith(NO)
  })

  it('[12] 404 BID_NOT_FOUND이면 결과 not-found를 돌려준다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)

    const result = toggle.toggle(NO, false)
    request.reject(apiError('BID_NOT_FOUND', 404))

    expect(await result).toBe('not-found')
  })

  it('[12] 404 BID_NOT_FOUND이면 하트를 누르기 전 값(false)으로 되돌린다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)

    const result = toggle.toggle(NO, false)
    request.reject(apiError('BID_NOT_FOUND', 404))
    await result

    expect(toggle.isWatched(NO, false)).toBe(false)
  })

  it('[13] 401 재발급 실패(로그인이 비워지고 401 reject)면 결과는 null이고 실패 종류가 없다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)

    const result = toggle.toggle(NO, false)
    useAuthStore().clear()
    request.reject(apiError('UNAUTHORIZED', 401))

    expect(await result).toBeNull()
  })

  it('[13] 401 재발급 실패면 하트를 누르기 전 값(false)으로 되돌린다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)

    const result = toggle.toggle(NO, false)
    useAuthStore().clear()
    request.reject(apiError('UNAUTHORIZED', 401))
    await result

    expect(toggle.isWatched(NO, false)).toBe(false)
  })

  it('[14] 같은 번호의 카드가 둘이면 한쪽을 눌러도 둘 다 true가 된다', () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(watchBid)

    toggle.toggle(NO, false) // 홈 closingSoon 카드
    const closingSoonCard = toggle.isWatched(NO, false)
    const todayCard = toggle.isWatched(NO, false) // 홈 today 카드 (서버값 false)

    expect(closingSoonCard).toBe(true)
    expect(todayCard).toBe(true)
  })

  it('[14] 같은 번호의 두 카드는 요청이 실패하면 둘 다 false로 돌아간다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)

    const result = toggle.toggle(NO, false)
    request.reject(apiError('INTERNAL_ERROR', 500))
    await result

    expect(toggle.isWatched(NO, false)).toBe(false)
    expect(toggle.isWatched(NO, false)).toBe(false)
  })

  it('[15] 요청 중이면 isPending이 true이고 끝나면 false가 된다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)
    expect(toggle.isPending(NO)).toBe(false)

    const result = toggle.toggle(NO, false)
    expect(toggle.isPending(NO)).toBe(true)
    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await result

    expect(toggle.isPending(NO)).toBe(false)
  })

  it('[15] isPending을 읽는 computed가 요청이 시작·끝날 때 바뀐다 (반응형)', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const pending = computed(() => toggle.isPending(NO))
    const request = hold(watchBid)
    expect(pending.value).toBe(false)

    const result = toggle.toggle(NO, false)
    expect(pending.value).toBe(true)
    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await result

    expect(pending.value).toBe(false)
  })

  it('[16] 비로그인이 하트를 누르면 요청 없이 결과 login-required를 돌려준다', async () => {
    const toggle = useWatchToggle('bid')

    const result = await toggle.toggle(NO, false)

    expect(result).toBe('login-required')
    expect(watchBid).not.toHaveBeenCalled()
    expect(unwatchBid).not.toHaveBeenCalled()
  })

  it('[16] 비로그인이 눌러도 하트 값은 그대로(false)다', async () => {
    const toggle = useWatchToggle('bid')

    await toggle.toggle(NO, false)

    expect(toggle.isWatched(NO, false)).toBe(false)
    expect(toggle.isPending(NO)).toBe(false)
  })

  it.each([[false], [true]])(
    '[18] 서버값 %s 하트를 누른 뒤 reset()하면 덮어쓴 값이 사라져 서버값을 따른다',
    async (serverWatched) => {
      login()
      const toggle = useWatchToggle('bid')
      hold(serverWatched ? unwatchBid : watchBid)
      toggle.toggle(NO, serverWatched)
      if (serverWatched) await confirmRemove()
      expect(toggle.isWatched(NO, serverWatched)).toBe(!serverWatched)

      toggle.reset()

      expect(toggle.isWatched(NO, serverWatched)).toBe(serverWatched)
    },
  )

  it('[18] reset()하면 isWatched를 읽는 computed도 서버값으로 바뀐다 (반응형)', () => {
    login()
    const toggle = useWatchToggle('bid')
    const watched = computed(() => toggle.isWatched(NO, false))
    hold(watchBid)
    toggle.toggle(NO, false)
    expect(watched.value).toBe(true)

    toggle.reset()

    expect(watched.value).toBe(false)
  })
})

describe('useWatchToggle preSpec (FR-WATCH-01.5)', () => {
  const PRE_SPEC_NO = 'R26BD00271700'

  it('[17] 찜하지 않은 사전규격 하트를 누르면 watchPreSpec이 불린다', () => {
    login()
    const toggle = useWatchToggle('preSpec')
    hold(watchPreSpec)

    toggle.toggle(PRE_SPEC_NO, false)

    expect(watchPreSpec).toHaveBeenCalledTimes(1)
    expect(watchPreSpec).toHaveBeenCalledWith(PRE_SPEC_NO)
    expect(watchBid).not.toHaveBeenCalled()
  })

  it('[17] 찜한 사전규격 하트를 누르면 unwatchPreSpec이 불린다', async () => {
    login()
    const toggle = useWatchToggle('preSpec')
    hold(unwatchPreSpec)

    toggle.toggle(PRE_SPEC_NO, true)
    await confirmRemove()

    expect(unwatchPreSpec).toHaveBeenCalledTimes(1)
    expect(unwatchPreSpec).toHaveBeenCalledWith(PRE_SPEC_NO)
    expect(unwatchBid).not.toHaveBeenCalled()
  })
})

// FR-WATCH-01.7 세대 번호: 요청 중 reset()(화면이 서버 값을 다시 불러옴)이 불리면 그 요청의 결과는 새 서버 값을 건드리지 않는다.
describe('useWatchToggle 세대 번호 (FR-WATCH-01.7 케이스 13)', () => {
  const OTHER_NO = 'R26BK01774739'

  it.each([
    ['500', apiError('INTERNAL_ERROR', 500)],
    ['404 BID_NOT_FOUND', apiError('BID_NOT_FOUND', 404)],
    ['네트워크 오류', apiError('NETWORK_ERROR', 0)],
  ])(
    '[13] 요청 중 reset() 뒤 그 요청이 %s로 실패하면 결과는 null이다 (실패 종류 없음)',
    async (_name, error) => {
      login()
      const toggle = useWatchToggle('bid')
      const request = hold(watchBid)

      const result = toggle.toggle(NO, false)
      toggle.reset()
      request.reject(error)

      expect(await result).toBeNull()
    },
  )

  it('[13] 앞서 덮어쓴 값이 있어도 reset() 뒤 실패한 요청은 그 값을 되살리지 않고 새 서버 값을 따른다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const first = hold(watchBid)
    const firstResult = toggle.toggle(NO, false) // 덮어쓴 값 true
    first.resolve({ watchId: 1, stage: 'NOTICE' })
    await firstResult
    const second = hold(unwatchBid)
    const secondResult = toggle.toggle(NO, false) // 해제 시도 (덮어쓴 값 false)
    await confirmRemove()

    toggle.reset() // 다시 불러옴: 서버는 watched=false
    second.reject(apiError('INTERNAL_ERROR', 500))
    await secondResult

    expect(toggle.isWatched(NO, false)).toBe(false)
  })

  it('[13] reset() 뒤 실패해도 새 서버 값(true)이 그대로다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)
    const result = toggle.toggle(NO, false)

    toggle.reset() // 다시 불러옴: 서버는 watched=true
    request.reject(apiError('INTERNAL_ERROR', 500))
    await result

    expect(toggle.isWatched(NO, true)).toBe(true)
  })

  it('[13] reset() 뒤 요청이 성공해도 덮어쓴 값을 다시 만들지 않고 서버 값을 따른다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    const request = hold(watchBid)
    const result = toggle.toggle(NO, false)

    toggle.reset() // 다시 불러옴: 서버는 watched=false
    request.resolve({ watchId: 1, stage: 'NOTICE' })
    await result

    expect(toggle.isWatched(NO, false)).toBe(false)
  })

  it('[13] reset() 뒤에 새로 시작한 요청의 실패는 그대로 실패 종류를 낸다', async () => {
    login()
    const toggle = useWatchToggle('bid')
    hold(watchBid) // 먼저 누른 요청은 끝나지 않은 채로 둔다
    toggle.toggle(NO, false)
    toggle.reset()
    const request = hold(watchBid)

    const result = toggle.toggle(OTHER_NO, false)
    request.reject(apiError('INTERNAL_ERROR', 500))

    expect(await result).toBe('watch-failed')
  })
})

describe('useWatchToggle 해제 확인 (FR-WATCH-01.10)', () => {
  it('찬 하트를 눌러도 답하기 전에는 해제 요청이 없고 하트도 그대로다', async () => {
    login()
    const toggle = useWatchToggle('bid')

    toggle.toggle(NO, true)
    await Promise.resolve()

    expect(useWatchRemoveStore().open).toBe(true)
    expect(unwatchBid).not.toHaveBeenCalled()
    expect(toggle.isWatched(NO, true)).toBe(true)
    expect(toggle.isPending(NO)).toBe(false)
  })

  it('취소하면 결과 canceled를 돌려주고 요청 없이 하트가 그대로다', async () => {
    login()
    const toggle = useWatchToggle('bid')

    const result = toggle.toggle(NO, true)
    useWatchRemoveStore().answer(false)

    expect(await result).toBe('canceled')
    expect(unwatchBid).not.toHaveBeenCalled()
    expect(toggle.isWatched(NO, true)).toBe(true)
  })

  it('답을 기다리다 로그아웃되면 해제를 답해도 요청 없이 login-required다', async () => {
    login()
    const toggle = useWatchToggle('bid')

    const result = toggle.toggle(NO, true)
    useAuthStore().clear()
    useWatchRemoveStore().answer(true)

    expect(await result).toBe('login-required')
    expect(unwatchBid).not.toHaveBeenCalled()
  })
})
