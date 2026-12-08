// FR-USER-03.15(12/08): 회사 프로필이 먼저 보기 화면이 되어, 입력 칸을 보는 테스트는 대표로 로그인해 「프로필 수정하기」를 누른 뒤 확인한다 (openProfileEditor). 기대값과 문구(「~어요」→하십시오체)만 맞췄다.
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import ApiError from '@/api/ApiError'
import { getProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import { useAuthStore } from '@/stores/auth'
import CompanyProfileView from '@/views/CompanyProfileView.vue'
import { openProfileEditor } from './companyTestHelpers'

vi.mock('@/api/companies')
vi.mock('@/api/regions')

// 불러오기와 칸 채우기·라벨 (FR-USER-03.12 수용 기준 1~3·7). 지역 칸은 CompanyProfileView.region.spec.js가 본다.
const MEMBER = {
  id: 1,
  name: '홍길동',
  email: 'hong@example.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const REGIONS = [
  { name: '서울특별시', districts: ['강남구', '중랑구'] },
  { name: '경기도', districts: ['성남시', '수원시'] },
]
const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: '1234567890',
  region: '경기도 수원시',
  industry: '소프트웨어 개발',
  licenses: [],
}
const EMPTY = { ...PROFILE, businessNo: null, region: null, industry: null }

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
const nameInput = (w) => w.find('#company-name')
const businessNoInput = (w) => w.find('#company-business-no')
const industryInput = (w) => w.find('#company-industry')

describe('CompanyProfileView 불러오기 (FR-USER-03.12)', () => {
  beforeEach(() => {
    vi.mocked(getProfile).mockReset()
    vi.mocked(getRegions).mockReset()
    vi.mocked(getRegions).mockResolvedValue(REGIONS)
    useAuthStore().setLogin({ accessToken: 'access', member: MEMBER })
  })

  it('[1] 들어오면 getProfile과 getRegions를 한 번씩 부른다', async () => {
    vi.mocked(getProfile).mockResolvedValue(PROFILE)

    mount(CompanyProfileView)
    await flushPromises()

    expect(getProfile).toHaveBeenCalledTimes(1)
    expect(getRegions).toHaveBeenCalledTimes(1)
  })

  it('[2] 부르는 동안 role="status" 로딩과 스켈레톤이 보이고 폼(칸)은 없다', async () => {
    vi.mocked(getProfile).mockReturnValue(deferred().promise)

    const w = mount(CompanyProfileView)
    await flushPromises()
    await openProfileEditor(w)

    const status = w.find('[role="status"]')
    expect(status.exists()).toBe(true)
    expect(status.find('.d-sr-only').text()).toBe('회사 프로필을 불러오는 중입니다')
    expect(w.find('.v-skeleton-loader').exists()).toBe(true)
    expect(w.find('input').exists()).toBe(false)
  })

  it.each([
    ['500', new ApiError({ code: 'INTERNAL_ERROR', status: 500 })],
    ['NETWORK_ERROR', new ApiError({ code: 'NETWORK_ERROR' })],
  ])(
    '[3] %s로 실패하면 안내와 「다시 시도」가 보이고 폼은 없다. 누르면 getProfile만 다시 부르며 그 동안 누를 수 없고, 성공하면 폼이 나온다',
    async (_label, error) => {
      const second = deferred()
      vi.mocked(getProfile).mockRejectedValueOnce(error).mockReturnValueOnce(second.promise)

      const w = mount(CompanyProfileView)
      await flushPromises()

      expect(w.text()).toContain('회사 프로필을 불러오지 못했습니다')
      expect(w.find('input').exists()).toBe(false)
      expect(w.find('[role="status"]').exists()).toBe(false)

      await retryButton(w).trigger('click')
      expect(getProfile).toHaveBeenCalledTimes(2)
      expect(getRegions).toHaveBeenCalledTimes(1)
      expect(retryButton(w).attributes('disabled')).toBeDefined()
      await retryButton(w).trigger('click')
      expect(getProfile).toHaveBeenCalledTimes(2)

      second.resolve(PROFILE)
      await flushPromises()
      await openProfileEditor(w)
      expect(w.text()).not.toContain('회사 프로필을 불러오지 못했습니다')
      expect(nameInput(w).element.value).toBe('테스트(주)')
    },
  )

  it('[3] 401과 함께 로그인 상태가 비워지면 오류 문구 없이 로딩 그대로다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: MEMBER })
    vi.mocked(getProfile).mockImplementation(() => {
      auth.clear()
      return Promise.reject(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))
    })

    const w = mount(CompanyProfileView)
    await flushPromises()
    await openProfileEditor(w)

    expect(auth.isLoggedIn).toBe(false)
    expect(w.text()).not.toContain('불러오지 못했')
    expect(retryButton(w)).toBeUndefined()
    expect(w.find('[role="status"]').exists()).toBe(true)
  })

  it('[3] 재발급 뒤 다시 보낸 요청이 또 401이어서 로그인 상태가 그대로면 일반 실패와 같이 보인다', async () => {
    const auth = useAuthStore()
    auth.setLogin({ accessToken: 'access', member: MEMBER })
    vi.mocked(getProfile).mockRejectedValue(new ApiError({ code: 'UNAUTHORIZED', status: 401 }))

    const w = mount(CompanyProfileView)
    await flushPromises()
    await openProfileEditor(w)

    expect(w.text()).toContain('회사 프로필을 불러오지 못했습니다')
    expect(retryButton(w)).toBeDefined()
  })

  it('[4] 성공하면 회사명·사업자번호(123-45-67890)·업종 칸이 채워지고 로딩은 사라진다', async () => {
    vi.mocked(getProfile).mockResolvedValue(PROFILE)

    const w = mount(CompanyProfileView)
    await flushPromises()
    await openProfileEditor(w)

    expect(w.find('[role="status"]').exists()).toBe(false)
    expect(nameInput(w).element.value).toBe('테스트(주)')
    expect(businessNoInput(w).element.value).toBe('123-45-67890')
    expect(industryInput(w).element.value).toBe('소프트웨어 개발')
  })

  it('[4] businessNo·region·industry가 null이면 빈 칸이고 지역 두 칸은 「선택 안 함」이다', async () => {
    vi.mocked(getProfile).mockResolvedValue(EMPTY)

    const w = mount(CompanyProfileView)
    await flushPromises()
    await openProfileEditor(w)

    expect(businessNoInput(w).element.value).toBe('')
    expect(industryInput(w).element.value).toBe('')
    const selects = w.findAllComponents({ name: 'VSelect' })
    expect(selects.map((s) => s.props('modelValue'))).toEqual([null, null])
    expect(w.find('#company-region-province').element.value).toBe('선택 안 함')
    expect(w.find('#company-region-district').element.value).toBe('선택 안 함')
  })

  it('[11] 칸 위 라벨이 입력과 연결되고 자리 글자·inputmode가 맞으며, 지역은 묶음 라벨 아래 두 칸 이름이 있다', async () => {
    vi.mocked(getProfile).mockResolvedValue(PROFILE)

    const w = mount(CompanyProfileView)
    await flushPromises()
    await openProfileEditor(w)

    const labelFor = (text) =>
      w
        .findAll('label')
        .find((l) => l.text() === text)
        ?.attributes('for')
    expect(labelFor('회사명 *')).toBe('company-name')
    expect(labelFor('사업자번호 (선택)')).toBe('company-business-no')
    expect(labelFor('시·도')).toBe('company-region-province')
    expect(labelFor('시·군·구')).toBe('company-region-district')
    expect(labelFor('업종')).toBe('company-industry')
    expect(businessNoInput(w).attributes('placeholder')).toBe('000-00-00000')
    expect(businessNoInput(w).attributes('inputmode')).toBe('numeric')
    expect(industryInput(w).attributes('placeholder')).toBe('예: 소프트웨어 개발')

    // 입력의 접근 이름(aria-labelledby가 가리키는 글자)이 보이는 라벨 글자와 같다
    const nameOf = (id) => w.find(`#${w.find(`#${id}`).attributes('aria-labelledby')}`).text()
    expect(nameOf('company-region-province')).toBe('시·도')
    expect(nameOf('company-region-district')).toBe('시·군·구')

    const group = w.find('[role="group"]')
    expect(w.find(`#${group.attributes('aria-labelledby')}`).text()).toBe('소재 지역')
    expect(group.find('#company-region-province').exists()).toBe(true)
    expect(group.find('#company-region-district').exists()).toBe(true)
  })
})
