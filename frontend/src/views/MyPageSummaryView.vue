<script setup>
import { computed } from 'vue'

import { useAuthStore } from '@/stores/auth'

import { getBoard } from '@/api/plans'
import { getConditions } from '@/api/companies'
import { getRecentBids } from '@/api/recentBids'
import { getRecommendedBids, getRecommendedPreSpecs } from '@/api/recommended'
import { getWatches } from '@/api/watches'
import ConditionsBar from '@/components/conditions/ConditionsBar.vue'
import SummaryDeadlineBox from '@/components/mypage/SummaryDeadlineBox.vue'
import SummaryPlanProgress from '@/components/mypage/SummaryPlanProgress.vue'
import SummaryPreSpecBox from '@/components/mypage/SummaryPreSpecBox.vue'
import SummaryRecentBids from '@/components/mypage/SummaryRecentBids.vue'
import SummaryWatchList from '@/components/mypage/SummaryWatchList.vue'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { useSummaryRequest } from '@/composables/useSummaryRequest'
import { companyMenuNames, isPersonalMenu } from '@/utils/memberMenu'
import { isEmptyConditions } from '@/utils/recommendedQuery'

// 입찰 관리 요약 (FR-MYPAGE-01.1 틀, FR-MYPAGE-01.2 ①②, FR-MYPAGE-01.3 ④, FR-MATCH-01.25 맞춤 조건 줄). 들어오면 보드·찜 목록·맞춤 조건·사전규격 박스·마감 박스를 병렬로 한 번씩 부른다.
// FR-MYPAGE-01.8 (확정 시안 C1): 제목 「입찰 현황」, 회사 이름 한 줄, 순서는 진행 → 두 박스 → 찜한 공고. 맞춤 조건 줄(01.25 동작)은 제목 아래 그대로 둔다.
// FR-BID-08.4: 맨 아래 「최근 본 공고」도 같이 한 번 부른다.
// 구역마다 로딩·실패를 따로 가진다. 조건 응답(conditions.data)은 화면이 갖고 있어 맞춤 조건 줄과 ④의 두 박스(빈 문구)가 같이 쓴다.
const board = useSummaryRequest(() => getBoard())
const watches = useSummaryRequest(() => getWatches({ sort: 'closeAt', size: 20 }))
const conditions = useSummaryRequest(() => getConditions())
const preSpecs = useSummaryRequest(() => getRecommendedPreSpecs({ page: 1, size: 3 }))
const deadlines = useSummaryRequest(() => getRecommendedBids({ sort: 'closeAt', page: 1, size: 3 }))
const recentBids = useSummaryRequest(() => getRecentBids())

board.load()
watches.load()
conditions.load()
preSpecs.load()
deadlines.load()
recentBids.load()

const auth = useAuthStore()
const companyName = computed(() => auth.member?.companyName ?? null)
// FR-MYPAGE-01.23 (배포 검수 12/10 R8): 개인 회원은 회사명 자리에 「{이름} 님」을 넣어 「김예진 님이 찜한 공고의 진행 상황입니다」.
// 기업 회원은 그대로다. 회원 종류를 받기 전(pending)에는 기업 문장으로 자리만 잡고 가린다 (07.11 · 07.17 방식).
const personal = computed(() => isPersonalMenu(auth))
const greetingPending = computed(() => companyMenuNames(auth).pending)
const personName = computed(() => auth.member?.name ?? null)

const now = new Date() // 카드의 마감 계산 기준. 화면을 열 때 한 번 만들고 다시 시도해도 그대로다 (정한 것 12번)

// 「○시 기준」: 보드 → 찜 목록 → 마감 박스 순서로 처음 null이 아닌 collectedAt (정한 것 14번)
function firstCollectedAt(...responses) {
  for (const response of responses) {
    const value = response?.collectedAt
    if (value !== null && value !== undefined) return value
  }
  return null
}

// LNB 아래 기준 시각 상자로 보낸다 (제목 옆 뱃지는 없앰, FR-MYPAGE-01.11)
useSectionCollectedAt(() =>
  firstCollectedAt(board.data.value, watches.data.value, deadlines.data.value),
)

// 두 박스의 빈 문구를 가르는 조건 상태 (정한 것 22번): 아직 안 옴 · 실패 · 비었음 · 있음
const conditionsState = computed(() => {
  if (conditions.phase.value === 'error') return 'failed'
  if (conditions.phase.value !== 'ready' || conditions.data.value === null) return 'pending'
  return isEmptyConditions(conditions.data.value) ? 'empty' : 'has'
})

// 맞춤 조건 줄에서 저장하면 보낸 6키가 새 조건이다 (다시 부르지 않는다, 정한 것 43번). 그다음 두 박스만 다시 부른다 (정한 것 50번).
// 보드·찜 목록은 다시 부르지 않는다. 저장 중 화면을 떠나면 이 화면이 사라져 saved가 오지 않는다.
function onSaved(payload) {
  conditions.data.value = payload
  preSpecs.reload()
  deadlines.reload()
}
</script>

<template>
  <div class="summary">
    <div class="d-flex align-center flex-wrap ga-2">
      <h1 class="summary__title">입찰 현황</h1>
    </div>
    <p v-if="personal && personName" class="summary__desc mt-1">
      <span class="summary__company">{{ personName }} 님</span>이 찜한 공고의 진행 상황입니다
    </p>
    <p
      v-else-if="!personal && companyName"
      class="summary__desc mt-1"
      :class="{ 'summary__desc--pending': greetingPending }"
    >
      <span class="summary__company">{{ companyName }}</span
      >에서 찜한 공고의 진행 상황입니다
    </p>

    <ConditionsBar
      data-testid="summary-conditions"
      class="mt-6 mb-8"
      heading="always"
      boxed
      :status="conditions.phase.value"
      :conditions="conditions.data.value"
      :retrying="conditions.retrying.value"
      @retry="conditions.retry"
      @saved="onSaved"
    />

    <SummaryPlanProgress
      :status="board.phase.value"
      :data="board.data.value"
      :retrying="board.retrying.value"
      @retry="board.retry"
    />
    <v-row class="mb-6">
      <v-col cols="12" md="6">
        <SummaryPreSpecBox
          :status="preSpecs.phase.value"
          :data="preSpecs.data.value"
          :conditions-state="conditionsState"
          :now="now"
          :retrying="preSpecs.retrying.value"
          @retry="preSpecs.retry"
        />
      </v-col>
      <v-col cols="12" md="6">
        <SummaryDeadlineBox
          :status="deadlines.phase.value"
          :data="deadlines.data.value"
          :conditions-state="conditionsState"
          :now="now"
          :retrying="deadlines.retrying.value"
          @retry="deadlines.retry"
        />
      </v-col>
    </v-row>
    <SummaryWatchList
      :status="watches.phase.value"
      :data="watches.data.value"
      :board="board.data.value"
      :now="now"
      :retrying="watches.retrying.value"
      @retry="watches.retry"
    />
    <SummaryRecentBids
      :status="recentBids.phase.value"
      :data="recentBids.data.value"
      :now="now"
      :retrying="recentBids.retrying.value"
      @retry="recentBids.retry"
    />
  </div>
</template>

<style scoped>
.summary__title {
  font-size: 1.375rem;
  font-weight: 700;
  color: var(--ink);
}

/* FR-MYPAGE-01.21 Z4-2: 문장 전체 2px 크게(13 → 15px) · Bold, 이름만 청록 */
.summary__desc {
  font-size: 0.9375rem;
  font-weight: 700;
  color: var(--sub);
}

.summary__company {
  color: var(--accent-deep);
}

/* FR-MYPAGE-01.23: 회원 종류를 받기 전에는 자리만 잡고 글자를 가린다 (기업 문장이 보였다가 개인 문장으로 바뀌지 않게) */
.summary__desc--pending {
  visibility: hidden;
}
</style>
