// FR-USER-07.8 회원 종류 받아 두기: 로그인 · 복원 뒤 내 정보를 한 번 더 불러 memberType을 스토어에 둔다.
// 앱처럼 startMemberTypeSync()를 켠 스토어로 본다 (main.js가 한 번 켠다).
import { createPinia, setActivePinia } from 'pinia'
import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { logout, refresh } from '@/api/auth'
import { getMyMemberType } from '@/api/members'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/api/auth')
vi.mock('@/api/members')

const member = (id = 1) => ({
  id,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
})
const login = (id = 1) => ({ accessToken: `a${id}`, member: member(id) })

function syncedStore() {
  const store = useAuthStore()
  store.startMemberTypeSync()
  return store
}

function deferred() {
  let resolve
  const promise = new Promise((res) => {
    resolve = res
  })
  return { promise, resolve }
}

describe('useAuthStore 회원 종류 (FR-USER-07.8)', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.mocked(getMyMemberType).mockReset().mockResolvedValue('COMPANY')
    vi.mocked(refresh).mockReset()
    vi.mocked(logout).mockReset().mockResolvedValue(null)
  })

  it('로그인(setLogin)하면 받기 전에는 null이고, 내 정보를 한 번 불러 PERSONAL을 둔다', async () => {
    vi.mocked(getMyMemberType).mockResolvedValue('PERSONAL')
    const auth = syncedStore()

    auth.setLogin(login())
    expect(auth.memberType).toBeNull()
    await flushPromises()

    expect(getMyMemberType).toHaveBeenCalledTimes(1)
    expect(auth.memberType).toBe('PERSONAL')
  })

  it('새로고침 복원이 성공하면 한 번 부르고, 실패(비로그인)면 부르지 않는다', async () => {
    vi.mocked(refresh).mockResolvedValueOnce(login())
    const ok = syncedStore()
    await ok.restore()
    await flushPromises()
    expect(getMyMemberType).toHaveBeenCalledTimes(1)
    expect(ok.memberType).toBe('COMPANY')

    setActivePinia(createPinia())
    vi.mocked(getMyMemberType).mockClear()
    vi.mocked(refresh).mockRejectedValueOnce(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    const fail = syncedStore()
    await fail.restore()
    await flushPromises()
    expect(getMyMemberType).not.toHaveBeenCalled()
    expect(fail.memberType).toBeNull()
  })

  it('같은 회원의 401 재발급(setLogin)으로는 다시 부르지 않고, 다른 회원이 로그인하면 다시 부른다', async () => {
    const auth = syncedStore()
    auth.setLogin(login(1))
    await flushPromises()

    auth.setLogin({ accessToken: 'new', member: member(1) })
    await flushPromises()
    expect(getMyMemberType).toHaveBeenCalledTimes(1)
    expect(auth.memberType).toBe('COMPANY')

    vi.mocked(getMyMemberType).mockResolvedValue('PERSONAL')
    auth.setLogin(login(2))
    await flushPromises()
    expect(getMyMemberType).toHaveBeenCalledTimes(2)
    expect(auth.memberType).toBe('PERSONAL')
  })

  it.each([
    [
      '실패',
      () =>
        vi
          .mocked(getMyMemberType)
          .mockRejectedValue(new ApiError({ code: 'INTERNAL_ERROR', status: 500 })),
    ],
    ['값 없음', () => vi.mocked(getMyMemberType).mockResolvedValue(null)],
  ])('불러오기가 %s면 서버 기본값 COMPANY로 본다', async (_label, arrange) => {
    arrange()
    const auth = syncedStore()

    auth.setLogin(login())
    await flushPromises()

    expect(auth.memberType).toBe('COMPANY')
  })

  it('켜지 않은 스토어(컴포넌트 테스트)는 로그인해도 부르지 않는다', async () => {
    useAuthStore().setLogin(login())
    await flushPromises()

    expect(getMyMemberType).not.toHaveBeenCalled()
  })

  it('이름 수정 응답(memberType 없음)으로 member를 바꿔도 남고, 내 정보 응답의 값으로는 바뀐다', async () => {
    vi.mocked(getMyMemberType).mockResolvedValue('PERSONAL')
    const auth = syncedStore()
    auth.setLogin(login())
    await flushPromises()

    auth.setMember({ ...member(), name: '새이름' })
    expect(auth.memberType).toBe('PERSONAL')
    expect(auth.member.name).toBe('새이름')

    auth.setMember({ ...member(), hasPassword: true, memberType: 'COMPANY' })
    expect(auth.memberType).toBe('COMPANY')
  })

  it('로그아웃 · clear하면 비우고, 그 뒤 늦게 온 응답은 버린다', async () => {
    const late = deferred()
    vi.mocked(getMyMemberType).mockReturnValue(late.promise)
    const auth = syncedStore()
    auth.setLogin(login())
    await flushPromises()

    await auth.logout()
    late.resolve('PERSONAL')
    await flushPromises()

    expect(auth.memberType).toBeNull()
    expect(auth.isLoggedIn).toBe(false)
  })

  it('먼저 로그인한 회원의 늦은 응답은 다음 회원 값을 덮지 않는다', async () => {
    const first = deferred()
    vi.mocked(getMyMemberType).mockReturnValueOnce(first.promise).mockResolvedValueOnce('COMPANY')
    const auth = syncedStore()
    auth.setLogin(login(1))
    await flushPromises()
    auth.setLogin(login(2))
    await flushPromises()

    first.resolve('PERSONAL')
    await flushPromises()

    expect(auth.memberType).toBe('COMPANY')
  })
})
