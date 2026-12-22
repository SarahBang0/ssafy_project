<script setup>
import { computed, inject, nextTick, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PreSpecRow from '@/components/recommended/PreSpecRow.vue'
import RecommendedEmptyNotice from '@/components/recommended/RecommendedEmptyNotice.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { getRecommendedPreSpecs } from '@/api/recommended'
import { useRecommendedList } from '@/composables/useRecommendedList'
import { RECOMMENDED_BIDS_PAGE_SIZE } from '@/utils/listPageSize'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { parseRecommendedPreSpecQuery, toRecommendedQuery } from '@/utils/recommendedQuery'
import { RECOMMENDED_CONDITIONS_KEY } from '@/utils/recommendedConditions'
import { watchFailureMessage } from '@/utils/watchMessage'

// 맞춤 목록의 「사전규격」 탭 (FR-MATCH-01.18). 주소 쿼리 page가 유일한 출처다 (sort는 무시, 정렬 바 없음).
// 공고 탭(RecommendedBidsTab)과 같은 틀이고, 줄은 PreSpecRow(FR-MATCH-02.7 R1, 예전 PreSpecCard), 하트는 useWatchToggle('preSpec')이다.
const route = useRoute()
const router = useRouter()
// 틀(RecommendedView)이 내려 주는 맞춤 조건·새로 고침 신호. 틀 밖에서 마운트하면 null이고 지금처럼 동작한다 (01.24).
const conditionsShared = inject(RECOMMENDED_CONDITIONS_KEY, null)
const { loading, error, items, totalCount, page, size, collectedAt, load, retry } =
  useRecommendedList(getRecommendedPreSpecs)
// 수집 시각은 LNB 아래 기준 시각 상자로 보낸다 (FR-MYPAGE-01.11)
useSectionCollectedAt(() => collectedAt.value)

const SKELETON_COUNT = 4 // 공고 탭과 같은 개수

const now = ref(new Date()) // 카드의 의견 마감 계산 기준. 불러올 때마다 새로 잡는다

// 「다시 시도」를 누른 뒤 응답이 올 때까지 true (공고 탭과 같다)
const retrying = ref(false)

watch(
  [() => route.query, () => conditionsShared?.reloadToken],
  ([query]) => {
    if (route.name !== 'recommended-pre-specs') return // 다른 탭·화면으로 떠나는 중
    now.value = new Date()
    retrying.value = false
    load({ ...parseRecommendedPreSpecQuery(query), size: RECOMMENDED_BIDS_PAGE_SIZE }) // 한 쪽 8개, 입찰 탭과 같다 (FR-MATCH-02.7 R1에서 7개였다가 FR-BID-01.64 바뀜 6에서 되돌림)
  },
  { immediate: true },
)

watch(loading, (value) => {
  if (!value) retrying.value = false
})

function onRetry() {
  retrying.value = true
  retry()
}

const view = computed(() => {
  if (error.value || retrying.value) return 'error'
  if (loading.value || page.value === null) return 'loading'
  if (items.value.length > 0) return 'cards'
  return totalCount.value > 0 ? 'past-end' : 'empty'
})
const ready = computed(() => view.value !== 'error' && view.value !== 'loading')
const countText = computed(() =>
  ready.value ? `${totalCount.value.toLocaleString('ko-KR')}건` : null,
)
const showPagination = computed(
  () => view.value === 'cards' && Math.ceil(totalCount.value / size.value) >= 2,
)

// 주소에는 page만 둔다 (기본값 1은 뺀다). 주소에 남은 sort 등 다른 키는 넘기지 않는다 (정한 것 20번).
function goPage(next) {
  router.push({ name: 'recommended-pre-specs', query: toRecommendedQuery({ page: next }) })
}

// 하트 (정한 것 31번). 목록을 다시 받으면 덮어쓴 값과 문구를 비운다.
const watchToggle = useWatchToggle('preSpec')
const loginMounted = ref(false)
const loginOpen = ref(false)
async function openLogin() {
  loginMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(하트)를 기억한다
  loginOpen.value = true
}
const failures = reactive({}) // 사전규격 번호 → 실패 문구

// watchMessage.js의 「찾을 수 없는 공고입니다」는 공고용이라 사전규격은 여기서 바꾼다 (정한 것 31번)
function failureText(result) {
  if (result === 'not-found') return '찾을 수 없는 사전규격입니다'
  return watchFailureMessage(result)
}

async function onToggleWatch(preSpec) {
  const no = preSpec.preSpecNo
  delete failures[no] // 다시 누르면 문구를 지운다
  const result = await watchToggle.toggle(no, preSpec.watched)
  if (result === 'login-required') {
    await openLogin()
    return
  }
  const text = failureText(result)
  if (text) failures[no] = text
}

// 목록을 받을 때마다 올린다. 빈 목록 안내가 key로 써서 다시 받으면 판정을 새로 한다 (01.15)
const listVersion = ref(0)

watch(items, () => {
  listVersion.value += 1
  watchToggle.reset()
  for (const no of Object.keys(failures)) delete failures[no]
})
</script>

<template>
  <section data-testid="recommended-pre-specs-tab">
    <h2 class="d-sr-only">맞춤 사전규격 목록</h2>

    <p class="text-body-2 text-medium-emphasis mb-2">
      사전규격은 관심·제외 키워드와 예산만 반영합니다
    </p>

    <div v-if="countText" class="d-flex flex-wrap align-center ga-2 mb-4">
      <p class="text-body-1 font-weight-bold">{{ countText }}</p>
    </div>

    <template v-if="view === 'loading'">
      <div role="status">
        <span class="d-sr-only">사전규격을 불러오는 중입니다</span>
      </div>
      <v-row aria-hidden="true">
        <v-col v-for="n in SKELETON_COUNT" :key="n" cols="12">
          <BidCardSkeleton />
        </v-col>
      </v-row>
    </template>

    <RetryNotice
      v-else-if="view === 'error'"
      message="사전규격을 불러오지 못했습니다"
      :retrying="retrying"
      @retry="onRetry"
    />

    <div v-else-if="view === 'cards'" class="recommended-pre-specs__rows">
      <div v-for="preSpec in items" :key="preSpec.preSpecNo">
        <PreSpecRow
          :pre-spec="preSpec"
          :now="now"
          :matched-keywords="preSpec.matchedKeywords"
          :watched="watchToggle.isWatched(preSpec.preSpecNo, preSpec.watched)"
          :watch-busy="watchToggle.isPending(preSpec.preSpecNo)"
          :watch-message="failures[preSpec.preSpecNo] ?? null"
          @toggle-watch="onToggleWatch(preSpec)"
        />
      </div>
    </div>

    <div v-else-if="view === 'past-end'" class="text-center py-8">
      <p class="text-body-1 mb-4">이 쪽에는 사전규격이 없습니다</p>
      <v-btn color="grey-darken-4" @click="goPage(1)">첫 쪽으로</v-btn>
    </div>

    <RecommendedEmptyNotice
      v-else
      :key="listVersion"
      kind="preSpec"
      :conditions-status="conditionsShared?.status"
      :conditions="conditionsShared?.conditions"
    />

    <div v-if="showPagination" class="d-flex justify-center">
      <ListPagination
        :page="page"
        :size="size"
        :total-count="totalCount"
        @update:page="goPage($event)"
      />
    </div>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </section>
</template>

<style scoped>
/* 입찰 탭(RecommendedBidsTab) · 공고 검색 목록과 같은 줄 높이 100 · 위아래 여백 8, 굵은 윗선 (FR-MATCH-02.7 R1 · FR-MATCH-02.8) */
.recommended-pre-specs__rows {
  --bid-row-min: 100px;
  --bid-row-pad-y: 8px;

  border-top: 1px solid var(--line);
}
</style>
