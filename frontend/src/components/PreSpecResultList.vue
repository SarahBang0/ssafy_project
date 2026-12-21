<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import PreSpecRow from '@/components/recommended/PreSpecRow.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { watchFailureMessage } from '@/utils/watchMessage'

// FR-BID-02.37 사전규격 탭 목록: 줄 · 로딩 · 빈 · 오류. 주소·API·라우터는 모른다 (연결은 BidSearchView).
// SearchResultList(공고)와 같은 상태 규칙에 사전규격 문구를 쓴다. 하트(toggle-watch)는 FR-BID-02.38: 이 컴포넌트가 줄들의 찜 상태·로그인 안내·실패 문구를 가진다 (맞춤 사전규격 탭과 같다).
const props = defineProps({
  // 07 「사전규격 검색」 items 배열. 불러오기 전·실패면 null.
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
  // 현재 시각. 안 주면 줄을 그리는 때의 시각.
  now: { type: Date, default: () => new Date() },
  // 패널에 (분류·협상을 뺀) 조건이 있는가. 0건일 때만 「필터 초기화」 버튼이 보인다.
  hasFilter: { type: Boolean, default: false },
})

const emit = defineEmits(['retry', 'reset-filter', 'first-page'])

const SKELETON_COUNT = 4 // 공고 목록과 같은 개수

const view = computed(() => {
  if (props.status === 'error') return 'error'
  if (props.status !== 'ready' || !props.items) return 'loading'
  if (props.items.length > 0) return 'rows'
  return props.totalCount > 0 ? 'past-end' : 'empty'
})

// 하트. items가 새로 오면(쪽·조건·로그인 상태가 바뀌어 다시 불러옴) 서버 값이 진실이라 덮어쓴 값과 문구를 비운다.
const watchToggle = useWatchToggle('preSpec')
// 로그인 안내 창은 처음 필요할 때 그린다. v-dialog는 그려져 있는 동안 라우터 이동을 한 틱 늦추기 때문이다.
const loginMounted = ref(false)
const loginOpen = ref(false)
async function openLogin() {
  loginMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 포커스(하트)를 기억한다
  loginOpen.value = true
}
const failures = reactive({}) // 사전규격 번호 → 실패 문구

// watchMessage.js의 「찾을 수 없는 공고입니다」는 공고용이라 사전규격은 여기서 바꾼다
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

watch(
  () => props.items,
  () => {
    watchToggle.reset()
    for (const no of Object.keys(failures)) delete failures[no]
  },
)
</script>

<template>
  <div class="pre-spec-result-list">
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
      @retry="emit('retry')"
    />

    <div v-else-if="view === 'rows'" class="pre-spec-result-list__rows">
      <div v-for="preSpec in items" :key="preSpec.preSpecNo">
        <PreSpecRow
          :pre-spec="preSpec"
          :now="now"
          :watched="watchToggle.isWatched(preSpec.preSpecNo, preSpec.watched)"
          :watch-busy="watchToggle.isPending(preSpec.preSpecNo)"
          :watch-message="failures[preSpec.preSpecNo] ?? null"
          @toggle-watch="onToggleWatch(preSpec)"
        />
      </div>
    </div>

    <div v-else-if="view === 'past-end'" class="text-center py-8">
      <p class="text-body-1 mb-4">이 쪽에는 사전규격이 없습니다</p>
      <v-btn color="grey-darken-4" @click="emit('first-page')">첫 쪽으로</v-btn>
    </div>

    <div v-else class="text-center py-8">
      <p class="text-body-1" :class="hasFilter ? 'mb-4' : undefined">
        조건에 맞는 사전규격이 없습니다
      </p>
      <v-btn v-if="hasFilter" color="grey-darken-4" @click="emit('reset-filter')">
        필터 초기화
      </v-btn>
    </div>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </div>
</template>

<style scoped>
.pre-spec-result-list {
  /* 공고 검색 목록과 같은 줄 높이 100 · 위아래 여백 8 (FR-BID-02.25) */
  --bid-row-min: 100px;
  --bid-row-pad-y: 8px;

  min-width: 0;
}

.pre-spec-result-list__rows {
  /* PreSpecRow(BidRow와 같은 칸 배치) 위 굵은 윗선 */
  border-top: 1px solid var(--line);
}
</style>
