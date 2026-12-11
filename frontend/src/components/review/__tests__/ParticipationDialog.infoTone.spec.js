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

// FR-REVIEW-04.12: 「목록에 없음」(200 verified false)은 안내 톤, 나머지 오류는 빨간 글자
const ITEMS = [
  { bidNo: 'B1', bidTitle: '청사 보수 공사', openAt: '2026-12-01T10:30:00+09:00', verified: false },
]
const NOT_FOUND =
  '이 공고의 투찰 업체에서 우리 회사 사업자번호를 찾지 못했습니다. 다른 공고를 골라 주십시오'
const failure = (code, status) => new ApiError({ code, message: '서버 문구', status })

let wrapper
const body = () => new DOMWrapper(document.body)
const result = () => body().find('.participation-dialog__result')

async function openAndConfirm() {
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
  await body().find('input[type="radio"]').setValue(true)
  await body().find('.participation-dialog__submit').trigger('click')
  await flushPromises()
}

describe('FR-REVIEW-04.12 참가 확인 「목록에 없음」 안내 톤', () => {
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

  it('200 verified false는 읽기 프로그램이 읽는 칸 안에서 안내 톤으로 보이고 빨간 글자가 없다', async () => {
    vi.mocked(confirmParticipation).mockResolvedValue({ verified: false })
    await openAndConfirm()

    const alert = body().find('[role="alert"]')
    expect(alert.exists()).toBe(true)
    expect(alert.find('.ui-info-note').text()).toBe(NOT_FOUND)
    expect(alert.find('.ui-danger').exists()).toBe(false)
  })

  it('503은 빨간 글자 그대로이고 안내 톤이 아니다', async () => {
    vi.mocked(confirmParticipation).mockRejectedValue(failure('G2B_UNAVAILABLE', 503))
    await openAndConfirm()

    expect(result().find('.ui-danger').text()).toBe(
      '조달청에 연결하지 못했습니다. 잠시 후 다시 시도해 주십시오',
    )
    expect(result().find('.ui-info-note').exists()).toBe(false)
  })

  it('409 BUSINESS_NO_REQUIRED는 빨간 글자와 「회사 프로필로 가기」 링크가 그대로이고 안내 톤이 아니다', async () => {
    vi.mocked(confirmParticipation).mockRejectedValue(failure('BUSINESS_NO_REQUIRED', 409))
    await openAndConfirm()

    expect(result().find('.ui-danger').exists()).toBe(true)
    expect(result().text()).toContain('회사 프로필로 가기')
    expect(result().find('.ui-info-note').exists()).toBe(false)
  })
})
