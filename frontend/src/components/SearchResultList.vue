<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'

import BidRow from '@/components/BidRow.vue'
import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { useChangedBids } from '@/composables/useChangedBids'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { watchFailureMessage } from '@/utils/watchMessage'

// FR-BID-02.14 검색 결과 목록: 공통 카드·로딩·빈·오류. 주소·API·라우터는 모른다 (연결은 02.17).
// 하트(toggle-watch)는 FR-WATCH-01.7: 이 컴포넌트가 카드들의 찜 상태·로그인 안내·실패 문구를 가진다.
const props = defineProps({
  // 07 BidSummary 배열. 불러오기 전·실패면 null.
  items: { type: Array, default: null },
  // 조건에 맞는 전체 건수. 빈 쪽이 0건인지 쪽 초과인지 가른다.
  totalCount: { type: Number, default: null },
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'ready'].includes(value),
  },
  // 다시 부르는 중인가. true면 「다시 시도」 버튼이 막힌다.
  retrying: { type: Boolean, default: false },
  // 현재 시각. 안 주면 카드를 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // 검색 패널에 조건이 있는가. 0건일 때만 「필터 초기화」 버튼이 보인다.
  hasFilter: { type: Boolean, default: false },
})

const emit = defineEmits(['retry', 'reset-filter', 'first-page'])

const SKELETON_COUNT = 4 // 와이어프레임 02 한 화면 카드 수

// FR-BID-05 「변경됨」 배지
const changedBids = useChangedBids(() => props.items)

// 자료가 없는 ready는 로딩처럼 보인다 (홈 HomeSections와 같다).
const view = computed(() => {
  if (props.status === 'error') return 'error'
  if (props.status !== 'ready' || !props.items) return 'loading'
  if (props.items.length > 0) return 'cards'
  return props.totalCount > 0 ? 'past-end' : 'empty'
})

// 하트. items가 새로 오면(쪽·조건·로그인 상태가 바뀌어 다시 불러옴) 서버 값이 진실이라 덮어쓴 값과 문구를 비운다.
const watchToggle = useWatchToggle('bid')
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

watch(
  () => props.items,
  () => {
    watchToggle.reset()
    for (const no of Object.keys(failures)) delete failures[no]
  },
)
</script>

<template>
  <div class="search-result-list">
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

    <RetryNotice v-else-if="view === 'error'" :retrying="retrying" @retry="emit('retry')" />

    <!-- 굵은 윗선 + 줄 목록 (확정 시안 B1, FR-BID-02.22) -->
    <div v-else-if="view === 'cards'" class="search-result-list__rows">
      <div v-for="bid in items" :key="bid.bidNoticeNo">
        <BidRow
          :bid="bid"
          :now="now"
          :changed="changedBids.has(bid.bidNoticeNo)"
          :watched="watchToggle.isWatched(bid.bidNoticeNo, bid.watched)"
          :watch-busy="watchToggle.isPending(bid.bidNoticeNo)"
          :watch-message="failures[bid.bidNoticeNo] ?? null"
          @toggle-watch="onToggleWatch(bid)"
        />
      </div>
    </div>

    <!-- 쪽 초과: 자동으로 옮기지 않고 버튼을 눌러야 첫 쪽으로 간다 -->
    <div v-else-if="view === 'past-end'" class="text-center py-8">
      <p class="text-body-1 mb-4">이 쪽에는 공고가 없습니다</p>
      <v-btn color="grey-darken-4" @click="emit('first-page')">첫 쪽으로</v-btn>
    </div>

    <div v-else class="text-center py-8">
      <p class="text-body-1" :class="hasFilter ? 'mb-4' : undefined">조건에 맞는 공고가 없습니다</p>
      <v-btn v-if="hasFilter" color="grey-darken-4" @click="emit('reset-filter')">
        필터 초기화
      </v-btn>
    </div>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </div>
</template>

<style scoped>
.search-result-list {
  /* 한 쪽 8줄 + 쪽 넘김이 1920×1080 한 화면에 들어가게 줄 높이 124 → 100 (FR-BID-02.25) */
  --bid-row-min: 100px;
  --bid-row-pad-y: 8px;

  min-width: 0;
}

.search-result-list__rows {
  /* BidRow가 줄 폭을 보고 좁은 모양으로 바뀌게 한다 (BUG-1716) */
  container-type: inline-size;
  border-top: 1px solid var(--line);
}
</style>
