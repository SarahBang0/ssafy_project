import { readFileSync } from 'node:fs'

import { mount } from '@vue/test-utils'
import { CircleQuestionMark } from '@lucide/vue'
import * as lucide from '@lucide/vue'
import { describe, expect, it } from 'vitest'
import { h } from 'vue'
import { VIcon } from 'vuetify/components'
import { aliases as mdiAliases } from 'vuetify/iconsets/mdi'

import ListPagination from '@/components/ListPagination.vue'
import UiAiButton from '@/components/ui/UiAiButton.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import { lucideAliases } from '@/plugins/lucideAliases'
import vuetify from '@/plugins/vuetify'
import { QUALIFICATION_STATUS } from '@/utils/qualificationRows'

// FR-MYPAGE-01.26 (5차 검수 S9) · FR-MYPAGE-01.28 (D-113): 사이트 아이콘 통일.
// Lucide(선 2px, 기본값) 하나 · 크기 24(상단바) / 20(본문) / 16(작은 표시) · 색은 본문 글자색(--ink 또는 상속),
// 선택 · 켜짐 · 현재 상태만 청록. 소스를 직접 읽어 src 전체를 한 번에 본다.
// 01.26의 MDI 이름 · 글꼴 검사([5]~[9])를 01.28(D-113)에서 Lucide 기준으로 바꿨다. [1]~[4], [10]~[12]는 그대로다.
// 크기 검사에서만 빼는 것: 상단바 세 파일(FR-BID-01.52 담당). 시안 SVG(꺾쇠 · 재생/멈춤)와 글자 아이콘(›, →, ★)은 <v-icon>이 아니라 검사 대상이 아니다.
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
const allFiles = Object.entries(sources)
  .map(([path, text]) => [path.replace('../', ''), text])
  .filter(([path]) => path !== '__harness.js')
const files = allFiles.filter(([path]) => !EXCLUDED.includes(path))
const vueFiles = files.filter(([path]) => path.endsWith('.vue'))

const ALLOWED_SIZES = ['16', '20', '24']

const rule = (text, selector) => {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const match = text.match(new RegExp(`(?:^|\\n)${escaped}\\s*\\{([^}]*)\\}`))
  return match ? match[1] : null
}
const colorOf = (body) => body?.match(/(?:^|[\s;])color:\s*([^;]+);/)?.[1].trim()

const read = (suffix) => files.find(([path]) => path === suffix)[1]

describe('아이콘 규칙: 크기 (FR-MYPAGE-01.26 3번 · 01.28)', () => {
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

describe('아이콘 규칙: 모양 · 세트 (FR-MYPAGE-01.28 · D-113)', () => {
  // 기존 01.26 [5]~[9](MDI 이름 · 글꼴 검사)를 Lucide 기준으로 바꿨다.
  const LUCIDE_IMPORT = /import\s+([^'"]*?)\s+from\s+['"]@lucide\/vue['"]/g
  const lucideImports = () =>
    allFiles.flatMap(([path, text]) =>
      [...text.matchAll(LUCIDE_IMPORT)].map((match) => ({ path, clause: match[1].trim() })),
    )
  const namesOf = (clause) =>
    clause
      .replace(/^\{|\}$/g, '')
      .split(',')
      .map((part) => part.trim().split(/\s+as\s+/)[0])
      .filter(Boolean)
  const iconBox = (wrapper, selector) => wrapper.find(selector).element.closest('.v-icon')

  it('[5] src 어디에도 mdi- 아이콘 이름 · @mdi/font 가져오기가 없고, package.json에서도 빠졌다', () => {
    const bad = []
    for (const [path, text] of allFiles) {
      if (/mdi-[a-z0-9]/.test(text)) bad.push(`${path}: mdi- 이름`)
      if (/['"]@mdi\/font/.test(text)) bad.push(`${path}: @mdi/font import`)
    }
    expect(bad).toEqual([])
    const pkg = JSON.parse(readFileSync('package.json', 'utf8'))
    expect({ ...pkg.dependencies, ...pkg.devDependencies }).not.toHaveProperty('@mdi/font')
  })

  it('[6] src가 @lucide/vue에서 가져오는 이름은 모두 패키지의 실제 아이콘(함수)이고, 이름 하나씩만 가져온다', () => {
    const imports = lucideImports()
    expect(imports.length).toBeGreaterThan(20)
    const bad = []
    for (const { path, clause } of imports) {
      // import * as · 기본 import(import X from, import X, { })는 쓰는 것만 번들에 넣는다는 규칙에 어긋난다
      if (!clause.startsWith('{')) bad.push(`${path}: ${clause}`)
      else {
        for (const name of namesOf(clause)) {
          if (typeof lucide[name] !== 'function') bad.push(`${path}: ${name}은 Lucide에 없다`)
        }
      }
    }
    expect(bad).toEqual([])
  })

  it('[7] Vuetify 기본 mdi 별칭 키가 모두 lucideAliases에 있고 값은 Lucide 컴포넌트이며, 실제 플러그인 별칭으로 그려진다', () => {
    const missing = Object.keys(mdiAliases).filter(
      (key) => typeof lucideAliases[key] !== 'function',
    )
    expect(missing).toEqual([])
    const notWired = Object.keys(lucideAliases).filter(
      (key) => vuetify.icons.aliases[key] !== lucideAliases[key],
    )
    expect(notWired).toEqual([])

    const wrapper = mount({ render: () => h(VIcon, { icon: '$dropdown' }) })
    expect(wrapper.find('.v-icon > svg.lucide.lucide-chevron-down').exists()).toBe(true)
    expect(wrapper.find('.v-icon').classes()).not.toContain('mdi')
  })

  it('[8] AI 버튼 별은 Sparkle 16, 자격 「확인 필요」 아이콘은 CircleQuestionMark 컴포넌트다', () => {
    const button = mount(UiAiButton)
    expect(iconBox(button, 'svg.lucide-sparkle').getAttribute('style')).toContain('font-size: 16px')
    expect(QUALIFICATION_STATUS.UNKNOWN.icon).toBe(CircleQuestionMark)
  })

  // 찜 하트의 켜짐은 같은 하트에 fill=currentColor를 준 채운 모양: 선 모양 규칙의 예외 (12/17 예진 결정)
  it('[9] 하트는 꺼짐 fill=none · 켜짐 fill=currentColor 둘 다 20px이고, Heart는 UiHeart.vue만 가져온다', async () => {
    const wrapper = mount(UiHeart, { props: { watched: false }, attrs: { 'aria-label': '찜하기' } })
    expect(wrapper.find('svg.lucide-heart').attributes('fill')).toBe('none')
    expect(iconBox(wrapper, 'svg.lucide-heart').getAttribute('style')).toContain('font-size: 20px')

    await wrapper.setProps({ watched: true })
    expect(wrapper.find('svg.lucide-heart').attributes('fill')).toBe('currentColor')
    expect(iconBox(wrapper, 'svg.lucide-heart').getAttribute('style')).toContain('font-size: 20px')

    const users = lucideImports()
      .filter(({ clause }) => namesOf(clause).includes('Heart'))
      .map(({ path }) => path)
    expect(users).toEqual(['components/ui/UiHeart.vue'])
  })

  it('[13] v-icon 안 Lucide svg는 상자(1em)를 꽉 채우고, 글자 기준선을 가진다 (전역 규칙 한 곳)', () => {
    const css = readFileSync('src/styles/vuetify-theme.css', 'utf8')
    const body = rule(css, '.v-icon > svg.lucide')
    expect(body).toMatch(/width:\s*100%/)
    expect(body).toMatch(/height:\s*100%/)
    // svg에는 글자 기준선이 없어 아이콘으로 시작하는 줄이 높아진다: 폭 0 글자로 기준선을 둔다
    const baseline = rule(css, '.v-icon:has(> svg.lucide)::before')
    expect(baseline).toMatch(/content:\s*'\\200b'/)
    expect(baseline).toMatch(/width:\s*0/)
  })

  it('[14] Lucide 선 굵기는 기본 2 그대로다 (stroke-width · strokeWidth · absoluteStrokeWidth를 넘기지 않는다)', () => {
    const bad = []
    for (const [path, text] of allFiles) {
      if (/\b(strokeWidth|absoluteStrokeWidth)\b|absolute-stroke-width/.test(text)) bad.push(path)
      const lucideNames = lucideImports()
        .filter((entry) => entry.path === path)
        .flatMap(({ clause }) => namesOf(clause))
      const tags = [...(text.match(/<v-icon\b[^>]*>/g) ?? [])]
      for (const name of lucideNames) {
        tags.push(...(text.match(new RegExp(`<${name}\\b[^>]*>`, 'g')) ?? []))
      }
      for (const tag of tags) {
        if (/stroke-width/i.test(tag)) bad.push(`${path}: ${tag.replace(/\s+/g, ' ')}`)
      }
      if (/\.lucide[^{}]*\{[^}]*stroke-width/.test(text)) bad.push(`${path}: .lucide 규칙`)
    }
    expect(bad).toEqual([])
  })
})

describe('아이콘 규칙: 색 (FR-MYPAGE-01.26 1번 · 01.28)', () => {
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
