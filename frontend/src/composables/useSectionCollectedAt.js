import { inject, watch } from 'vue'

import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

// 공고 · 입찰 관리 화면이 응답의 수집 시각(collectedAt)을 묶음 틀(SectionShell)의 기준 시각 상자로 보낸다 (FR-MYPAGE-01.11).
// getter가 null이 아닌 값을 줄 때마다 보낸다. 틀 밖(테스트 · 다른 화면)에서는 아무 일도 하지 않는다.
export function useSectionCollectedAt(getter) {
  const report = inject(SECTION_COLLECTED_KEY, null)
  if (!report) return
  watch(
    getter,
    (value) => {
      if (value) report(value)
    },
    { immediate: true },
  )
}
