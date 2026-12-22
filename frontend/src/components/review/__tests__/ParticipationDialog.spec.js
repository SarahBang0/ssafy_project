import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { confirmParticipation, getParticipationCandidates } from '@/api/agencies'
import ParticipationDialog from '@/components/review/ParticipationDialog.vue'

vi.mock('@/api/agencies', () => ({
  getParticipationCandidates: vi.fn(),
  confirmParticipation: vi.fn(),
}))

// FR-REVIEW-04.8 (D-106): 참가 확인 창. 서버 계약은 가짜 응답으로만 확인한다
const ITEMS = [
  { bidNo: 'B1', bidTitle: '청사 보수 공사', openAt: '2026-12-01T10:30:00+09:00', verified: false },
  {
    bidNo: 'B2',
    bidTitle: '도서관 신축 공사',
    openAt: '2026-11-20T14:00:00+09:00',
    verified: true,
  },
  {
    bidNo: 'B3',
    bidTitle: '체육관 지붕 방수 공사',
    openAt: '2026-11-10T09:00:00+09:00',
    verified: false,
  },
]
const failure = (code, status) => new ApiError({ code, message: '서버 문구', status })

let wrapper
const body = () => new DOMWrapper(document.body)
const radios = () => body().findAll('input[type="radio"]')
const submitButton = () => body().find('.participation-dialog__submit')
const alertText = () => body().find('[role="alert"]').text()

async function open() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
  })
  wrapper = mount(ParticipationDialog, {
    props: { modelValue: true, agencyCode: '7010000' },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
}
async function pick(index) {
  await radios()[index].setValue(true)
}
async function submit() {
  await submitButton().trigger('click')
  await flushPromises()
}

describe('FR-REVIEW-04.8 참가 확인 창 화면', () => {
  beforeEach(() => {
    vi.mocked(getParticipationCandidates).mockReset()
    vi.mocked(confirmParticipation).mockReset()
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: () => {},
      removeEventListener: () => {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('안내와 공고 목록(공고명 · 개찰 시각)을 보이고, 확인된 공고는 「확인됨」 표시와 함께 고를 수 없다', async () => {
    vi.mocked(getParticipationCandidates).mockResolvedValue({ items: ITEMS })
    await open()

    expect(getParticipationCandidates).toHaveBeenCalledWith('7010000')
    expect(body().text()).toContain('참가 확인')
    expect(body().text()).toContain('이 기관에서 우리 회사가 투찰한 공고를 고르십시오')
    expect(radios()).toHaveLength(3)
    expect(body().text()).toContain('청사 보수 공사')
    expect(body().text()).toContain('개찰 2026.12.01 10:30')
    expect(radios().map((r) => r.element.disabled)).toEqual([false, true, false])
    expect(
      body()
        .findAll('.ui-chip--ok')
        .map((c) => c.text()),
    ).toEqual(['확인됨'])
    expect(submitButton().element.disabled).toBe(true) // 고른 것이 없다

    await pick(0)
    expect(submitButton().element.disabled).toBe(false)
  })

  it('불러오는 중에는 안내 글자, 빈 목록이면 빈 안내와 막힌 확인 단추를 보인다', async () => {
    vi.mocked(getParticipationCandidates).mockReturnValue(new Promise(() => {}))
    await open()
    expect(body().text()).toContain('공고 목록을 불러오는 중입니다')
    wrapper.unmount()
    document.body.innerHTML = ''

    vi.mocked(getParticipationCandidates).mockResolvedValue({ items: [] })
    await open()
    expect(body().text()).toContain('이 기관에서 개찰이 끝난 공고가 없습니다')
    expect(radios()).toHaveLength(0)
    expect(submitButton().element.disabled).toBe(true)
  })

  it('목록을 못 불러오면 안내와 「다시 시도」를 보이고, 다시 시도하면 목록이 나온다', async () => {
    vi.mocked(getParticipationCandidates)
      .mockRejectedValueOnce(failure('NETWORK_ERROR', 0))
      .mockResolvedValueOnce({ items: ITEMS })
    await open()

    expect(body().text()).toContain('공고 목록을 불러오지 못했습니다')
    await body().find('.retry-notice__button').trigger('click')
    await flushPromises()
    expect(getParticipationCandidates).toHaveBeenCalledTimes(2)
    expect(radios()).toHaveLength(3)
  })
})

describe('FR-REVIEW-04.8 참가 확인 요청 결과', () => {
  beforeEach(() => {
    vi.mocked(getParticipationCandidates).mockReset()
    vi.mocked(confirmParticipation).mockReset()
    vi.mocked(getParticipationCandidates).mockResolvedValue({ items: ITEMS })
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: () => {},
      removeEventListener: () => {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('verified true면 고른 공고 번호로 요청하고 창을 닫으며 verified를 올린다', async () => {
    vi.mocked(confirmParticipation).mockResolvedValue({ verified: true })
    await open()
    await pick(2)
    await submit()

    expect(confirmParticipation).toHaveBeenCalledWith('7010000', 'B3')
    expect(wrapper.emitted('verified')).toHaveLength(1)
    expect(wrapper.emitted('update:modelValue')).toEqual([[false]])
  })

  it('verified false면 창을 두고 문구를 보이며, 다른 공고를 고르면 문구가 지워진다', async () => {
    vi.mocked(confirmParticipation).mockResolvedValue({ verified: false })
    await open()
    await pick(0)
    await submit()

    expect(alertText()).toBe(
      '이 공고의 투찰 업체에서 우리 회사 사업자번호를 찾지 못했습니다. 다른 공고를 골라 주십시오',
    )
    expect(wrapper.emitted('verified')).toBeUndefined()
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    await pick(2)
    expect(body().find('[role="alert"]').exists()).toBe(false)
  })

  it('409 BUSINESS_NO_REQUIRED면 번호 안내와 회사 프로필 링크를 보인다', async () => {
    vi.mocked(confirmParticipation).mockRejectedValue(failure('BUSINESS_NO_REQUIRED', 409))
    await open()
    await pick(0)
    await submit()

    expect(alertText()).toContain(
      '회사 프로필에 사업자번호가 없습니다. 번호를 넣은 뒤 다시 시도해 주십시오',
    )
    const link = body().find('[role="alert"] a')
    expect(link.text()).toBe('회사 프로필로 가기')
    expect(link.attributes('href')).toBe('/company')
  })

  it('503 G2B_UNAVAILABLE이면 조달청 연결 실패 문구를 보인다 (서버 message는 쓰지 않는다)', async () => {
    vi.mocked(confirmParticipation).mockRejectedValue(failure('G2B_UNAVAILABLE', 503))
    await open()
    await pick(0)
    await submit()

    expect(alertText()).toBe('조달청에 연결하지 못했습니다. 잠시 후 다시 시도해 주십시오')
    expect(submitButton().element.disabled).toBe(false) // 다시 시도할 수 있다
  })

  it('400 INVALID_INPUT이면 안내와 「목록 다시 불러오기」를 보이고, 누르면 목록을 다시 부른다', async () => {
    vi.mocked(confirmParticipation).mockRejectedValue(failure('INVALID_INPUT', 400))
    await open()
    await pick(0)
    await submit()

    expect(alertText()).toContain('이 공고는 고를 수 없습니다. 목록을 다시 불러와 주십시오')
    await body().find('[role="alert"] button').trigger('click')
    await flushPromises()
    expect(getParticipationCandidates).toHaveBeenCalledTimes(2)
  })

  it('[FR-MYPAGE-01.29] 라디오는 사이트 공통 원 모양(ui-radio)이다', async () => {
    vi.mocked(getParticipationCandidates).mockResolvedValue({ items: ITEMS })
    await open()

    expect(radios()).toHaveLength(3)
    expect(radios().every((r) => r.classes().includes('ui-radio'))).toBe(true)
  })
})
