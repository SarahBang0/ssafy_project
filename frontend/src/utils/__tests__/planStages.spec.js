import { describe, expect, it } from 'vitest'

import { PLAN_STAGES } from '../planStages.js'

// 13번: 5칸 값·이름을 한 곳에 둔다 (순서가 보드 칸 순서)
describe('PLAN_STAGES', () => {
  it('[13] 사전규격·공고·준비·투찰·결과 순서로 값과 이름이 있다', () => {
    expect(PLAN_STAGES).toEqual([
      { value: 'PRE_SPEC', title: '사전규격' },
      { value: 'NOTICE', title: '공고' },
      { value: 'PREP', title: '준비' },
      { value: 'BID', title: '투찰' },
      { value: 'RESULT', title: '결과' },
    ])
  })
})
