<script setup>
import { computed, inject, nextTick, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import BidRow from '@/components/BidRow.vue'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import RecommendedEmptyNotice from '@/components/recommended/RecommendedEmptyNotice.vue'
import RecommendedSortBar from '@/components/recommended/RecommendedSortBar.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { getRecommendedBids } from '@/api/recommended'
import { useRecommendedList } from '@/composables/useRecommendedList'
import { RECOMMENDED_BIDS_PAGE_SIZE } from '@/utils/listPageSize'
import { useChangedBids } from '@/composables/useChangedBids'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { parseRecommendedQuery, toRecommendedQuery } from '@/utils/recommendedQuery'
import { RECOMMENDED_CONDITIONS_KEY } from '@/utils/recommendedConditions'
import { watchFailureMessage } from '@/utils/watchMessage'

// 맞춤 목록의 「공고」 탭 (FR-MATCH-01.14). 주소 쿼리(sort·page)가 유일한 출처다.
// 쿼리가 바뀌거나(뒤로·앞으로 포함) 틀의 reloadToken이 오르면(저장했는데 이미 1쪽) useRecommendedList.load로 다시 부르고, 정렬·쪽 이동은 router.push로 주소만 바꾼다.
// FR-MATCH-01.26: 결과는 굵은 윗선 + 줄 목록(BidRow). 1.5차(FR-MATCH-02.6)에서 「n개 일치」는 제목 위 줄로, 탭 건수는 지움, 한 쪽 7줄(→ FR-BID-01.64 바뀜 6: 「n개 일치」를 빼고 8줄).
// 하트는 FR-MATCH-01.16 (검색 결과 목록 SearchResultList와 같은 방식), 빈 목록 안내는 01.15 (RecommendedEmptyNotice).
const route = useRoute()
const router = useRouter()
// 틀(RecommendedView)이 내려 주는 맞춤 조건·새로 고침 신호. 틀 밖에서 마운트하면 null이고 지금처럼 동작한다 (01.24).
const conditionsShared = inject(RECOMMENDED_CONDITIONS_KEY, null)
const { loading, error, items, totalCount, page, size, collectedAt, load, retry } =
  useRecommendedList(getRecommendedBids)
// 수집 시각은 LNB 아래 기준 시각 상자로 보낸다 (FR-MYPAGE-01.11)
useSectionCollectedAt(() => collectedAt.value)

const SKELETON_COUNT = 4 // 검색 결과(SearchResultList)와 같은 개수

// 보정한 { sort, page }. 주소는 고쳐 쓰지 않는다.
const condition = computed(() => parseRecommendedQuery(route.query))

const now = ref(new Date()) // 카드의 마감 계산 기준. 불러올 때마다 새로 잡는다

// 「다시 시도」를 누른 뒤 응답이 올 때까지 true. 이 동안 오류 안내를 두고 버튼을 막는다 (BidSearchView와 같다).
const retrying = ref(false)

watch(
  [() => route.query, () => conditionsShared?.reloadToken],
  ([query]) => {
    if (route.name !== 'recommended') return // 다른 탭·화면으로 떠나는 중
    now.value = new Date()
    retrying.value = false
    load({ ...parseRecommendedQuery(query), size: RECOMMENDED_BIDS_PAGE_SIZE }) // 한 쪽 8개 (FR-MATCH-02.6 M2에서 7개였다가 FR-BID-01.64 바뀜 6에서 되돌림)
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
const showPagination = computed(
  () => view.value === 'cards' && Math.ceil(totalCount.value / size.value) >= 2,
)

function go(changes) {
  router.push({
    name: 'recommended',
    query: toRecommendedQuery({ ...condition.value, ...changes }),
  })
}

// 정렬을 바꾸면 쪽은 1 (주소에서 빠진다)
function onSort(sort) {
  go({ sort, page: 1 })
}

// 하트 (FR-MATCH-01.16). items가 새로 오면(정렬·쪽이 바뀌어 다시 불러옴) 서버 값이 진실이라 덮어쓴 값과 문구를 비운다.
const watchToggle = useWatchToggle('bid')
// FR-BID-05 「변경됨」 배지
const changedBids = useChangedBids(() => items.value)
// 로그인 안내 창은 처음 필요할 때 그린다. v-dialog는 그려져 있는 동안 라우터 이동을 한 틱 늦추기 때문이다.
const loginMounted = ref(false)
const loginOpen = ref(false)
async function openLogin() {
  loginMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(하트)를 기억한다
  loginOpen.value = true
}
const failures = reactive({}) // 공고번호 → 실패 문구

async function onToggleWatch(bid) {
  const no = bid.bidNoticeNo
  delete failures[no] // 다시 누르면 문구를 지운다
  const result = await watchToggle.toggle(no, bid.watched)
  if (result === 'login-required') {
    await openLogin()
    return
  }
  const text = watchFailureMessage(result)
  if (text) failures[no] = text
}

// 목록을 받을 때마다 올린다. 빈 목록 안내가 이 값을 key로 써서, 다시 받으면 내 조건 판정을 새로 한다 (01.15).
const listVersion = ref(0)

watch(items, () => {
  listVersion.value += 1
  watchToggle.reset()
  for (const no of Object.keys(failures)) delete failures[no]
})
</script>

<template>
  <section data-testid="recommended-bids-tab">
    <h2 class="d-sr-only">맞춤 공고 목록</h2>

    <RecommendedSortBar
      class="mb-4"
      :sort="condition.sort"
      :total-count="ready ? totalCount : null"
      @update:sort="onSort"
    />

    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <template v-if="view === 'loading'">
      <div role="status">
        <span class="d-sr-only">공고를 불러오는 중입니다</span>
      </div>
      <v-row aria-hidden="true">
        <v-col v-for="n in SKELETON_COUNT" :key="n" cols="12">
          <BidCardSkeleton />
        </v-col>
      </v-row>
    </template>

    <RetryNotice v-else-if="view === 'error'" :retrying="retrying" @retry="onRetry" />

    <div v-else-if="view === 'cards'" class="recommended-bids__rows">
      <div v-for="bid in items" :key="bid.bidNoticeNo">
        <BidRow
          :bid="bid"
          :now="now"
          :matched-keywords="bid.matchedKeywords"
          :matched-category="bid.matchedCategory"
          :changed="changedBids.has(bid.bidNoticeNo)"
          :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
          :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
          :watch-message="failures[bid.bidNoticeNo] ?? null"
          @toggle-watch="onToggleWatch(bid)"
        />
      </div>
    </div>

    <!-- 쪽 초과: 자동으로 옮기지 않고 버튼을 눌러야 첫 쪽으로 간다 (sort는 남긴다) -->
    <div v-else-if="view === 'past-end'" class="text-center py-8">
      <p class="text-body-1 mb-4">이 쪽에는 공고가 없습니다</p>
      <v-btn color="grey-darken-4" @click="go({ page: 1 })">첫 쪽으로</v-btn>
    </div>

    <!-- 빈 목록: 내 조건으로 「조건 없음」과 「맞는 공고 없음」을 가른다 (01.15) -->
    <RecommendedEmptyNotice
      v-else
      :key="listVersion"
      kind="bid"
      :conditions-status="conditionsShared?.status"
      :conditions="conditionsShared?.conditions"
    />

    <div v-if="showPagination" class="d-flex justify-center mt-4">
      <ListPagination
        :page="page"
        :size="size"
        :total-count="totalCount"
        @update:page="go({ page: $event })"
      />
    </div>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </section>
</template>

<style scoped>
.recommended-bids__rows {
  /* 줄 높이 · 위아래 여백은 공고 검색 목록(SearchResultList)과 같다: 100 · 8 (FR-MATCH-02.8, 예전 88 · 5는 「n개 일치」 · 제목 · 기관 줄이 위아래로 붙어 보였다) */
  --bid-row-min: 100px;
  --bid-row-pad-y: 8px;

  /* BidRow가 줄 폭을 보고 좁은 모양으로 바뀌게 한다 (BUG-1716) */
  container-type: inline-size;
  border-top: 1px solid var(--line);
}
</style>
