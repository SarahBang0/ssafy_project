import { flushPromises } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { useSummaryRequest } from '@/composables/useSummaryRequest'
import { useAuthStore } from '@/stores/auth'

// FR-MYPAGE-01.2 수용 기준 1번의 요청 상태: 겹친 요청은 마지막 응답만, 401(로그인 비움)은 로딩 유지, 다시 시도는 한 번만
function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  promise.catch(() => {})
  return { promise, resolve, reject }
}

const apiError = (status) => new ApiError({ code: 'X', message: 'x', status })

describe('useSummaryRequest', () => {
  it('[1] 요청이 겹치면 마지막으로 시작한 요청의 응답만 반영한다 (앞 요청이 늦게 와도)', async () => {
    const first = deferred()
    const second = deferred()
    const fetcher = vi.fn().mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const request = useSummaryRequest(fetcher)

    request.load()
    request.load()
    second.resolve('두번째')
    await flushPromises()
    first.resolve('첫번째')
    await flushPromises()

    expect(request.data.value).toBe('두번째')
    expect(request.phase.value).toBe('ready')
  })

  it('[1] 앞 요청의 실패는 마지막 요청의 성공을 가리지 못한다', async () => {
    const first = deferred()
    const second = deferred()
    const fetcher = vi.fn().mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const request = useSummaryRequest(fetcher)

    request.load()
    request.load()
    second.resolve('두번째')
    await flushPromises()
    first.reject(apiError(500))
    await flushPromises()

    expect(request.phase.value).toBe('ready')
    expect(request.data.value).toBe('두번째')
  })

  it('[2] 실패하면 error, 다시 시도(retry)가 성공하면 ready가 되고 retrying이 풀린다', async () => {
    const fetcher = vi.fn().mockRejectedValueOnce(apiError(500)).mockResolvedValueOnce('값')
    const request = useSummaryRequest(fetcher)
    await request.load()
    expect(request.phase.value).toBe('error')

    request.retry()
    expect(request.retrying.value).toBe(true)
    await flushPromises()

    expect(request.phase.value).toBe('ready')
    expect(request.retrying.value).toBe(false)
  })

  it('[2] retry는 진행 중이면 다시 요청하지 않고, 실패 상태가 아니면 요청하지 않는다', async () => {
    const pending = deferred()
    const fetcher = vi
      .fn()
      .mockRejectedValueOnce(apiError(500))
      .mockReturnValueOnce(pending.promise)
    const request = useSummaryRequest(fetcher)

    request.retry() // 아직 loading: 무시
    expect(fetcher).toHaveBeenCalledTimes(0)

    await request.load()
    request.retry()
    request.retry()
    request.retry()

    expect(fetcher).toHaveBeenCalledTimes(2)
  })

  it('[2] 401이고 로그인이 비었으면 loading을 유지한다 (다시 시도 중이던 401도 실패로 남지 않는다)', async () => {
    const fetcher = vi
      .fn()
      .mockRejectedValueOnce(apiError(500))
      .mockRejectedValueOnce(apiError(401))
    const request = useSummaryRequest(fetcher)
    await request.load()
    expect(request.phase.value).toBe('error')

    request.retry()
    await flushPromises()

    expect(request.phase.value).toBe('loading')
    expect(request.retrying.value).toBe(false)
  })

  it('[2] 401이어도 로그인 상태가 남아 있으면 error다', async () => {
    useAuthStore().setLogin({ accessToken: 'token', member: { id: 1 } })
    const request = useSummaryRequest(vi.fn().mockRejectedValue(apiError(401)))

    await request.load()

    expect(request.phase.value).toBe('error')
  })

  it('[3] reload는 ready 상태에서도 phase를 loading으로 돌려 다시 부르고, 응답이 오면 새 값으로 ready가 된다 (FR-MATCH-01.25)', async () => {
    const second = deferred()
    const fetcher = vi.fn().mockResolvedValueOnce('처음').mockReturnValueOnce(second.promise)
    const request = useSummaryRequest(fetcher)
    await request.load()
    expect(request.phase.value).toBe('ready')

    request.reload()

    expect(request.phase.value).toBe('loading')
    expect(request.retrying.value).toBe(false)
    expect(fetcher).toHaveBeenCalledTimes(2)
    second.resolve('새 값')
    await flushPromises()

    expect(request.phase.value).toBe('ready')
    expect(request.data.value).toBe('새 값')
  })

  it('[3] reload 앞에 보낸 요청의 응답은 버리고 reload의 응답만 반영한다', async () => {
    const first = deferred()
    const second = deferred()
    const fetcher = vi.fn().mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const request = useSummaryRequest(fetcher)

    request.load()
    request.reload()
    second.resolve('reload 응답')
    await flushPromises()
    first.resolve('앞 응답')
    await flushPromises()

    expect(request.data.value).toBe('reload 응답')
    expect(request.phase.value).toBe('ready')
  })

  it('[3] reload가 실패하면 error이고, 이어서 retry가 다시 부른다', async () => {
    const fetcher = vi
      .fn()
      .mockResolvedValueOnce('처음')
      .mockRejectedValueOnce(apiError(500))
      .mockResolvedValueOnce('다시')
    const request = useSummaryRequest(fetcher)
    await request.load()

    request.reload()
    await flushPromises()
    expect(request.phase.value).toBe('error')

    request.retry()
    await flushPromises()

    expect(request.phase.value).toBe('ready')
    expect(request.data.value).toBe('다시')
  })
})
