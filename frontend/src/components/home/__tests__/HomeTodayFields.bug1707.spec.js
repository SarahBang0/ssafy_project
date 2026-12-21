import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { afterEach, describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import HomeTodayFields from '@/components/home/HomeTodayFields.vue'

// BUG-1707: 홈 「오늘 올라온 공고」에서 분야가 바뀔 때 오른쪽 목록 칸 높이가 분야 내용(줄 수 0~4 · 제목 줄 수)에 따라 달라져 아래 구역이 튄다.
// 고친 구조: 분야마다 .today-fields__rows를 모두 그려 같은 칸에 겹치고(칸 높이 = 가장 높은 목록), 고른 분야만 보인다.
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (homeReview15.spec.js와 같은 방식)
const read = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const rule = (css, selector) => {
  const at = css.indexOf(`${selector} {`)
  if (at < 0) throw new Error(`규칙이 없습니다: ${selector}`)
  return css.slice(at, css.indexOf('}', at))
}

const item = (n) => ({ bidNoticeNo: `R26BK${String(n).padStart(8, '0')}`, title: `공고 ${n}` })
const items = (from, count) => Array.from({ length: count }, (_, i) => item(from + i))

// 줄 수가 다른 분야 3개: 4줄 · 2줄 · 0줄(빈 분야)
const fields = () => [
  { name: 'ICT 서비스', count: 7, items: items(301, 4) },
  { name: '시설관리', count: 3, items: items(401, 2) },
  { name: '학술연구', count: 0, items: [] },
]

const EMPTY_TEXT = '이 분야에 오늘 올라온 공고가 없습니다'

let wrapper
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

async function mountFields() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { template: '<div />' } },
      { path: '/bids', component: { template: '<div />' } },
    ],
  })
  router.push('/')
  await router.isReady()
  wrapper = mount(HomeTodayFields, {
    props: { fields: fields() },
    slots: {
      rows: `<template #rows="{ items }"><h3 v-for="bid in items" :key="bid.bidNoticeNo">{{ bid.title }}</h3></template>`,
    },
    global: { plugins: [router] },
    attachTo: document.body,
  })
  await flushPromises()
  return wrapper
}

const rowsOf = (w) => w.findAll('.today-fields__rows')
const tabs = (w) => w.findAll('[data-testid="today-field"]')
const titlesOf = (rows) => rows.findAll('h3').map((h) => h.text())

describe('HomeTodayFields 분야마다 목록 칸을 모두 그려 높이를 고정한다 (BUG-1707)', () => {
  it('분야 3개를 마운트하면 목록 칸이 3개이고 첫 칸만 --on이며 나머지 둘은 inert · aria-hidden이다', async () => {
    // Given 줄 수가 4 · 2 · 0인 분야 3개
    // When 마운트하면
    const w = await mountFields()

    // Then 목록 칸이 분야 수만큼 있고, 고른(첫) 분야만 --on, 나머지는 inert + aria-hidden="true"
    const rows = rowsOf(w)
    expect(rows).toHaveLength(3)
    expect(rows.map((r) => r.classes('today-fields__rows--on'))).toEqual([true, false, false])
    expect(rows.map((r) => r.element.hasAttribute('inert'))).toEqual([false, true, true])
    expect(rows.map((r) => r.attributes('aria-hidden'))).toEqual([undefined, 'true', 'true'])
  })

  it('세 번째 분야 카드를 누르면 목록 칸은 3개 그대로이고 --on이 세 번째로 옮겨 가며, 빈 문구는 그 칸에만 있고 다른 칸은 각자 줄을 지킨다', async () => {
    // Given 분야 3개가 마운트돼 있고
    const w = await mountFields()

    // When 세 번째(0줄) 분야 카드를 누르면
    await tabs(w)[2].trigger('click')
    await flushPromises()

    // Then 목록 칸은 여전히 3개, --on · inert · aria-hidden이 세 번째 기준으로 옮겨 간다
    const rows = rowsOf(w)
    expect(rows).toHaveLength(3)
    expect(rows.map((r) => r.classes('today-fields__rows--on'))).toEqual([false, false, true])
    expect(rows.map((r) => r.element.hasAttribute('inert'))).toEqual([true, true, false])
    expect(rows.map((r) => r.attributes('aria-hidden'))).toEqual(['true', 'true', undefined])
    // 세 번째 칸에는 빈 문구, 다른 칸에는 각자 줄(4개 · 2개)이 그대로 있다
    expect(rows[2].text()).toContain(EMPTY_TEXT)
    expect(rows[0].text()).not.toContain(EMPTY_TEXT)
    expect(rows[1].text()).not.toContain(EMPTY_TEXT)
    expect(titlesOf(rows[0])).toHaveLength(4)
    expect(titlesOf(rows[1])).toHaveLength(2)
  })

  describe('CSS 규칙 (파일 글자 검사)', () => {
    const css = read('src/components/home/HomeTodayFields.vue')
    const mobileAt = css.indexOf('@media (max-width: 599.98px)')

    it('오른쪽 패널은 display: grid이고 600 이상에서 min-height가 줄 높이(--bid-row-min, 기본 124px) × 4다', () => {
      const panel = rule(css, '.today-fields__panel')
      expect(panel).toMatch(/display:\s*grid/)
      expect(panel).toMatch(/min-height:\s*calc\(var\(--bid-row-min,\s*124px\)\s*\*\s*4\)/)
    })

    it('목록 칸들은 패널 안 같은 칸(grid-area: 1 / 1)에 겹친다', () => {
      expect(rule(css, '.today-fields__rows')).toMatch(/grid-area:\s*1\s*\/\s*1/)
    })

    it('--on이 아닌 목록 칸은 visibility: hidden이다 (칸 높이는 가장 높은 목록을 따른다)', () => {
      const hiddenRule = css.match(
        /\.today-fields__rows:not\(\.today-fields__rows--on\)\s*\{[^}]*visibility:\s*hidden/,
      )
      const baseHidden = /visibility:\s*hidden/.test(rule(css, '.today-fields__rows'))
      const onVisible = /visibility:\s*visible/.test(rule(css, '.today-fields__rows--on'))
      expect(Boolean(hiddenRule) || (baseHidden && onVisible)).toBe(true)
    })

    it('600 미만(@media max-width: 599.98px)에서는 패널 min-height를 0으로 두어 4줄 하한이 없다', () => {
      expect(mobileAt).toBeGreaterThan(-1)
      const mobile = css.slice(mobileAt)
      expect(rule(mobile, '  .today-fields__panel')).toMatch(/min-height:\s*0\s*;/)
    })
  })
})
