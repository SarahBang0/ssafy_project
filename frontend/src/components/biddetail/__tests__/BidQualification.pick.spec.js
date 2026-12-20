import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import * as api from '@/api/qualification'
import { addBidChecklist } from '@/api/watches'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

import { EXPLAIN_ACCEPTED, EXPLAIN_DONE, QUALIFICATION } from './qualificationFixtures'

// FR-PLAN-06.5 자격 검사 「고른 항목 체크리스트에 담기」 (PLAN.md FR-PLAN-06 정한 것 3 · 5 · 6 · 7 · 10번,
// 지시 6 추가 ① 「같은 규칙」, 프론트 정한 것 2026-12-09). 담기 응답은 07 621행 모양의 가짜 값이다.
vi.mock('@/api/qualification', () => ({
  getQualification: vi.fn(),
  requestQualificationExplain: vi.fn(),
  getQualificationQuestion: vi.fn(),
}))
vi.mock('@/api/watches', () => ({ addBidChecklist: vi.fn() }))

const add = vi.mocked(addBidChecklist)

let wrapper
async function mountSection({ watched = true, loggedIn = true, explain = true } = {}) {
  if (loggedIn)
    useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '(주)한빛소프트' } })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/bids/R1')
  wrapper = mount(BidQualification, {
    props: { bidNo: 'R1', watched },
    global: { plugins: [router] },
  })
  await flushPromises()
  if (explain) {
    await vi.advanceTimersByTimeAsync(2000)
    await flushPromises()
  }
}

const rows = () => wrapper.findAll('tbody tr')
const nameOf = (tr) => tr.find('.qualification__name').text()
const checkOf = (name) =>
  rows()
    .find((tr) => nameOf(tr) === name)
    .find('input[type="checkbox"]')
const checkedNames = () =>
  rows()
    .filter((tr) => tr.find('input[type="checkbox"]').exists())
    .map(nameOf)
const button = () => wrapper.find('[data-testid="checklist-pick-button"]')
const note = () => wrapper.find('[data-testid="checklist-watch-note"]')
async function submit() {
  await button().trigger('click')
  await flushPromises()
}

describe('FR-PLAN-06.5 자격 검사 담기', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    // 지역은 충족, 면허는 확인 필요(프로필 비어 있음), AI는 기업 규모(확인 필요) · 직접생산확인증명서(미충족)
    vi.mocked(api.getQualification).mockResolvedValue({
      ...structuredClone(QUALIFICATION),
      region: { status: 'MET', limits: ['경상남도'], reasons: [] },
    })
    vi.mocked(api.requestQualificationExplain).mockResolvedValue(structuredClone(EXPLAIN_ACCEPTED))
    vi.mocked(api.getQualificationQuestion).mockResolvedValue(structuredClone(EXPLAIN_DONE))
    add.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('찜했으면 「미충족」 · 「확인 필요」 줄에만 체크 칸이 있고 「충족」 줄에는 없다', async () => {
    await mountSection()
    expect(rows().map(nameOf)).toEqual(['직접생산확인증명서', '면허', '기업 규모', '지역 제한'])
    expect(checkedNames()).toEqual(['직접생산확인증명서', '면허', '기업 규모'])
    expect(checkOf('직접생산확인증명서').attributes('aria-label')).toBe('직접생산확인증명서 고르기')
  })

  // FR-BID-03.21 5번: 열이 있으면 머리 칸에 「담기」, 고를 줄이 없으면 열이 없다
  it('고를 줄이 있으면 머리 칸에 「담기」가 보이고, 없으면(모두 충족) 체크 열이 없다', async () => {
    await mountSection()
    expect(wrapper.find('thead th.qualification__pick').text()).toBe('담기')
    wrapper.unmount()

    vi.mocked(api.getQualification).mockResolvedValue({
      ...structuredClone(QUALIFICATION),
      status: 'MET',
      region: { status: 'MET', limits: ['경상남도'], reasons: [] },
      license: { status: 'MET', groups: [], reasons: [] },
    })
    vi.mocked(api.getQualificationQuestion).mockResolvedValue({
      ...structuredClone(EXPLAIN_DONE),
      items: [],
    })
    await mountSection()
    expect(wrapper.find('.qualification__pick').exists()).toBe(false)
    expect(wrapper.find('.qualification__col-pick').exists()).toBe(false)
    expect(wrapper.find('[data-testid="checklist-pick-button"]').exists()).toBe(true)
  })

  it('버튼은 표 아래 오른쪽 하나이고 0개면 꺼진다. 「프로필 채우기」는 그대로다', async () => {
    await mountSection()
    expect(wrapper.findAll('[data-testid="checklist-pick-button"]')).toHaveLength(1)
    expect(button().element.closest('table')).toBeNull()
    const table = wrapper.get('table').element
    expect(
      table.compareDocumentPosition(button().element) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
    expect(button().attributes('disabled')).toBeDefined()
    expect(wrapper.findAll('[data-testid="qualification-fill"]').length).toBeGreaterThan(0)
  })

  it('AI 항목은 AI 설명(근거)이 보이기 전에는 없고, 서버 판정 줄은 바로 고를 수 있다', async () => {
    vi.mocked(api.getQualificationQuestion).mockReturnValue(new Promise(() => {}))
    await mountSection({ explain: false })
    expect(checkedNames()).toEqual(['면허'])
    expect(rows().some((tr) => nameOf(tr) === '기업 규모')).toBe(false)
  })

  it('담는 글: AI 미충족은 「… 준비」, AI 확인 필요는 「… 확인」, 서버 판정 줄은 할 일 문장(FR-PLAN-06.7)', async () => {
    add.mockResolvedValue({ added: 3, skipped: 0, items: [] })
    await mountSection()
    await checkOf('기업 규모').setValue(true)
    await checkOf('직접생산확인증명서').setValue(true)
    await checkOf('면허').setValue(true)
    expect(button().text()).toContain('(3)')
    await submit()
    expect(add).toHaveBeenCalledWith('R1', [
      '기업 규모 확인',
      '직접생산확인증명서 준비',
      '회사 프로필에 면허 등록',
    ])
  })

  it('성공하면 결과 문구와 「보드에서 보기」, 고른 것은 풀린다', async () => {
    add.mockResolvedValue({ added: 1, skipped: 1, items: [] })
    await mountSection()
    await checkOf('면허').setValue(true)
    await checkOf('기업 규모').setValue(true)
    await submit()
    const result = wrapper.get('[data-testid="checklist-pick-result"]')
    expect(result.text()).toContain('1개를 담았습니다 · 1개는 이미 있습니다')
    expect(result.get('a').attributes('href')).toBe('/plans')
    // FR-BID-03.25: 담은 줄은 체크 칸 대신 「이미 담김」이 되고, 고른 개수는 비워진다
    expect(button().text()).not.toContain('(')
    const taken = (name) =>
      rows()
        .find((tr) => nameOf(tr) === name)
        .find('[data-testid="checklist-taken"]')
        .exists()
    expect(taken('면허') && taken('기업 규모')).toBe(true)
    expect(checkOf('직접생산확인증명서').element.checked).toBe(false)
  })

  it('요청 중에는 다시 누를 수 없다', async () => {
    add.mockReturnValue(new Promise(() => {}))
    await mountSection()
    await checkOf('면허').setValue(true)
    await submit()
    expect(button().attributes('disabled')).toBeDefined()
    await submit()
    expect(add).toHaveBeenCalledTimes(1)
  })

  it('실패해도 판정 표는 그대로, 고른 것도 그대로이고 「다시 시도」로 다시 담는다', async () => {
    add
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
      .mockResolvedValueOnce({ added: 1, skipped: 0, items: [] })
    await mountSection()
    await checkOf('면허').setValue(true)
    await submit()
    expect(wrapper.get('.retry-notice [role="alert"]').text()).toBe('체크리스트에 담지 못했습니다')
    expect(rows()).toHaveLength(4)
    expect(checkOf('면허').element.checked).toBe(true)

    await wrapper.get('.retry-notice__button').trigger('click')
    await flushPromises()
    expect(add).toHaveBeenLastCalledWith('R1', ['회사 프로필에 면허 등록'])
    expect(wrapper.find('[data-testid="checklist-pick-result"]').exists()).toBe(true)
  })

  it('404 WATCH_NOT_FOUND면 찜 안내로 바꾸고 unwatched를 올린다', async () => {
    add.mockRejectedValue(new ApiError({ code: 'WATCH_NOT_FOUND', message: 'x', status: 404 }))
    await mountSection()
    await checkOf('면허').setValue(true)
    await submit()
    expect(note().text()).toBe('찜하면 체크리스트에 담을 수 있습니다')
    expect(wrapper.findAll('tbody input[type="checkbox"]')).toHaveLength(0)
    expect(wrapper.emitted('unwatched')).toHaveLength(1)
  })

  it('찜하지 않았으면 체크 칸 · 버튼 대신 안내, 찜하면(watched) 바로 바뀐다', async () => {
    await mountSection({ watched: false })
    expect(note().text()).toBe('찜하면 체크리스트에 담을 수 있습니다')
    expect(wrapper.findAll('tbody input[type="checkbox"]')).toHaveLength(0)
    expect(button().exists()).toBe(false)

    await wrapper.setProps({ watched: true })
    expect(note().exists()).toBe(false)
    expect(checkedNames()).toEqual(['직접생산확인증명서', '면허', '기업 규모'])
  })

  it('비로그인은 지금 안내(로그인) 그대로이고 담기 안내가 없다', async () => {
    await mountSection({ watched: false, loggedIn: false, explain: false })
    expect(wrapper.text()).toContain('로그인하면 우리 회사가 지원할 수 있는지 검사해 드립니다')
    expect(note().exists()).toBe(false)
    expect(button().exists()).toBe(false)
  })

  it('20개를 고르면 나머지를 막고 「한 번에 20개까지 담을 수 있습니다」', async () => {
    const items = Array.from({ length: 21 }, (_, i) => ({
      name: `항목 ${i + 1}`,
      requirement: '-',
      companyValue: '-',
      status: 'NOT_MET',
      citations: [],
    }))
    vi.mocked(api.getQualificationQuestion).mockResolvedValue({
      ...structuredClone(EXPLAIN_DONE),
      items,
    })
    await mountSection()
    const boxes = () => wrapper.findAll('tbody input[type="checkbox"]')
    expect(boxes()).toHaveLength(22) // AI 21 + 면허
    for (let i = 0; i < 20; i += 1) await boxes()[i].setValue(true)
    expect(wrapper.get('[data-testid="checklist-pick-limit"]').text()).toBe(
      '한 번에 20개까지 담을 수 있습니다',
    )
    expect(boxes()[20].attributes('disabled')).toBeDefined()
    expect(boxes()[21].attributes('disabled')).toBeDefined()
  })
})
