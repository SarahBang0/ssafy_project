import { describe, expect, it, vi } from 'vitest'
import { flushPromises } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { useChecklistPick } from '@/composables/useChecklistPick'

// FR-PLAN-06.4 고르기 · 담기 상태 (06.5 · 06.6이 같이 쓴다, 지시 6 추가 ① 「같은 규칙」)
function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

describe('useChecklistPick', () => {
  it('고르고 풀 수 있고, 고른 순서대로 잘린 제목을 담는다', async () => {
    const add = vi.fn().mockResolvedValue({ added: 2, skipped: 0, items: [] })
    const pick = useChecklistPick(add)
    pick.toggle('b', ' 둘째 ')
    pick.toggle('a', '가'.repeat(101))
    pick.toggle('c', '셋째')
    pick.toggle('c', '셋째')
    expect(pick.count.value).toBe(2)
    expect(pick.isPicked('b')).toBe(true)
    expect(pick.isPicked('c')).toBe(false)

    await pick.submit()
    expect(add).toHaveBeenCalledWith(['둘째', `${'가'.repeat(99)}…`])
  })

  it('0개면 부르지 않는다', async () => {
    const add = vi.fn()
    const pick = useChecklistPick(add)
    await pick.submit()
    expect(add).not.toHaveBeenCalled()
  })

  it('20개를 고르면 가득이고, 고르지 않은 줄은 고를 수 없다 (고른 줄은 풀 수 있다)', () => {
    const pick = useChecklistPick(vi.fn())
    for (let i = 0; i < 20; i += 1) pick.toggle(i, `항목 ${i}`)
    expect(pick.full.value).toBe(true)
    expect(pick.canPick(99)).toBe(false)
    expect(pick.canPick(3)).toBe(true)
    pick.toggle(99, '스물한째')
    expect(pick.count.value).toBe(20)
    pick.toggle(3, '항목 3')
    expect(pick.full.value).toBe(false)
    expect(pick.canPick(99)).toBe(true)
  })

  it('요청 중에는 다시 부르지 않고, 성공하면 결과를 두고 고른 것을 푼다', async () => {
    const pending = deferred()
    const add = vi.fn().mockReturnValue(pending.promise)
    const pick = useChecklistPick(add)
    pick.toggle('a', '하나')
    const first = pick.submit()
    expect(pick.sending.value).toBe(true)
    await pick.submit()
    expect(add).toHaveBeenCalledTimes(1)

    pending.resolve({ added: 1, skipped: 0, items: [] })
    await first
    expect(pick.sending.value).toBe(false)
    expect(pick.result.value).toEqual({ added: 1, skipped: 0 })
    expect(pick.count.value).toBe(0)
  })

  it('실패하면 failed를 켜고 고른 것은 그대로, 다시 담으면 같은 제목으로 부른다', async () => {
    const add = vi
      .fn()
      .mockRejectedValueOnce(new ApiError({ code: 'NETWORK_ERROR', message: 'x' }))
      .mockResolvedValueOnce({ added: 1, skipped: 0, items: [] })
    const pick = useChecklistPick(add)
    pick.toggle('a', '하나')
    await pick.submit()
    expect(pick.failed.value).toBe(true)
    expect(pick.isPicked('a')).toBe(true)
    expect(pick.result.value).toBeNull()

    await pick.submit()
    expect(add).toHaveBeenLastCalledWith(['하나'])
    expect(pick.failed.value).toBe(false)
    expect(pick.result.value).toEqual({ added: 1, skipped: 0 })
  })

  it('404 WATCH_NOT_FOUND는 찜이 풀린 것이라 watchLost를 켠다 (failed는 아님)', async () => {
    const add = vi
      .fn()
      .mockRejectedValue(new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }))
    const pick = useChecklistPick(add)
    pick.toggle('a', '하나')
    await pick.submit()
    expect(pick.watchLost.value).toBe(true)
    expect(pick.failed.value).toBe(false)
  })

  it('400 · 401은 failed다', async () => {
    for (const [code, status] of [
      ['INVALID_INPUT', 400],
      ['UNAUTHORIZED', 401],
    ]) {
      const pick = useChecklistPick(
        vi.fn().mockRejectedValue(new ApiError({ code, message: 'x', status })),
      )
      pick.toggle('a', '하나')
      await pick.submit()
      expect(pick.failed.value).toBe(true)
      expect(pick.watchLost.value).toBe(false)
    }
  })

  it('다시 고르면 지난 결과 문구는 지운다', async () => {
    const pick = useChecklistPick(vi.fn().mockResolvedValue({ added: 1, skipped: 0 }))
    pick.toggle('a', '하나')
    await pick.submit()
    pick.toggle('b', '둘')
    expect(pick.result.value).toBeNull()
  })

  it('reset은 모두 처음으로 돌리고, 그 전에 보낸 요청의 응답은 버린다', async () => {
    const pending = deferred()
    const pick = useChecklistPick(vi.fn().mockReturnValue(pending.promise))
    pick.toggle('a', '하나')
    pick.submit()
    pick.reset()
    expect(pick.sending.value).toBe(false)
    expect(pick.count.value).toBe(0)
    pending.resolve({ added: 1, skipped: 0 })
    await flushPromises()
    expect(pick.result.value).toBeNull()
  })
})
