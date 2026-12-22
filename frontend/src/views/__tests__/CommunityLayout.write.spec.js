import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { RouterView } from 'vue-router'

import { refresh } from '@/api/auth'
import http from '@/api/http'
import router from '@/router'

// FR-BOARD-01.15 배포 검수 3차 글쓰기 (BOARD.md 수용 기준 6번: 새 테스트 10개 이하).
// 실제 router · 실제 틀 · 실제 화면을 쓰고 http만 목이다. CSS는 jsdom이 그리지 않아 모양은 소스 글자로 확인한다 (모양 캡처는 사람).
vi.mock('@/api/auth')
vi.mock('@/api/http', () => ({ default: { get: vi.fn() } }))

const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '테스트(주)',
}
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')

let wrapper
async function mountAt(path) {
  await router.push(path)
  wrapper = mount(RouterView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}

const lnb = () => wrapper.find('nav[aria-label="커뮤니티"]')
const marked = () =>
  lnb()
    .findAll('a')
    .filter((a) => ['전체', '질문', '정보 공유', '입찰 후기', '자유'].includes(a.text()))
    .filter((a) => a.attributes('aria-current'))
    .map((a) => a.text())

describe('FR-BOARD-01.15 글쓰기 화면 검수 (Z7)', () => {
  beforeEach(() => {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'a', member })
    vi.mocked(http.get).mockImplementation((url) => {
      if (url === '/posts/7') {
        return Promise.resolve({
          postId: 7,
          category: 'BID_REVIEW',
          title: '제목',
          content: '본문',
          author: { companyId: 3, companyName: '우리정보', withdrawn: false },
          mine: true,
          createdAt: '2026-12-04T14:20:00+09:00',
          updatedAt: '2026-12-04T14:20:00+09:00',
        })
      }
      return Promise.resolve({ items: [], page: 1, size: 8, totalCount: 0 })
    })
  })
  afterEach(async () => {
    wrapper?.unmount()
    wrapper = undefined
    await router.replace('/')
  })

  it('[2] 글쓰기: 주소의 ?category= 분류가 LNB 지금 항목이다', async () => {
    await mountAt('/posts/new?category=INFO')
    expect(marked()).toEqual(['정보 공유'])
  })

  it('[2] 글쓰기: 분류가 없거나 틀린 값이면 「전체」가 지금 항목이다', async () => {
    await mountAt('/posts/new')
    expect(marked()).toEqual(['전체'])

    await router.push('/posts/new?category=bid_talk')
    await flushPromises()
    expect(marked()).toEqual(['전체'])
  })

  it('[2] 글 수정: 그 글의 분류(글 보기와 같이 글을 받은 뒤 알림)가 LNB 지금 항목이다', async () => {
    await mountAt('/posts/7/edit')
    expect(marked()).toEqual(['입찰 후기'])
  })

  it('[2] 목록의 「글쓰기」는 고른 분류가 있을 때만 ?category=를 넘긴다', async () => {
    await mountAt('/posts?category=FREE')
    expect(wrapper.find('[data-testid="post-write"]').attributes('href')).toBe(
      '/posts/new?category=FREE',
    )

    await router.push('/posts')
    await flushPromises()
    expect(wrapper.find('[data-testid="post-write"]').attributes('href')).toBe('/posts/new')
  })

  it('[3] 글쓰기 · 글 수정은 경로 줄 아래 간격이 12px 더(mb-5), 목록은 그대로(mb-2)다', async () => {
    await mountAt('/posts')
    expect(wrapper.find('nav[aria-label="경로"]').classes()).toContain('mb-2')

    await router.push('/posts/new')
    await flushPromises()
    expect(wrapper.find('nav[aria-label="경로"]').classes()).toContain('mb-5')
    expect(wrapper.find('nav[aria-label="경로"]').classes()).not.toContain('mb-2')

    await router.push('/posts/7/edit')
    await flushPromises()
    expect(wrapper.find('nav[aria-label="경로"]').classes()).toContain('mb-5')
  })

  it('[1] 글쓰기 · 글 수정 폼에 전용 클래스 post-form--paper가 붙고, 목록 화면에는 없다', async () => {
    await mountAt('/posts/new')
    expect(wrapper.find('form.post-form').classes()).toContain('post-form--paper')

    await router.push('/posts/7/edit')
    await flushPromises()
    expect(wrapper.find('form.post-form').classes()).toContain('post-form--paper')

    await router.push('/posts')
    await flushPromises()
    expect(wrapper.find('.post-form--paper').exists()).toBe(false)
  })

  it('[1] 폼 전용 규칙: 흰 바탕 · 1px --border · 올림도 같은 색 · 초점 --accent-deep 1px, 오류 칸은 건드리지 않고, 공통 G2 규칙은 그대로다', () => {
    const form = read('src/components/posts/PostForm.vue')
    const rule = (selector) => {
      const at = form.indexOf(selector)
      if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
      return form.slice(at, form.indexOf('}', at))
    }
    expect(rule('.post-form--paper :deep(.v-field.v-field--variant-outlined) {')).toMatch(
      /background:\s*var\(--white\)/,
    )
    const base = rule('.post-form--paper :deep(.v-field--variant-outlined:not(.v-field--error)')
    expect(base).toMatch(/--v-field-border-opacity:\s*1/)
    expect(base).toMatch(/--v-field-border-width:\s*1px/)
    expect(base).toMatch(/color:\s*var\(--border\)/)
    expect(rule(':hover .v-field__outline')).toMatch(/color:\s*var\(--border\)/)
    const focus = rule('.v-field--focused:not(.v-field--error) .v-field__outline')
    expect(focus).toMatch(/--v-field-border-width:\s*1px/)
    expect(focus).toMatch(/color:\s*var\(--accent-deep\)\s*!important/)
    // 관련 공고 찾기 칸
    expect(rule('.post-form--paper :deep(.post-bid-picker__search) {')).toMatch(
      /border-color:\s*var\(--border\)[\s\S]*background:\s*var\(--white\)/,
    )
    expect(rule('.post-form--paper :deep(.post-bid-picker__search:focus-within)')).toMatch(
      /border-color:\s*var\(--accent-deep\)/,
    )
    // 다른 화면 입력 칸(G2)은 그대로: 공통 규칙은 여전히 회색 바탕이다
    expect(read('src/styles/vuetify-theme.css')).toMatch(
      /\.v-field\.v-field--variant-outlined \{\s*background:\s*var\(--field-bg\)/,
    )
  })

  it('[4] 머리 그림은 band-420 원본 찰떡 + 말풍선 SVG이고 둘 다 aria-hidden 한 덩어리(같이 숨쉼)이다', async () => {
    await mountAt('/posts/new')
    const mascot = wrapper.find('.community-layout__mascot')
    expect(mascot.attributes('aria-hidden')).toBe('true')
    expect(mascot.find('img').attributes('src')).toContain('band-420')
    expect(mascot.find('img').attributes('alt')).toBe('')
    expect(mascot.find('svg').exists()).toBe(true)
    expect(wrapper.find('img[src*="chat-128"]').exists()).toBe(false)
  })

  it('FR-BOARD-02.10 [9] 말풍선은 점 세 개에 회색(--bg · --border)을 쓰지 않고, 찰떡만 곱하기 섞기 겹에 있다', async () => {
    await mountAt('/posts/new')
    expect(wrapper.findAll('.community-layout__bubble-dot')).toHaveLength(3)
    const multiply = wrapper.find('.community-layout__mascot-layer--multiply')
    expect(multiply.find('img').exists()).toBe(true)
    expect(multiply.find('svg').exists()).toBe(false)

    const source = read('src/views/CommunityLayout.vue')
    const shape = source.slice(source.indexOf('.community-layout__bubble-shape {'))
    expect(shape.slice(0, shape.indexOf('}'))).toMatch(/fill:\s*var\(--fab-bg\)/)
    expect(shape.slice(0, shape.indexOf('}'))).not.toMatch(/var\(--(bg|border)\)/)
  })
})
