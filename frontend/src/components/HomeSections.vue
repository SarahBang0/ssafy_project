<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'

import BidCard from '@/components/BidCard.vue'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import SectionHeading from '@/components/SectionHeading.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { formatCollectedAt } from '@/utils/dateText'
import { watchFailureMessage } from '@/utils/watchMessage'

// FR-BID-01.10 홈 두 구역: 마감 임박(3장씩 넘기기)·오늘 올라온 공고. API 연결·조립은 01.11.
// 하트(toggle-watch)는 FR-WATCH-01.7: 이 컴포넌트가 두 구역 카드의 찜 상태·로그인 안내·실패 문구를 함께 가진다.
const props = defineProps({
  // 07 홈 응답 data. 불러오기 전·실패면 null.
  data: { type: Object, default: null },
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 다시 부르는 중인가. true면 「다시 시도」 버튼이 모두 막힌다.
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry'])

const MAX_CARDS = 6 // 구역마다 최대 6장 (BID.md 정한 것 8번)
const PAGE_SIZE = 3 // 마감 임박은 3장씩 넘긴다 (정한 것 28번)
const CLOSING_SKELETON_COUNT = 3
const TODAY_SKELETON_COUNT = 6

// 자료가 없는 ready는 로딩처럼 보인다.
const view = computed(() => {
  if (props.status === 'error') return 'error'
  return props.status === 'ready' && props.data ? 'ready' : 'loading'
})

const closingItems = computed(() => (props.data?.closingSoon?.items ?? []).slice(0, MAX_CARDS))
const todayItems = computed(() => (props.data?.today?.items ?? []).slice(0, MAX_CARDS))
// FR-BID-05 「변경됨」 배지: 두 구역 카드를 합쳐 한 번 묻는다
const changedBids = useChangedBids(() => [...closingItems.value, ...todayItems.value])

const closingSubtitle = computed(() => {
  const base = '마감이 가까운 공고부터 보여 드려요'
  const collected = view.value === 'ready' ? formatCollectedAt(props.data.collectedAt) : null
  return collected ? `${base} · ${collected}` : base
})

const todayTitle = computed(() =>
  view.value === 'ready'
    ? `오늘 올라온 공고 · ${props.data.today.totalCount}건`
    : '오늘 올라온 공고',
)

// 하트. 같은 공고가 두 구역에 있으면 찜 상태는 같이 바뀌지만 실패 문구는 누른 구역의 카드에만 둔다.
const watchToggle = useWatchToggle('bid')
// 로그인 안내 창은 처음 필요할 때 그린다. v-dialog는 그려져 있는 동안 라우터 이동을 한 틱 늦추기 때문이다.
const loginMounted = ref(false)
const loginOpen = ref(false)
async function openLogin() {
  loginMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(하트)를 기억한다
  loginOpen.value = true
}
// 공고번호 → { section, text } (공고마다 하나)
const failures = reactive({})

async function onToggleWatch(bid, section) {
  const no = bid.bidNoticeNo
  delete failures[no] // 다시 누르면 문구를 지운다
  const result = await watchToggle.toggle(no, bid.watched)
  if (result === 'login-required') {
    await openLogin()
    return
  }
  const text = watchFailureMessage(result)
  if (text) failures[no] = { section, text }
}

const failureOf = (bid, section) =>
  failures[bid.bidNoticeNo]?.section === section ? failures[bid.bidNoticeNo].text : null

// 넘기기 (0부터). 데이터가 바뀌면 첫 쪽으로 돌아가고, 서버 값이 새로 왔으니 하트·문구도 비운다.
const page = ref(0)
watch(
  () => props.data,
  () => {
    page.value = 0
    watchToggle.reset()
    for (const no of Object.keys(failures)) delete failures[no]
  },
)

const pageCount = computed(() => Math.ceil(closingItems.value.length / PAGE_SIZE))
const hasPager = computed(() => closingItems.value.length > PAGE_SIZE)
const pageItems = computed(() =>
  closingItems.value.slice(page.value * PAGE_SIZE, (page.value + 1) * PAGE_SIZE),
)
const pad = (n) => String(n).padStart(2, '0')
const pageText = computed(() => `${pad(page.value + 1)} / ${pad(pageCount.value)}`)
const progress = computed(() => ((page.value + 1) / pageCount.value) * 100)
</script>

<template>
  <div class="home-sections">
    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <div v-if="view === 'loading'" role="status">
      <span class="d-sr-only">공고를 불러오는 중이에요</span>
    </div>

    <section class="home-sections__closing bg-white py-12">
      <v-container>
        <SectionHeading title="마감 임박 · D-3 이내" :subtitle="closingSubtitle" />

        <v-row v-if="view === 'loading'" aria-hidden="true">
          <v-col v-for="n in CLOSING_SKELETON_COUNT" :key="n" cols="12" md="4">
            <BidCardSkeleton />
          </v-col>
        </v-row>

        <!-- 알림(role="alert")은 첫 구역만. 두 구역이 함께 실패해도 읽기 프로그램은 한 번만 읽는다 -->
        <RetryNotice v-else-if="view === 'error'" :retrying="retrying" @retry="emit('retry')" />

        <p
          v-else-if="closingItems.length === 0"
          class="home-sections__empty text-body-1 text-medium-emphasis text-center py-8"
        >
          3일 안에 마감되는 공고가 없어요
        </p>

        <template v-else>
          <v-row justify="center">
            <v-col v-for="bid in pageItems" :key="bid.bidNoticeNo" cols="12" md="4">
              <BidCard
                :bid="bid"
                :changed="changedBids.has(bid.bidNoticeNo)"
                :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
                :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
                :watch-message="failureOf(bid, 'closing')"
                @toggle-watch="onToggleWatch(bid, 'closing')"
              />
            </v-col>
          </v-row>

          <div
            v-if="hasPager"
            class="home-sections__pager d-flex align-center justify-center ga-3 mt-4"
          >
            <v-btn
              icon="mdi-chevron-left"
              aria-label="이전 공고"
              variant="outlined"
              density="comfortable"
              :disabled="page === 0"
              @click="page -= 1"
            />
            <v-btn
              icon="mdi-chevron-right"
              aria-label="다음 공고"
              variant="flat"
              color="grey-darken-4"
              density="comfortable"
              :disabled="page === pageCount - 1"
              @click="page += 1"
            />
            <span class="home-sections__page text-body-2 text-no-wrap">{{ pageText }}</span>
            <!-- 막대 폭은 이 시트가 고정한다 (v-progress-linear는 자기 폭이 100%라 max-width가 먹지 않는다) -->
            <v-sheet width="80" color="transparent" class="flex-shrink-0">
              <v-progress-linear
                class="home-sections__progress"
                aria-hidden="true"
                :model-value="progress"
                color="grey-darken-4"
                bg-color="grey-lighten-2"
                bg-opacity="1"
                rounded
              />
            </v-sheet>
          </div>
        </template>
      </v-container>
    </section>

    <section class="home-sections__today bg-grey-lighten-4 py-12">
      <v-container>
        <SectionHeading :title="todayTitle" subtitle="오늘 나라장터에 올라온 용역 공고예요" />

        <v-row v-if="view === 'loading'" aria-hidden="true">
          <v-col v-for="n in TODAY_SKELETON_COUNT" :key="n" cols="12" md="4">
            <BidCardSkeleton />
          </v-col>
        </v-row>

        <RetryNotice
          v-else-if="view === 'error'"
          :retrying="retrying"
          :announce="false"
          @retry="emit('retry')"
        />

        <p
          v-else-if="todayItems.length === 0"
          class="home-sections__empty text-body-1 text-medium-emphasis text-center py-8"
        >
          오늘 올라온 공고가 아직 없어요
        </p>

        <v-row v-else>
          <v-col v-for="bid in todayItems" :key="bid.bidNoticeNo" cols="12" md="4">
            <BidCard
              :bid="bid"
              :changed="changedBids.has(bid.bidNoticeNo)"
              :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
              :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
              :watch-message="failureOf(bid, 'today')"
              @toggle-watch="onToggleWatch(bid, 'today')"
            />
          </v-col>
        </v-row>

        <div class="text-center mt-6">
          <v-btn to="/bids" variant="outlined" rounded="pill" color="grey-darken-4">
            전체 공고 보기 →
          </v-btn>
        </div>
      </v-container>
    </section>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </div>
</template>

<style scoped>
.home-sections {
  min-width: 0;
}
</style>
