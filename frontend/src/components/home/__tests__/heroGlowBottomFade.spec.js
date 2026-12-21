// BUG-1690: 홈 히어로의 보라 · 하늘 빛이 히어로 아래 끝에서 다 투명해지지 않은 채 .home-hero { overflow: hidden }에 잘려 둘째 구역과 가로 경계가 보였다.
// jsdom은 그리지 않아 원문으로 고정, 실제 경계는 크롬 캡처로 본다.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

const readFile = (path) => readFileSync(resolve(cwd(), path), 'utf8')
const styleOf = (path) => {
  const text = readFile(path)
  return text.slice(text.indexOf('<style'))
}

const VISUAL = 'src/components/home/HomeHeroVisual.vue'
const SCENE = 'src/components/home/heroScene.js'

// .home-hero::before가 바닥 240px을 줄이는 smoothstep 9정지점 곡선 (알파 · 바닥에서의 거리 px)
const CURVE = [
  [1, 240],
  [0.957, 210],
  [0.844, 180],
  [0.684, 150],
  [0.5, 120],
  [0.316, 90],
  [0.156, 60],
  [0.043, 30],
]

// 줄바꿈으로 나뉜 선택자 한 줄 규칙(들여쓰기 무관)의 본문을 모두, 나온 순서대로
const rulesIn = (css, selector) => {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const pattern = new RegExp(`(?:^|\\n)[ \\t]*${escaped}\\s*\\{([^}]*)\\}`, 'g')
  return [...css.matchAll(pattern)].map((match) => match[1])
}

// 960px 이상 미디어쿼리 블록(맨 앞 줄에서 시작해 맨 앞 줄 }로 끝나는 것)과 그 앞의 기본 구역
const splitAtWide = (css) => {
  const start = css.indexOf('@media (min-width: 960px) {')
  const end = css.indexOf('\n}', start)
  return { base: css.slice(0, start), wide: css.slice(start, end) }
}

// mask-image 값 한 줄을 정지점 [알파, 위치]들로 풀어 본다
const stopsOf = (declaration) => {
  const body = declaration.match(/linear-gradient\(\s*to bottom,([^;]*)\)\s*;/)?.[1]
  if (!body) return null
  const stops = [
    ...body.matchAll(/(#000|rgb\(0 0 0 \/ ([\d.]+)\)|transparent)\s+calc\(100% - (\d+)px\)/g),
  ]
  return stops.map(([, color, alpha, px]) => [color === '#000' ? 1 : Number(alpha), Number(px)])
}

describe('BUG-1690 히어로 빛 바닥 페이드 (CSS, 3D가 안 뜨는 화면)', () => {
  const css = styleOf(VISUAL)
  const { base, wide } = splitAtWide(css)

  it('[1] 960px 이상 .hero-visual__glow에 mask-image와 -webkit-mask-image가 둘 다 있다', () => {
    const glow = rulesIn(wide, '.hero-visual__glow').join('\n')
    expect(glow).toMatch(/(?<!-webkit-)mask-image:\s*linear-gradient\(\s*to bottom,/)
    expect(glow).toMatch(/-webkit-mask-image:\s*linear-gradient\(\s*to bottom,/)
  })

  it('[2] 마스크 곡선은 .home-hero::before와 같은 smoothstep 9정지점이다 (#000 → … → transparent 100%)', () => {
    const glow = rulesIn(wide, '.hero-visual__glow').join('\n')
    const declarations = glow.match(/(?:-webkit-)?mask-image:[^;]*;/g) ?? []
    expect(declarations).toHaveLength(2)
    for (const declaration of declarations) {
      const stops = stopsOf(declaration)
      expect(stops).not.toBeNull()
      expect(stops.map(([, px]) => px)).toEqual(CURVE.map(([, px]) => px))
      stops.forEach(([alpha], i) => expect(alpha).toBeCloseTo(CURVE[i][0], 3))
      expect(declaration).toMatch(/#000 calc\(100% - 240px\)/)
      expect(declaration).toMatch(/transparent 100%\s*\)\s*;/)
    }
  })

  it('[3] 960px 미만(기본) .hero-visual__glow 규칙에는 mask가 없다', () => {
    const glows = rulesIn(base, '.hero-visual__glow')
    expect(glows.length).toBeGreaterThan(0)
    for (const glow of glows) expect(glow).not.toMatch(/mask/)
  })

  it('[4] 3D 캔버스(.hero-visual__stage) 어떤 규칙에도 mask가 없다', () => {
    const stageRules = [
      ...css.matchAll(
        /(?:^|\n)[ \t]*(\.[^{\n]*\.hero-visual__stage[^{\n]*|\.hero-visual__stage[^{\n]*)\{([^}]*)\}/g,
      ),
    ]
    expect(stageRules.length).toBeGreaterThan(0)
    for (const [, , body] of stageRules) expect(body).not.toMatch(/mask/)
  })
})

describe('BUG-1690 히어로 빛 바닥 페이드 (3D 셰이더, 960px 이상)', () => {
  const source = readFile(SCENE)
  const start = source.indexOf('const GLOW_FRAGMENT = `')
  const glowShader = source.slice(start, source.indexOf('`', start + 24))

  it('[5] GLOW_FRAGMENT가 바닥 240px smoothstep 페이드를 구하고 최종 색에 곱한다', () => {
    expect(start).toBeGreaterThan(-1)
    // 바닥 240px 구간: smoothstep(uView.y - 240.0, uView.y, p.y)
    expect(glowShader).toMatch(
      /smoothstep\(\s*uView\.y\s*-\s*240\.0\s*,\s*uView\.y\s*,\s*p\.y\s*\)/,
    )
    // 그 값(1.0 - …)이 변수에 담겨 gl_FragColor 식에 들어가거나, gl_FragColor 식에 바로 들어간다
    const direct = /gl_FragColor\s*=[^;]*1\.0\s*-\s*smoothstep\(\s*uView\.y\s*-\s*240\.0/
    const viaVariable = glowShader.match(
      /float\s+(\w+)\s*=\s*1\.0\s*-\s*smoothstep\(\s*uView\.y\s*-\s*240\.0[^;]*;/,
    )
    const multiplied = viaVariable
      ? new RegExp(`gl_FragColor\\s*=[^;]*\\b${viaVariable[1]}\\b`).test(glowShader)
      : false
    expect(direct.test(glowShader) || multiplied).toBe(true)
  })
})
