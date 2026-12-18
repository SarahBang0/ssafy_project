import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import SideNav from '@/components/layout/SideNav.vue'
import source from '@/components/layout/SideNav.vue?raw'

// FR-BID-01.40 P3: 왼쪽 메뉴는 접기 없이 늘 펼치고, 지금 항목은 청록 Bold + 왼쪽 막대(회색 바탕 없음)
function mountNav(groups) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:p(.*)*', component: { render: () => null } }],
  })
  return mount(SideNav, { props: { title: '커뮤니티', groups }, global: { plugins: [router] } })
}

describe('SideNav (FR-BID-01.40)', () => {
  it('[1] 하위 메뉴가 있는 묶음도 화살표 없이 하위 항목을 늘 보인다(고르지 않은 묶음 포함)', () => {
    const wrapper = mountNav([
      { key: 'review', title: '기관 리뷰', to: '/posts?tab=reviews', selected: true },
      {
        key: 'board',
        title: '게시판',
        to: '/posts',
        selected: false,
        items: [
          { key: 'all', label: '전체', to: '/posts', active: false },
          { key: 'free', label: '자유', to: '/posts?category=FREE', active: false },
        ],
      },
    ])
    expect(wrapper.find('nav [class*="lucide-chevron"]').exists()).toBe(false)
    expect(wrapper.findAll('.side-nav__item').map((a) => a.text())).toEqual(['전체', '자유'])
    // 하위 줄 높이 40 · 글자 14(--fs-small)
    expect(source).toMatch(
      /\.side-nav__item \{[^}]*min-height: 40px[^}]*font-size: var\(--fs-small\)/,
    )
  })

  it('[3] 지금 항목: 하위 항목이면 그 항목만 aria-current와 지금 클래스, 묶음 이름은 굵게만', () => {
    const wrapper = mountNav([
      {
        key: 'board',
        title: '게시판',
        to: '/posts',
        selected: true,
        items: [
          { key: 'all', label: '전체', to: '/posts', active: false },
          { key: 'free', label: '자유', to: '/posts?category=FREE', active: true },
        ],
      },
      { key: 'review', title: '기관 리뷰', to: '/posts?tab=reviews', selected: false },
    ])
    const [all, free] = wrapper.findAll('.side-nav__item')
    expect(free.attributes('aria-current')).toBe('true')
    expect(free.classes()).toContain('side-nav__item--active')
    expect(all.attributes('aria-current')).toBeUndefined()
    expect(all.classes()).not.toContain('side-nav__item--active')
    const title = wrapper.find('.side-nav__group--selected .side-nav__group-title')
    expect(title.attributes('aria-current')).toBeUndefined()
    expect(title.classes()).not.toContain('side-nav__group-title--current')
  })

  it('[3] 하위 메뉴가 없는 묶음이 지금 항목이면 묶음 이름에 aria-current="page"와 지금 클래스', () => {
    const wrapper = mountNav([
      { key: 'plans', title: '입찰 진행 보드', to: '/plans', selected: true },
      { key: 'watches', title: '찜한 공고', to: '/me/watches', selected: false },
    ])
    const [plans, watches] = wrapper.findAll('.side-nav__group-title')
    expect(plans.attributes('aria-current')).toBe('page')
    expect(plans.classes()).toContain('side-nav__group-title--current')
    expect(watches.classes()).not.toContain('side-nav__group-title--current')
  })

  it('[2·3] 마우스 올림은 --teal-50, 지금 항목은 --accent-deep 막대 3px이고 회색 바탕(--bg)은 없다', () => {
    expect(source).toMatch(/:hover[^{]*\{\s*background: var\(--teal-50\)/)
    expect(source).toMatch(
      /border-left-color: var\(--accent-deep\);\s*color: var\(--accent-deep\);\s*font-weight: 700/,
    )
    expect(source).not.toMatch(/background: var\(--bg\)/)
  })
})
