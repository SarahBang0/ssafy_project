import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'

// BUG-1385 관심 기업 360 폭에서 셋째 탭 「관심 기관 n」이 정렬 상자에 가린다.
// FR-MYPAGE-01.34: 정렬 상자를 다음 줄로 내리는 대신, 탭 사이와 칸을 줄여 같은 줄에 둔다.
// 테스트는 CSS를 그리지 않아 화면 파일의 스타일 글자를 직접 읽는다 (styles/__tests__/deployReview.spec.js와 같은 방식).
// 실제 위치는 PR 「화면 확인」에 브라우저로 잰 값을 적는다.
const source = readFileSync(resolve(cwd(), 'src/views/FollowingView.vue'), 'utf8')
const narrow = () => {
  const at = source.indexOf('@media (max-width: 599.98px)')
  if (at < 0) throw new Error('좁은 폭(599.98px 이하) 규칙이 없습니다')
  return source.slice(at)
}

describe('관심 기업 좁은 폭 탭 (BUG-1385 · FR-MYPAGE-01.34)', () => {
  it('UiTabs sort-row로 탭과 정렬 상자를 한 줄에 두고(줄바꿈 규칙 없음) 정렬 상자 폭은 88px다', () => {
    expect(source).toMatch(/<UiTabs[^>]*\ssort-row/)
    expect(source).not.toMatch(/flex-wrap:\s*wrap/)
    expect(narrow()).toMatch(/\.follows-sort\s*\{\s*--ui-select-w:\s*88px;/)
  })
})
