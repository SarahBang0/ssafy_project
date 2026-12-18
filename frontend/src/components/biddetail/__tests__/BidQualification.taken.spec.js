import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getChecklist } from '@/api/plans'
import * as api from '@/api/qualification'
import { addBidChecklist } from '@/api/watches'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

import { EXPLAIN_ACCEPTED, EXPLAIN_DONE, QUALIFICATION } from './qualificationFixtures'

// FR-BID-03.25 (03.22 11번, 12/17 지은 · 예진 B 결정): 찜 체크리스트에 이미 있는 줄은 체크 칸 대신 「이미 담김」.
// 고를 수 있는 줄의 담을 제목: 「직접생산확인증명서 준비」 · 「회사 프로필에 면허 등록」(FR-PLAN-06.7) · 「기업 규모 확인」.
vi.mock('@/api/qualification', () => ({
  getQualification: vi.fn(),
  requestQualificationExplain: vi.fn(),
  getQualificationQuestion: vi.fn(),
}))
vi.mock('@/api/watches', () => ({ addBidChecklist: vi.fn() }))
vi.mock('@/api/plans', () => ({ getChecklist: vi.fn() }))

const add = vi.mocked(addBidChecklist)
const load = vi.mocked(getChecklist)
const item = (itemId, title) => ({ itemId, title, done: false, sortOrder: itemId })

let wrapper
async function mountSection({ watchId = 37, watched = true } = {}) {
  useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '(주)한빛소프트' } })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/bids/R1')
  wrapper = mount(BidQualification, {
    props: { bidNo: 'R1', watched, watchId },
    global: { plugins: [router] },
  })
  await flushPromises()
  await vi.advanceTimersByTimeAsync(2000)
  await flushPromises()
}

const rows = () => wrapper.findAll('tbody tr')
const nameOf = (tr) => tr.find('.qualification__name').text()
const rowOf = (name) => rows().find((tr) => nameOf(tr) === name)
const checkNames = () =>
  rows()
    .filter((tr) => tr.find('input[type="checkbox"]').exists())
    .map(nameOf)
const takenNames = () =>
  rows()
    .filter((tr) => tr.find('[data-testid="checklist-taken"]').exists())
    .map(nameOf)
const button = () => wrapper.get('[data-testid="checklist-pick-button"]')

describe('FR-BID-03.25 자격 검사 「이미 담김」', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.mocked(api.getQualification).mockResolvedValue({
      ...structuredClone(QUALIFICATION),
      region: { status: 'MET', limits: ['경상남도'], reasons: [] },
    })
    vi.mocked(api.requestQualificationExplain).mockResolvedValue(structuredClone(EXPLAIN_ACCEPTED))
    vi.mocked(api.getQualificationQuestion).mockResolvedValue(structuredClone(EXPLAIN_DONE))
    add.mockReset()
    load.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('찜 체크리스트에 같은 제목이 있는 줄은 체크 칸 대신 「이미 담김」이고, 글자가 조금이라도 다르면 체크 칸', async () => {
    load.mockResolvedValue({
      items: [
        item(1, '서류 확인'),
        item(2, '기업 규모 확인'),
        item(3, '직접생산확인증명서  준비'), // 안쪽 공백 두 칸 → 다른 제목
      ],
    })
    await mountSection()
    expect(load).toHaveBeenCalledWith(37)
    expect(takenNames()).toEqual(['기업 규모'])
    expect(checkNames()).toEqual(['직접생산확인증명서', '면허'])
    const taken = rowOf('기업 규모').get('[data-testid="checklist-taken"]')
    expect(taken.text()).toBe('이미 담김')
    expect(taken.find('.lucide-circle-check').exists()).toBe(true)
    expect(button().text()).toContain('고른 항목 체크리스트에 담기')
  })

  it('담기에 성공하면 다시 받지 않고 방금 담은 줄을 바로 「이미 담김」으로 바꾼다', async () => {
    load.mockResolvedValue({ items: [item(1, '서류 확인')] })
    add.mockResolvedValue({ added: 1, skipped: 1, items: [] })
    await mountSection()
    await rowOf('면허').get('input[type="checkbox"]').setValue(true)
    await rowOf('기업 규모').get('input[type="checkbox"]').setValue(true)
    await button().trigger('click')
    await flushPromises()
    expect(takenNames()).toEqual(['면허', '기업 규모'])
    expect(checkNames()).toEqual(['직접생산확인증명서'])
    expect(load).toHaveBeenCalledTimes(1)
  })

  it('담기가 실패하면 「이미 담김」으로 바꾸지 않고 고른 것도 그대로다', async () => {
    load.mockResolvedValue({ items: [] })
    add.mockRejectedValue(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
    await mountSection()
    await rowOf('면허').get('input[type="checkbox"]').setValue(true)
    await button().trigger('click')
    await flushPromises()
    expect(takenNames()).toEqual([])
    expect(rowOf('면허').get('input[type="checkbox"]').element.checked).toBe(true)
  })

  it('받기 전에는 체크 칸 그대로, 받기가 실패하면 알리지 않고 모두 고를 수 있다', async () => {
    let fail
    load.mockReturnValue(new Promise((_, reject) => (fail = reject)))
    await mountSection()
    expect(checkNames()).toEqual(['직접생산확인증명서', '면허', '기업 규모'])

    fail(new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }))
    await flushPromises()
    expect(checkNames()).toEqual(['직접생산확인증명서', '면허', '기업 규모'])
    expect(takenNames()).toEqual([])
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.emitted('unwatched')).toBeUndefined()
  })

  it('받기 전에 고른 줄이 이미 담긴 것이면 고른 것에서 뺀다', async () => {
    let done
    load.mockReturnValue(new Promise((resolve) => (done = resolve)))
    await mountSection()
    await rowOf('기업 규모').get('input[type="checkbox"]').setValue(true)
    expect(button().text()).toContain('(1)')

    done({ items: [item(1, '기업 규모 확인')] })
    await flushPromises()
    expect(takenNames()).toEqual(['기업 규모'])
    expect(button().text()).not.toContain('(1)')
    expect(button().attributes('disabled')).toBeDefined()
  })

  it('받기보다 담기가 먼저 끝나도 늦게 온 체크리스트가 방금 담은 줄을 되돌리지 않는다', async () => {
    let done
    load.mockReturnValue(new Promise((resolve) => (done = resolve)))
    add.mockResolvedValue({ added: 1, skipped: 0, items: [] })
    await mountSection()
    await rowOf('면허').get('input[type="checkbox"]').setValue(true)
    await button().trigger('click')
    await flushPromises()
    expect(takenNames()).toEqual(['면허'])

    done({ items: [item(1, '기업 규모 확인')] }) // 담기 전에 읽은 목록이라 면허가 없다
    await flushPromises()
    expect(takenNames()).toEqual(['면허', '기업 규모'])
  })

  it('찜 번호(watchId)가 없으면 부르지 않고 모두 고를 수 있다', async () => {
    await mountSection({ watchId: null })
    expect(load).not.toHaveBeenCalled()
    expect(checkNames()).toEqual(['직접생산확인증명서', '면허', '기업 규모'])
  })

  // #1644 변경 요청: 상세를 연 뒤 새로 찜하면 bid.watchId는 계속 null이라 watchId만 보면 찜을 풀어도 담긴 표시가 남는다
  it('찜 안 한 공고 → 찜 → 담기 → 찜 풀기 → 다시 찜 하면 「이미 담김」이 비워져 다시 고를 수 있다', async () => {
    add.mockResolvedValue({ added: 1, skipped: 0, items: [] })
    await mountSection({ watchId: null, watched: false })
    await wrapper.setProps({ watched: true })
    await flushPromises()
    await rowOf('직접생산확인증명서').get('input[type="checkbox"]').setValue(true)
    await button().trigger('click')
    await flushPromises()
    expect(takenNames()).toEqual(['직접생산확인증명서'])

    await wrapper.setProps({ watched: false })
    await flushPromises()
    await wrapper.setProps({ watched: true })
    await flushPromises()
    expect(takenNames()).toEqual([])
    expect(checkNames()).toEqual(['직접생산확인증명서', '면허', '기업 규모'])
    expect(load).not.toHaveBeenCalled()
  })

  it('고를 줄이 모두 이미 담겼으면 버튼이 꺼지고 「모두 담았습니다」', async () => {
    load.mockResolvedValue({
      items: [
        item(1, '직접생산확인증명서 준비'),
        item(2, '회사 프로필에 면허 등록'),
        item(3, '기업 규모 확인'),
      ],
    })
    await mountSection()
    expect(checkNames()).toEqual([])
    expect(takenNames()).toEqual(['직접생산확인증명서', '면허', '기업 규모'])
    expect(button().text()).toBe('모두 담았습니다')
    expect(button().attributes('disabled')).toBeDefined()
  })
})
