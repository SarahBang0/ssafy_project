import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { getProfile } from '@/api/companies'
import ReviewDialog from '@/components/review/ReviewDialog.vue'

// FR-REVIEW-04.10 (D-106): 쓰기 창 안내는 회사 프로필의 사업자번호 유무로 갈린다
vi.mock('@/api/http', () => ({ default: { post: vi.fn(), put: vi.fn() } }))
vi.mock('@/api/companies', () => ({ getProfile: vi.fn() }))

let wrapper
async function open(props = {}) {
  wrapper = mount(ReviewDialog, {
    props: { modelValue: true, agencyCode: '701', agencyName: '서울특별시교육청', ...props },
    attachTo: document.body,
  })
  await flushPromises()
}
const notice = () => new DOMWrapper(document.body).find('[data-testid="review-notice"]')

describe('FR-REVIEW-04.10 리뷰 쓰기 창 안내', () => {
  beforeEach(() => {
    vi.mocked(getProfile).mockReset()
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

  it('사업자번호가 있으면 참가 확인 뒤 점수에 반영된다는 안내를 보인다 (고치기도 같다)', async () => {
    vi.mocked(getProfile).mockResolvedValue({ businessNo: '1234567890' })
    await open({ review: { reviewId: 7, content: '글' } })

    expect(getProfile).toHaveBeenCalledTimes(1)
    expect(notice().text()).toBe(
      '쓴 뒤 「참가 확인」으로 이 기관 공고에 투찰한 것이 확인되면 점수에 반영됩니다',
    )
    expect(
      notice().find('.lucide-info').element.closest('.v-icon').getAttribute('aria-hidden'),
    ).toBe('true')
  })

  it('사업자번호가 null이거나 빈 글이면 프로필에 번호를 넣으라는 안내를 보인다', async () => {
    const expected =
      '사업자번호가 없으면 이 리뷰는 점수에 반영되지 않습니다. 회사 프로필에 번호를 넣고 쓴 뒤 「참가 확인」을 해 주십시오'
    vi.mocked(getProfile).mockResolvedValue({ businessNo: null })
    await open()
    expect(notice().text()).toBe(expected)
    wrapper.unmount()
    document.body.innerHTML = ''

    vi.mocked(getProfile).mockResolvedValue({ businessNo: '  ' })
    await open()
    expect(notice().text()).toBe(expected)
  })

  it('불러오는 중이거나 실패하면 안내를 보이지 않고 쓰기는 열려 있다', async () => {
    vi.mocked(getProfile).mockReturnValue(new Promise(() => {}))
    await open()
    expect(notice().exists()).toBe(false)
    expect(new DOMWrapper(document.body).find('textarea').exists()).toBe(true)
    wrapper.unmount()
    document.body.innerHTML = ''

    vi.mocked(getProfile).mockRejectedValue(new ApiError({ code: 'X', message: 'x', status: 500 }))
    await open()
    expect(notice().exists()).toBe(false)
  })
})
