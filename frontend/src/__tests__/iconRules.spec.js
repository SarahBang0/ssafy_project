import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'

import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'

import ListPagination from '@/components/ListPagination.vue'
import UiAiButton from '@/components/ui/UiAiButton.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import { QUALIFICATION_STATUS } from '@/utils/qualificationRows'

const fontCss = readFileSync(
  createRequire(import.meta.url).resolve('@mdi/font/css/materialdesignicons.css'),
  'utf8',
)

// FR-MYPAGE-01.26 (5차 검수 S9): 사이트 아이콘 통일.
// MDI의 outline 모양 하나 · 크기 24(상단바) / 20(본문) / 16(작은 표시) · 색은 본문 글자색(--ink 또는 상속),
// 선택 · 켜짐 · 현재 상태만 청록. 소스를 직접 읽어 src 전체를 한 번에 본다.
// 빼는 것: 상단바(FR-BID-01.52 담당), 시안 SVG(꺾쇠 · 재생/멈춤), 글자 아이콘(›, →, ★).
const EXCLUDED = [
  'components/layout/AppHeader.vue',
  'components/notification/NotificationBell.vue',
  'components/layout/HeaderSearch.vue',
]

const sources = import.meta.glob(['../**/*.vue', '../**/*.js', '!../**/__tests__/**'], {
  query: '?raw',
  import: 'default',
  eager: true,
})
const files = Object.entries(sources)
  .map(([path, text]) => [path.replace('../', ''), text])
  .filter(([path]) => !EXCLUDED.includes(path) && path !== '__harness.js')
const vueFiles = files.filter(([path]) => path.endsWith('.vue'))

const ALLOWED_SIZES = ['16', '20', '24']

const rule = (text, selector) => {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const match = text.match(new RegExp(`(?:^|\\n)${escaped}\\s*\\{([^}]*)\\}`))
  return match ? match[1] : null
}
const colorOf = (body) => body?.match(/(?:^|[\s;])color:\s*([^;]+);/)?.[1].trim()

const read = (suffix) => files.find(([path]) => path === suffix)[1]

describe('아이콘 규칙: 크기 (FR-MYPAGE-01.26 3번)', () => {
  it('[1] 모든 <v-icon>은 size가 16 · 20 · 24 중 하나다', () => {
    const bad = []
    for (const [path, text] of vueFiles) {
      for (const tag of text.match(/<v-icon\b[^>]*>/g) ?? []) {
        const size = tag.match(/\ssize="(\d+)"/)?.[1]
        if (!ALLOWED_SIZES.includes(size)) bad.push(`${path}: ${tag.replace(/\s+/g, ' ')}`)
      }
    }
    expect(bad).toEqual([])
  })

  it('[2] 버튼 · 칩의 icon · prepend-icon · append-icon 속성은 쓰지 않는다 (크기가 글자 크기에 딸려 가므로 <v-icon size>로 둔다)', () => {
    const bad = []
    for (const [path, text] of vueFiles) {
      const template = text.slice(0, text.indexOf('<style'))
      for (const tag of template.match(/<(?!v-icon\b)[A-Za-z][\w-]*\s[^<>]*>/g) ?? []) {
        if (
          /[\s:](icon|prepend-icon|append-icon|prepend-inner-icon|append-inner-icon)="/.test(tag)
        ) {
          bad.push(`${path}: ${tag.replace(/\s+/g, ' ').slice(0, 90)}`)
        }
      }
    }
    expect(bad).toEqual([])
  })

  it('[3] 찜 하트는 size 20이고 글자 크기 계산(--row-heart)으로 키우지 않는다', () => {
    const wrapper = mount(UiHeart, { props: { watched: false }, attrs: { 'aria-label': '찜하기' } })
    expect(wrapper.find('.v-icon').attributes('style')).toContain('font-size: 20px')
    expect(rule(read('components/ui/UiHeart.vue'), '.ui-heart__icon')).toBeNull()
  })

  it('[4] 쪽 이동 화살표 4개는 20이다', () => {
    const wrapper = mount(ListPagination, { props: { page: 2, size: 10, totalCount: 100 } })
    const arrows = wrapper.findAll('.list-pagination__arrow .v-icon')
    expect(arrows).toHaveLength(4)
    for (const arrow of arrows) expect(arrow.attributes('style')).toContain('font-size: 20px')
  })
})

describe('아이콘 규칙: 모양 (FR-MYPAGE-01.26 1 · 2번)', () => {
  const OUTLINE_OF = {
    'mdi-star-four-points': 'mdi-star-four-points-outline',
    'mdi-send': 'mdi-send-outline',
    'mdi-help': 'mdi-help-circle-outline',
    'mdi-download': 'mdi-download-outline',
  }

  it('[5] 채운 모양이 남아 있지 않다 (별 · 보내기 · 물음표 · 내려받기는 outline)', () => {
    const bad = []
    for (const [path, text] of files) {
      for (const filled of Object.keys(OUTLINE_OF)) {
        if (new RegExp(`${filled}(?![\\w-])`).test(text)) bad.push(`${path}: ${filled}`)
      }
    }
    expect(bad).toEqual([])
  })

  it('[6] 바꾼 outline 이름은 MDI 글꼴에 실제로 있다', () => {
    for (const name of Object.values(OUTLINE_OF)) {
      expect(fontCss).toContain(`.${name}::before`)
    }
  })

  it('[7] 쓰는 아이콘 이름은 모두 MDI 글꼴에 있다', () => {
    const missing = new Set()
    for (const [, text] of files) {
      for (const name of text.match(/mdi-[a-z0-9-]+/g) ?? []) {
        if (!fontCss.includes(`.${name}::before`)) missing.add(name)
      }
    }
    expect([...missing]).toEqual([])
  })

  it('[8] AI 버튼은 별 outline 16, 자격 「확인 필요」는 물음표 동그라미 outline', () => {
    const button = mount(UiAiButton)
    expect(button.find('.mdi-star-four-points-outline').attributes('style')).toContain(
      'font-size: 16px',
    )
    expect(QUALIFICATION_STATUS.UNKNOWN.icon).toBe('mdi-help-circle-outline')
  })

  // 찜 하트의 켜짐은 채운 모양을 그대로 둔다: outline 규칙의 예외 (12/17 예진 결정)
  it('[9] 하트는 켜짐만 채운 모양(mdi-heart)이고 다른 곳에서는 쓰지 않는다', () => {
    const users = files.filter(([, text]) => /mdi-heart(?![\w-])/.test(text)).map(([path]) => path)
    expect(users).toEqual(['components/ui/UiHeart.vue'])
  })
})

describe('아이콘 규칙: 색 (FR-MYPAGE-01.26 1번)', () => {
  it('[10] 선택 상태가 아닌 아이콘은 본문 글자색(--ink)이다', () => {
    expect(colorOf(rule(read('components/home/HomeTaskCards.vue'), '.home-tasks__icon'))).toBe(
      'var(--ink)',
    )
    expect(colorOf(rule(read('components/SearchBox.vue'), '.search-box__icon'))).toBe('var(--ink)')
    expect(colorOf(rule(read('components/ui/UiSelect.vue'), '.ui-select__chevron'))).toBe(
      'var(--ink)',
    )
    expect(colorOf(rule(read('components/prespec/PreSpecChecklist.vue'), '.prep__box-icon'))).toBe(
      'var(--ink)',
    )
    expect(
      colorOf(rule(read('components/prespec/PreSpecChecklist.vue'), '.prep__group-icon')),
    ).toBe('var(--ink)')
  })

  it('[11] 하트는 꺼짐 --ink, 켜짐(현재 상태)만 청록(--accent-strong)이다', () => {
    const text = read('components/ui/UiHeart.vue')
    expect(colorOf(rule(text, '.ui-heart.v-btn'))).toBe('var(--ink)')
    expect(colorOf(rule(text, '.ui-heart--on.v-btn'))).toBe('var(--accent-strong)')
  })

  it('[12] 분류 박스 아이콘은 고른 박스(현재 상태)에서만 청록이다', () => {
    const text = read('components/prespec/PreSpecChecklist.vue')
    expect(colorOf(rule(text, '.prep__box--picked .prep__box-icon'))).toBe('var(--accent-strong)')
  })
})
