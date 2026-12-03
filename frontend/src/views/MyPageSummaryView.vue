<script setup>
import { computed } from 'vue'

import { getBoard } from '@/api/plans'
import { getConditions } from '@/api/companies'
import { getWatches } from '@/api/watches'
import SummaryConditionsLine from '@/components/mypage/SummaryConditionsLine.vue'
import SummaryPlanProgress from '@/components/mypage/SummaryPlanProgress.vue'
import SummaryWatchList from '@/components/mypage/SummaryWatchList.vue'
import { useSummaryRequest } from '@/composables/useSummaryRequest'
import { formatCollectedAt } from '@/utils/dateText'

// 입찰 관리 요약 (FR-MYPAGE-01.1 틀, FR-MYPAGE-01.2 ①~③). 들어오면 보드·찜 목록·맞춤 조건을 병렬로 한 번씩 부른다.
// 구역마다 로딩·실패를 따로 가진다. 조건 응답(conditions.data)은 화면이 갖고 있어 FR-MYPAGE-01.3의 두 박스가 같이 쓴다.
const board = useSummaryRequest(() => getBoard())
const watches = useSummaryRequest(() => getWatches({ sort: 'closeAt', size: 20 }))
const conditions = useSummaryRequest(() => getConditions())

board.load()
watches.load()
conditions.load()

const now = new Date() // 카드의 마감 계산 기준. 화면을 열 때 한 번 만들고 다시 시도해도 그대로다 (정한 것 12번)

// 「○시 기준」: 보드 → 찜 목록 순서로 처음 null이 아닌 collectedAt (정한 것 14번, FR-MYPAGE-01.3이 마감 박스 응답을 세 번째로 더한다)
function firstCollectedAt(...responses) {
  for (const response of responses) {
    const value = response?.collectedAt
    if (value !== null && value !== undefined) return value
  }
  return null
}

const collectedText = computed(() =>
  formatCollectedAt(firstCollectedAt(board.data.value, watches.data.value)),
)
</script>

<template>
  <v-container class="py-8">
    <div class="d-flex align-center flex-wrap ga-2 mb-6">
      <h1 class="text-h5 font-weight-bold">입찰 관리</h1>
      <v-chip v-if="collectedText" data-testid="collected-at" size="small" variant="outlined">
        {{ collectedText }}
      </v-chip>
    </div>

    <SummaryPlanProgress
      :status="board.phase.value"
      :data="board.data.value"
      :retrying="board.retrying.value"
      @retry="board.retry"
    />
    <SummaryWatchList
      :status="watches.phase.value"
      :data="watches.data.value"
      :now="now"
      :retrying="watches.retrying.value"
      @retry="watches.retry"
    />
    <SummaryConditionsLine
      :status="conditions.phase.value"
      :conditions="conditions.data.value"
      :retrying="conditions.retrying.value"
      @retry="conditions.retry"
    />
  </v-container>
</template>
