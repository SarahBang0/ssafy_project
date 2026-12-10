// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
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

// 소재 지역 두 칸 (FR-USER-03.12 수용 기준 3~6·9·10, 체크리스트 5~10).
const REGIONS = [
  { name: '서울특별시', districts: ['강남구', '중랑구'] },
  { name: '부산광역시', districts: ['북구'] },
  { name: '경기도', districts: ['성남시', '수원시'] },
  { name: '세종특별자치시', districts: [] },
]
const PROFILE = {
  id: 10,
  name: '테스트(주)',
  businessNo: null,
  region: '경기도 수원시',
  industry: null,
  licenses: [],
}
const NONE = '선택 안 함'
const MISSING_NOTE = (region) =>
  `저장된 지역(${region})은 지금 쓰는 지역 이름이 아닙니다. 다시 골라 주십시오`
const LIST_FAILED = '지역 목록을 불러오지 못했습니다'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

async function mountWith(region) {
  vi.mocked(getProfile).mockResolvedValue({ ...PROFILE, region })
  const w = mount(CompanyProfileView, { attachTo: document.body })
  await flushPromises()
  await openProfileEditor(w)
  return w
}

const provinceInput = (w) => w.find('#company-region-province')
const districtInput = (w) => w.find('#company-region-district')
// 두 칸이 보이는 글자 [시·도, 시·군·구]
const shown = (w) => [provinceInput(w).element.value, districtInput(w).element.value]
const isDisabled = (input) => input.attributes('disabled') !== undefined
const selectOf = (w, id) =>
  w.findAllComponents({ name: 'VSelect' }).find((s) => s.props('id') === id)
// 칸에서 항목을 고른 것과 같다 (v-select가 내보내는 값)
async function pick(w, id, value) {
  selectOf(w, id).vm.$emit('update:modelValue', value)
  await flushPromises()
}
const districtTitles = (w) =>
  selectOf(w, 'company-region-district')
    .props('items')
    .map((i) => i.title)
const retryButton = (w) => w.findAll('button').find((b) => b.text() === '다시 시도')

describe('CompanyProfileView 지역 (FR-USER-03.12)', () => {
  beforeEach(() => {
    vi.mocked(getProfile).mockReset()
    vi.mocked(getRegions).mockReset()
    vi.mocked(getRegions).mockResolvedValue(REGIONS)
    useAuthStore().setLogin({ accessToken: 'a', member: { name: '대표', role: 'OWNER' } })
  })

  it.each([
    ['시·군·구까지 있음', '경기도 수원시', ['경기도', '수원시'], false],
    ['시·도만 있음', '서울특별시', ['서울특별시', NONE], false],
    ['시·군·구가 없는 세종', '세종특별자치시', ['세종특별자치시', NONE], true],
  ])('[5] 불러온 지역 「%s」로 두 칸이 채워진다', async (_label, region, expected, districtOff) => {
    const w = await mountWith(region)

    expect(shown(w)).toEqual(expected)
    expect(isDisabled(districtInput(w))).toBe(districtOff)
    expect(w.text()).not.toContain('지금 쓰는 지역 이름이 아닙니다')
    w.unmount()
  })

  it('[6] 시·도를 바꾸면 둘째 칸 선택지가 그 시·도의 시·군·구가 되고 「선택 안 함」으로 돌아간다', async () => {
    const w = await mountWith('경기도 수원시')
    expect(districtTitles(w)).toEqual([NONE, '성남시', '수원시'])

    await pick(w, 'company-region-province', '서울특별시')

    expect(shown(w)).toEqual(['서울특별시', NONE])
    expect(districtTitles(w)).toEqual([NONE, '강남구', '중랑구'])
    await pick(w, 'company-region-district', '중랑구')
    expect(shown(w)).toEqual(['서울특별시', '중랑구'])
    w.unmount()
  })

  it('[6] 시·도를 「선택 안 함」으로 바꾸면 둘째 칸도 「선택 안 함」이고 막힌다', async () => {
    const w = await mountWith('경기도 수원시')

    await pick(w, 'company-region-province', null)

    expect(shown(w)).toEqual([NONE, NONE])
    expect(isDisabled(districtInput(w))).toBe(true)
    w.unmount()
  })

  it('[7] 지역 목록을 부르는 동안 두 칸은 로딩·막힘이고, 프로필 칸은 고칠 수 있다', async () => {
    vi.mocked(getRegions).mockReturnValue(deferred().promise)
    const w = await mountWith('경기도 수원시')

    for (const id of ['company-region-province', 'company-region-district']) {
      expect(selectOf(w, id).props('loading')).toBe(true)
      expect(isDisabled(w.find(`#${id}`))).toBe(true)
    }
    expect(isDisabled(w.find('#company-name'))).toBe(false)
    w.unmount()
  })

  it('[7] 목록이 실패하면 지역 칸 아래 안내와 「다시 시도」가 보이고 두 칸은 막히며 다른 칸은 고칠 수 있다. 누르면 getRegions만 다시 부르고 그 동안 누를 수 없다', async () => {
    const second = deferred()
    vi.mocked(getRegions)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      .mockReturnValueOnce(second.promise)
    const w = await mountWith('경기도 수원시')

    expect(w.text()).toContain(LIST_FAILED)
    expect(isDisabled(provinceInput(w))).toBe(true)
    expect(isDisabled(districtInput(w))).toBe(true)
    await w.find('#company-name').setValue('새 이름')
    expect(w.find('#company-name').element.value).toBe('새 이름')

    await retryButton(w).trigger('click')
    expect(getRegions).toHaveBeenCalledTimes(2)
    expect(getProfile).toHaveBeenCalledTimes(1)
    expect(retryButton(w).attributes('disabled')).toBeDefined()
    await retryButton(w).trigger('click')
    expect(getRegions).toHaveBeenCalledTimes(2)

    second.resolve(REGIONS)
    await flushPromises()
    expect(w.text()).not.toContain(LIST_FAILED)
    expect(isDisabled(provinceInput(w))).toBe(false)
    w.unmount()
  })

  it.each([
    ['목록에 없는 시·도', '광주광역시'],
    ['시·도는 있고 없는 시·군·구', '경기도 없는구'],
  ])(
    '[8] %s이면 두 칸이 「선택 안 함」이고 안내가 보이며, 시·도를 고르면 사라진다',
    async (_label, region) => {
      const w = await mountWith(region)

      expect(shown(w)).toEqual([NONE, NONE])
      expect(w.text()).toContain(MISSING_NOTE(region))

      await pick(w, 'company-region-province', '부산광역시')

      expect(w.text()).not.toContain('지금 쓰는 지역 이름이 아닙니다')
      expect(shown(w)).toEqual(['부산광역시', NONE])
      w.unmount()
    },
  )

  it('[9] 프로필이 먼저 끝나고 목록이 늦게 와도 두 칸이 같은 값이다', async () => {
    const regions = deferred()
    vi.mocked(getRegions).mockReturnValue(regions.promise)
    const w = await mountWith('경기도 수원시')
    expect(shown(w)).toEqual([NONE, NONE])

    regions.resolve(REGIONS)
    await flushPromises()

    expect(shown(w)).toEqual(['경기도', '수원시'])
    w.unmount()
  })

  it('[9] 목록이 먼저 끝나고 프로필이 늦게 와도 두 칸이 같은 값이다', async () => {
    const profile = deferred()
    vi.mocked(getProfile).mockReturnValue(profile.promise)
    const w = mount(CompanyProfileView, { attachTo: document.body })
    await flushPromises()

    profile.resolve({ ...PROFILE, region: '경기도 수원시' })
    await flushPromises()
    await openProfileEditor(w)

    expect(shown(w)).toEqual(['경기도', '수원시'])
    w.unmount()
  })

  it('[9] 목록이 「다시 시도」로 늦게 와도 불러온 지역으로 채우고, 그동안 고친 회사명은 그대로다', async () => {
    vi.mocked(getRegions)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', status: 500 }))
      .mockResolvedValueOnce(REGIONS)
    const w = await mountWith('경기도 수원시')
    await w.find('#company-name').setValue('고친 이름')

    await retryButton(w).trigger('click')
    await flushPromises()

    expect(shown(w)).toEqual(['경기도', '수원시'])
    expect(w.find('#company-name').element.value).toBe('고친 이름')
    w.unmount()
  })

  it.each([
    ['부르는 중', () => deferred().promise, '경기도 수원시'],
    ['실패', () => Promise.reject(new ApiError({ code: 'NETWORK_ERROR' })), '경기도 수원시'],
    ['부르는 중 (옛 지역)', () => deferred().promise, '광주광역시'],
    ['실패 (옛 지역)', () => Promise.reject(new ApiError({ code: 'NETWORK_ERROR' })), '광주광역시'],
  ])(
    '[10] 목록이 %s인 동안에는 「목록에 없음」 안내가 뜨지 않는다',
    async (_label, regionsCall, region) => {
      vi.mocked(getRegions).mockImplementation(regionsCall)
      const w = await mountWith(region)

      expect(w.text()).not.toContain('지금 쓰는 지역 이름이 아닙니다')
      w.unmount()
    },
  )

  it('[10] 목록 「다시 시도」가 성공한 뒤에야 옛 지역 안내가 뜬다', async () => {
    vi.mocked(getRegions)
      .mockRejectedValueOnce(new ApiError({ code: 'NETWORK_ERROR' }))
      .mockResolvedValueOnce(REGIONS)
    const w = await mountWith('광주광역시')
    expect(w.text()).not.toContain('지금 쓰는 지역 이름이 아닙니다')

    await retryButton(w).trigger('click')
    await flushPromises()

    expect(w.text()).toContain(MISSING_NOTE('광주광역시'))
    w.unmount()
  })
})
