import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'

import { afterEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import http from '@/api/http'
import NotificationBell from '@/components/notification/NotificationBell.vue'

// FR-BID-01.68 8 · 9 (지은 댓글 95) 종의 빨간 숫자 크기 · 흰 테두리 · 자리
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), patch: vi.fn() } }))

let wrapper
afterEach(() => wrapper?.unmount())

describe('FR-BID-01.68 종 숫자', () => {
  it('높이 · 최소 폭 16px, 글자 10px 굵게, 둘레에 흰색 2px', () => {
    const source = readFileSync(
      resolve(cwd(), 'src/components/notification/NotificationBell.vue'),
      'utf8',
    )
    const rule = source.match(/\.noti-bell :deep\(\.v-badge__badge\) \{([^}]*)\}/)?.[1] ?? ''

    expect(rule).toMatch(/\sheight: 16px;/)
    expect(rule).toMatch(/min-width: 16px;/)
    expect(rule).toMatch(/font-size: 10px;/)
    expect(rule).toMatch(/font-weight: 700;/)
    expect(rule).toMatch(/box-shadow: 0 0 0 2px var\(--white\);/)
  })

  // Vuetify 배지의 left · bottom은 calc(100% - (12 + offset)px). 왼쪽 시작점은 자릿수와 상관없이 같다
  it.each([
    [12, '12'],
    [150, '99+'],
  ])(
    '안 읽음 %i건이면 「%s」를 같은 자리(위 4px · 오른쪽 2px)에서 보이고 읽기 이름은 건수 그대로다',
    async (unreadCount, text) => {
      vi.mocked(http.get).mockResolvedValue({ unreadCount })
      const router = createRouter({
        history: createMemoryHistory(),
        routes: [{ path: '/', component: { template: '<div />' } }],
      })
      await router.push('/')
      wrapper = mount(NotificationBell, { global: { plugins: [router] } })
      await flushPromises()

      const badge = wrapper.get('.v-badge__badge')
      expect(badge.text()).toBe(text)
      expect(badge.element.style.left).toBe('calc(100% - 10px)')
      expect(badge.element.style.bottom).toBe('calc(100% - 8px)')
      expect(wrapper.get('.noti-bell').attributes('aria-label')).toBe(
        `알림, 안 읽음 ${unreadCount}건`,
      )
    },
  )
})
