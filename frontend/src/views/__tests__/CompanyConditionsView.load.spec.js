// FR-USER-03.15(12/08): 맞춤 조건이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해(빈 조건이면 바로 입력) 「맞춤 조건 수정하기」를 누른 뒤 확인한다 (openConditionsEditor). 보기 화면의 맞춤 공고 건수 API는 가짜로 둔다. 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getConditions } from '@/api/companies'
import { useAuthStore } from '@/stores/auth'
import CompanyConditionsView from '@/views/CompanyConditionsView.vue'
import { openConditionsEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/recommended')

// 03.15: 입력 화면은 대표만 연다 (테스트마다 로그인을 바꾸면 그 값이 이긴다)
beforeEach(() => {
  useAuthStore().setLogin({ accessToken: 'owner', member: { name: '대표', role: 'OWNER' } })
})

// 04.8 틀 테스트(router/__tests__/companyConditionsRoute.spec.js)와 따로, 불러오기(04.9 1~5)만 본다.
const MEMBER = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const CONDITIONS = {
  includeKeywords: ['클라우드', 'AI 보안', '데이터'],
  excludeKeywords: ['공사', '청소'],
  budgetMin: null,
  budgetMax: null,
  categories: [],
  negotiationOnly: false,
}

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

const retryButton = (w) => w.findAll('button').find((b) => b.text() === '다시 시도')
const chipTexts = (w, id) =>
  w.find(`#${id}`).element.closest('div.v-input').parentElement.querySelectorAll('.v-chip__content')
const chipsOf = (w, id) => [...chipTexts(w, id)].map((el) => el.textContent.trim())

describe('CompanyConditionsView 불러오기 (FR-USER-04.9)', () => {
  beforeEach(() => {
    vi.mocked(getConditions).mockReset()
  })

  it('[1] 들어오면 getConditions를 한 번 부른다', async () => {
    vi.mocked(getConditions).mockResolvedValue(CONDITIONS)

    mount(CompanyConditionsView)
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(1)
  })

  it('[2] 부르는 동안 role="status" 로딩과 스켈레톤이 보이고 폼(키워드 칸)은 없다', async () => {
    vi.mocked(getConditions).mockReturnValue(deferred().promise)

    const w = mount(CompanyConditionsView)
    await flushPromises()
    await openConditionsEditor(w)

    const status = w.find('[role="status"]')
    expect(status.exists()).toBe(true)
    expect(status.find('.d-sr-only').text()).toBe('맞춤 조건을 불러오는 중입니다')
    expect(w.find('.v-skeleton-loader').exists()).toBe(true)
    expect(w.find('input').exists()).toBe(false)
    expect(w.find('form').exists()).toBe(false)
  })

  it('[3] 성공하면 관심·제외 키워드 칩이 응답 순서대로 보이고 로딩은 사라진다', async () => {
    vi.mocked(getConditions).mockResolvedValue(CONDITIONS)

    const w = mount(CompanyConditionsView)
    await flushPromises()
    await openConditionsEditor(w)

    expect(w.find('[role="status"]').exists()).toBe(false)
    expect(chipsOf(w, 'conditions-include-keyword')).toEqual(['클라우드', 'AI 보안', '데이터'])
    expect(chipsOf(w, 'conditions-exclude-keyword')).toEqual(['공사', '청소'])
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR' })],
    ['UNKNOWN_ERROR', new ApiError({ code: 'UNKNOWN_ERROR' })],
  ])(
    '[4] %s로 실패하면 안내와 「다시 시도」가 보이고 폼은 없다. 누르면 다시 부르며 그 동안 누를 수 없고, 성공하면 폼이 나온다',
    async (_label, error) => {
      const second = deferred()
      vi.mocked(getConditions).mockRejectedValueOnce(error).mockReturnValueOnce(second.promise)

      const w = mount(CompanyConditionsView)
      await flushPromises()
      await openConditionsEditor(w)

      expect(w.text()).toContain('맞춤 조건을 불러오지 못했습니다')
      expect(w.find('input').exists()).toBe(false)
      expect(w.find('[role="status"]').exists()).toBe(false)

      await retryButton(w).trigger('click')
      expect(getConditions).toHaveBeenCalledTimes(2)
      expect(retryButton(w).attributes('disabled')).toBeDefined()
      await retryButton(w).trigger('click')
      expect(getConditions).toHaveBeenCalledTimes(2)

      second.resolve(CONDITIONS)
      await flushPromises()
      await openConditionsEditor(w)
      expect(w.text()).not.toContain('맞춤 조건을 불러오지 못했습니다')
      expect(chipsOf(w, 'conditions-include-keyword')).toEqual(['클라우드', 'AI 보안', '데이터'])
    },
  )

  it('[4] 재발급 뒤 다시 보낸 요청이 또 401이어서 로그인 상태가 그대로면 일반 실패와 같이 보인다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: MEMBER })
    vi.mocked(getConditions).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))

    const w = mount(CompanyConditionsView)
    await flushPromises()
    await openConditionsEditor(w)

    expect(auth.isLoggedIn).toBe(true)
    expect(w.text()).toContain('맞춤 조건을 불러오지 못했습니다')
    expect(retryButton(w)).toBeDefined()
    expect(w.find('input').exists()).toBe(false)
  })

  // 인터셉터가 재발급에 실패하면 스토어를 비우고 로그인으로 보낸 뒤 401을 던진다.
  const rejectAfterClear = (auth) => () => {
    auth.clear()
    return Promise.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
  }

  it('[5] 401과 함께 로그인 상태가 비워지면 오류 문구 없이 로딩 그대로다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: MEMBER })
    vi.mocked(getConditions).mockImplementation(rejectAfterClear(auth))

    const w = mount(CompanyConditionsView)
    await flushPromises()
    await openConditionsEditor(w)

    expect(auth.isLoggedIn).toBe(false)
    expect(w.text()).not.toContain('불러오지 못했어요')
    expect(retryButton(w)).toBeUndefined()
    expect(w.find('[role="status"]').exists()).toBe(true)
    expect(w.find('input').exists()).toBe(false)
  })

  it('[5] 오류 뒤 「다시 시도」에서 로그인 상태가 비워지는 401이 오면 실패 문구가 남지 않고 로딩으로 돌아간다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: MEMBER })
    vi.mocked(getConditions)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      .mockImplementationOnce(rejectAfterClear(auth))

    const w = mount(CompanyConditionsView)
    await flushPromises()
    await openConditionsEditor(w)
    expect(w.text()).toContain('맞춤 조건을 불러오지 못했습니다')

    await retryButton(w).trigger('click')
    await flushPromises()

    expect(getConditions).toHaveBeenCalledTimes(2)
    expect(w.text()).not.toContain('불러오지 못했어요')
    expect(retryButton(w)).toBeUndefined()
    expect(w.find('[role="status"]').exists()).toBe(true)
  })
})
