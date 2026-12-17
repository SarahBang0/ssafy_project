import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// BUG-1590 홈 첫 열기: 앱 JS를 받기 전(느린 망 0.6초쯤) 화면이 흰색이고, 찰떡 poster는 앱이 뜬 뒤에야 받기 시작했다.
// 고친 뒤: index.html이 사이트 바탕색(--page-bg)을 먼저 칠하고, 홈(/)에서만 poster를 미리 받는다.
const root = cwd()
const html = readFileSync(resolve(root, 'index.html'), 'utf8')
const tokens = readFileSync(resolve(root, 'src/styles/tokens.css'), 'utf8')

const pageBg = tokens.match(/--page-bg:\s*(#[0-9a-fA-F]{3,8})/)[1].toLowerCase()

// index.html 안의 첫 그림 스크립트(poster 미리 받기)를 가짜 document · location으로 돌린다
function runPreload(pathname) {
  const script = html.match(/<script>([\s\S]*?)<\/script>/)
  expect(script, 'index.html에 인라인 스크립트가 없다').not.toBeNull()
  const links = []
  const fakeDocument = {
    createElement: () => ({}),
    head: { appendChild: (el) => links.push(el) },
  }
  new Function('document', 'location', script[1])(fakeDocument, { pathname })
  return links
}

describe('BUG-1590 index.html 첫 그림', () => {
  it('[1] 앱 JS 전에도 html 바탕이 사이트 바탕색(tokens.css --page-bg)이다', () => {
    const style = html.match(/<style>([\s\S]*?)<\/style>/)
    expect(style, 'index.html에 인라인 style이 없다').not.toBeNull()
    expect(style[1].toLowerCase()).toMatch(
      new RegExp(`html[^{]*\\{[^}]*background(-color)?:\\s*${pageBg}`),
    )
  })

  it('[2] 홈(/)에서만 찰떡 poster를 이미지로 미리 받는다', () => {
    expect(runPreload('/')).toEqual([
      { rel: 'preload', as: 'image', href: '/hero/hero-poster.jpg', fetchPriority: 'high' },
    ])
    expect(runPreload('/bids')).toEqual([])
    expect(runPreload('/recommended/pre-specs')).toEqual([])
  })
})
