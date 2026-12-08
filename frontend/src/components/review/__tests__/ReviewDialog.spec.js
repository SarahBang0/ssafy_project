import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import ReviewDialog from '@/components/review/ReviewDialog.vue'

// FR-REVIEW-02 리뷰 쓰기·고치기 창
vi.mock('@/api/http', () => ({ default: { post: vi.fn(), put: vi.fn() } }))

const post = vi.mocked(http.post)
const put = vi.mocked(http.put)

let wrapper
async function open(props = {}) {
  wrapper = mount(ReviewDialog, {
    props: { modelValue: true, agencyCode: '701', agencyName: '서울특별시교육청', ...props },
    attachTo: document.body,
  })
  await flushPromises()
}
const dialog = () => new DOMWrapper(document.body).find('[role="dialog"]')
const submit = () => dialog().find('.review-dialog__submit')
const star = (label, n) => dialog().find(`input[aria-label="${label} ${n}점"]`)
async function fill() {
  await star('과업 변경 빈도', 4).setValue()
  await star('대금 지급', 5).setValue()
  await star('소통', 3).setValue()
  await dialog().find('textarea').setValue('대금이 제때 들어왔습니다')
}

describe('FR-REVIEW-02 리뷰 창', () => {
  beforeEach(() => {
    post.mockReset()
    put.mockReset()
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

  it('별점 셋과 글을 모두 넣기 전에는 「등록」이 막힌다', async () => {
    await open()
    expect(dialog().find('[data-testid="review-notice"]').text()).toBe(
      '입찰에 참가한 기관만 써 주십시오',
    )
    expect(submit().attributes('disabled')).toBeDefined()

    await star('과업 변경 빈도', 4).setValue()
    await star('대금 지급', 5).setValue()
    await dialog().find('textarea').setValue('글')
    expect(submit().attributes('disabled')).toBeDefined()
  })

  it('등록하면 정수 별점과 글을 보내고 saved를 올린다', async () => {
    post.mockResolvedValue({ reviewId: 1 })
    await open()
    await fill()
    await submit().trigger('click')
    await flushPromises()

    expect(post).toHaveBeenCalledWith('/agencies/701/reviews', {
      ratingChange: 4,
      ratingPayment: 5,
      ratingCommunication: 3,
      content: '대금이 제때 들어왔습니다',
    })
    expect(wrapper.emitted('saved')).toHaveLength(1)
    expect(wrapper.emitted('update:modelValue')).toEqual([[false]])
  })

  it('이미 쓴 기관(409)이면 기존 리뷰를 지금 내용으로 고칠 수 있다', async () => {
    post.mockRejectedValue(
      new ApiError({
        code: 'REVIEW_ALREADY_EXISTS',
        message: 'x',
        status: 409,
        details: { reviewId: 7 },
      }),
    )
    put.mockResolvedValue({ reviewId: 7 })
    await open()
    await fill()
    await submit().trigger('click')
    await flushPromises()
    expect(dialog().text()).toContain('이 기관에는 이미 리뷰를 쓰셨습니다')

    const edit = dialog()
      .findAll('.v-btn')
      .find((b) => b.text() === '기존 리뷰 고치기')
    await edit.trigger('click')
    await submit().trigger('click')
    await flushPromises()

    expect(put).toHaveBeenCalledWith('/reviews/7', expect.objectContaining({ ratingChange: 4 }))
  })

  it('고치기로 열면 기존 값이 채워진다', async () => {
    await open({
      review: {
        reviewId: 7,
        ratingChange: 2,
        ratingPayment: 3,
        ratingCommunication: 4,
        content: '원래 글',
      },
    })

    expect(dialog().text()).toContain('리뷰 고치기')
    expect(star('대금 지급', 3).element.checked).toBe(true)
    expect(dialog().find('textarea').element.value).toBe('원래 글')
  })
})
