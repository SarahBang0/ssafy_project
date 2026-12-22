import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'

import ApiError from '@/api/ApiError'
import { getProfile } from '@/api/companies'
import http from '@/api/http'
import ReviewDialog from '@/components/review/ReviewDialog.vue'
import dialogSource from '@/components/review/ReviewDialog.vue?raw'

// FR-REVIEW-02 리뷰 쓰기·고치기 창
vi.mock('@/api/http', () => ({ default: { post: vi.fn(), put: vi.fn() } }))

// FR-REVIEW-04.10: 창이 열리면 회사 프로필(getProfile)을 불러 안내 문구를 고른다
vi.mock('@/api/companies', () => ({ getProfile: vi.fn() }))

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
    vi.mocked(getProfile).mockReset().mockResolvedValue({ businessNo: '1234567890' })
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
    // FR-REVIEW-04.10 (D-106): 「입찰에 참가한 기관만 써 주십시오」 안내가 참가 확인 안내로 바뀌었다
    expect(dialog().find('[data-testid="review-notice"]').text()).toBe(
      '쓴 뒤 「참가 확인」으로 이 기관 공고에 투찰한 것이 확인되면 점수에 반영됩니다',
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

  // BUG-919: 고치는 중 리뷰가 지워지면(PUT 404) 새로 쓰기로 바뀌고, 다시 누르면 새 리뷰로 등록된다
  it('고치는 중 지워진 리뷰(404)면 안내 뒤 새로 쓰기로 바뀌고, 쓴 값 그대로 다시 누르면 등록된다', async () => {
    put.mockRejectedValue(new ApiError({ code: 'REVIEW_NOT_FOUND', message: 'x', status: 404 }))
    post.mockResolvedValue({ reviewId: 8 })
    await open({
      review: {
        reviewId: 7,
        ratingChange: 2,
        ratingPayment: 3,
        ratingCommunication: 4,
        content: '원래 글',
      },
    })
    await star('대금 지급', 5).setValue()
    await dialog().find('textarea').setValue('고친 글')
    await submit().trigger('click')
    await flushPromises()

    expect(dialog().find('[role="alert"]').text()).toContain('이미 지워진 리뷰입니다')
    expect(dialog().text()).toContain('리뷰 쓰기')
    expect(submit().text()).toBe('등록')
    expect(star('대금 지급', 5).element.checked).toBe(true)
    expect(dialog().find('textarea').element.value).toBe('고친 글')

    await submit().trigger('click')
    await flushPromises()

    expect(put).toHaveBeenCalledTimes(1)
    expect(post).toHaveBeenCalledWith('/agencies/701/reviews', {
      ratingChange: 2,
      ratingPayment: 5,
      ratingCommunication: 4,
      content: '고친 글',
    })
    expect(wrapper.emitted('update:modelValue')).toEqual([[false]])
  })

  // FR-BID-02.31 1번: G2 입력 칸 모양, 1,000자를 넘으면 오류(빨간 1px · aria-invalid)
  it('리뷰 글 칸은 G2 모양이고 1,000자를 넘으면 오류 표시가 붙는다 (FR-BID-02.31)', async () => {
    await open()
    const text = dialog().find('textarea')
    await text.setValue('가'.repeat(1000))
    expect(text.classes()).not.toContain('review-dialog__text--invalid')
    expect(text.attributes('aria-invalid')).toBeUndefined()
    await text.setValue('가'.repeat(1001))
    expect(text.classes()).toContain('review-dialog__text--invalid')
    expect(text.attributes('aria-invalid')).toBe('true')

    const block = (sel) => {
      const at = dialogSource.indexOf(`${sel} {`)
      return dialogSource.slice(at, dialogSource.indexOf('}', at))
    }
    const base = block('.review-dialog__text')
    expect(base).toMatch(/background:\s*var\(--field-bg\)/)
    expect(base).toMatch(/border:\s*1px solid transparent/)
    expect(base).toMatch(/border-radius:\s*var\(--radius-md\)/)
    expect(base).toMatch(/font-size:\s*var\(--fs-body\)/)
    expect(block('.review-dialog__text--invalid:focus')).toMatch(/border-color:\s*var\(--danger\)/)
  })

  // FR-BID-02.32 2번: 1,000자를 넘으면 칸 아래 오류 문구를 aria-describedby로 이어 이유를 알린다
  it('1,000자를 넘으면 오류 문구가 보이고 글 칸이 aria-describedby로 그 문구를 가리킨다 (FR-BID-02.32)', async () => {
    await open()
    const text = dialog().find('textarea')
    await text.setValue('가'.repeat(1000))
    expect(text.attributes('aria-describedby')).toBeUndefined()
    expect(dialog().text()).not.toContain('리뷰는 1~1,000자로 입력해 주세요')
    await text.setValue('가'.repeat(1001))
    const id = text.attributes('aria-describedby')
    expect(id).toBeTruthy()
    expect(document.getElementById(id).textContent.trim()).toBe('리뷰는 1~1,000자로 입력해 주세요')
  })
})

// FR-BID-02.30 입력 칸 초점: 리뷰 글 칸은 맨 textarea라 브라우저 파란 초점 테두리가 보였다. 초점이면 다른 칸처럼 청록 1px
describe('리뷰 글 칸 초점 테두리 (FR-BID-02.30)', () => {
  it('초점이면 브라우저 테두리 없이 청록(--accent-strong) 테두리', () => {
    const at = dialogSource.indexOf('.review-dialog__text:focus {')
    expect(at).toBeGreaterThan(-1)
    const css = dialogSource.slice(at, dialogSource.indexOf('}', at))
    expect(css).toMatch(/outline:\s*none/)
    expect(css).toMatch(/border-color:\s*var\(--accent-strong\)/)
  })
})
