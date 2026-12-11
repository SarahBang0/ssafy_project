import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// BUG-1385 관심 기업 360 폭에서 셋째 탭 「관심 기관 n」이 정렬 상자에 가린다.
// 테스트는 CSS를 그리지 않아 화면 파일의 스타일 글자를 직접 읽는다 (styles/__tests__/deployReview.spec.js와 같은 방식).
// 실제 위치는 PR 「화면 확인」에 브라우저로 잰 값을 적는다.
const source = readFileSync(resolve(cwd(), 'src/views/FollowingView.vue'), 'utf8')
const narrow = () => {
  const at = source.indexOf('@media (max-width: 599.98px)')
  if (at < 0) throw new Error('좁은 폭(599.98px 이하) 규칙이 없습니다')
  return source.slice(at)
}

describe('관심 기업 좁은 폭 탭 (BUG-1385)', () => {
  it('600 미만에서는 탭 줄을 꽉 채우고 정렬 상자를 다음 줄 오른쪽으로 내린다', () => {
    const css = narrow()
    expect(css).toMatch(/:deep\(\.ui-tabs\)\s*\{[^}]*flex-wrap:\s*wrap/)
    expect(css).toMatch(/:deep\(\.ui-tabs__list\)\s*\{[^}]*flex-basis:\s*100%/)
    expect(css).toMatch(/:deep\(\.ui-select\)\s*\{[^}]*margin-left:\s*auto/)
  })
})
