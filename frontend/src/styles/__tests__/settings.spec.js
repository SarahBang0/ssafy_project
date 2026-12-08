import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// #978 v-container 최대 폭은 1280 이상에서 1012px(안쪽 여백 16 포함, 내용 980)라 좌우 150이 헤더와 맞는다.
// 테스트는 CSS를 그리지 않아(스타일 파일이 빈 글이 된다) 설정 파일 글자를 직접 읽어 확인한다.
const settings = readFileSync(resolve(cwd(), 'src/styles/settings.scss'), 'utf8')

describe('Vuetify SASS 설정 (settings.scss)', () => {
  it.each(['lg', 'xl', 'xxl'])('$container-max-widths %s는 1012px다', (bp) => {
    expect(settings).toMatch(/\$container-max-widths:\s*\(/)
    expect(settings).toMatch(new RegExp(`'${bp}':\\s*1012px`))
  })
})
