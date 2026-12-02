<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import BidCardSkeleton from '@/components/BidCardSkeleton.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import WatchCard from '@/components/watch/WatchCard.vue'
import { useWatchList } from '@/composables/useWatchList'
import { formatCollectedAt } from '@/utils/dateText'

// 찜 목록 화면 (FR-WATCH-03.5 제목, FR-WATCH-03.7 목록). 주소(route.query.page)가 유일한 출처다.
// 쪽이 바뀌면 useWatchList.load로 다시 부르고, 쪽 이동은 router.push로 주소만 바꾼다.
// 카드의 찜 해제·메모 저장 연결은 FR-WATCH-03.8이 한다.
const route = useRoute()
const router = useRouter()
const { loading, error, items, totalCount, page, size, collectedAt, load, retry } = useWatchList()

const SKELETON_COUNT = 4 // 검색 결과(SearchResultList)와 같은 개수

// 주소의 쪽. 1 이상의 정수가 아니면 1쪽으로 보되 주소는 고쳐 쓰지 않는다.
const currentPage = computed(() => {
  const raw = route.query.page
  if (typeof raw !== 'string' || !/^\d+$/.test(raw)) return 1
  const parsed = Number(raw)
  return parsed >= 1 ? parsed : 1
})

const now = ref(new Date()) // 카드의 마감 계산 기준. 불러올 때마다 새로 잡는다

watch(
  currentPage,
  (target) => {
    if (route.name !== 'watches') return // 다른 화면으로 떠나는 중
    now.value = new Date()
    load(target)
  },
  { immediate: true },
)

const ready = computed(() => !loading.value && !error.value && page.value !== null)
const isEmpty = computed(() => ready.value && totalCount.value === 0)
const showPagination = computed(
  () => ready.value && items.value.length > 0 && totalCount.value > size.value,
)
const collectedText = computed(() => formatCollectedAt(collectedAt.value))

// 쪽 초과(빈 목록인데 건수가 있음)이면 마지막 쪽으로 맞춘다. 기록을 쌓지 않는다(replace).
watch(ready, (value) => {
  if (!value || route.name !== 'watches') return
  if (items.value.length > 0 || !(totalCount.value > 0)) return
  router.replace({ name: 'watches', query: { page: Math.ceil(totalCount.value / size.value) } })
})

function goPage(next) {
  router.push({ name: 'watches', query: { page: next } })
}
</script>

<template>
  <v-container class="py-8">
    <h1 class="text-h5 font-weight-bold mb-2">내 찜</h1>

    <p v-if="ready" class="mb-4">
      <span class="text-body-1">마감 가까운 순 · {{ totalCount.toLocaleString('ko-KR') }}건</span>
      <span v-if="collectedText" class="text-caption text-medium-emphasis ml-2">
        {{ collectedText }}
      </span>
    </p>

    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <template v-if="loading">
      <div role="status">
        <span class="d-sr-only">찜 목록을 불러오는 중이에요</span>
      </div>
      <v-row aria-hidden="true">
        <v-col v-for="n in SKELETON_COUNT" :key="n" cols="12">
          <BidCardSkeleton />
        </v-col>
      </v-row>
    </template>

    <RetryNotice v-else-if="error" message="찜 목록을 불러오지 못했어요" @retry="retry" />

    <div v-else-if="isEmpty" class="text-center py-8">
      <p class="text-body-1 mb-4">아직 찜한 공고가 없어요</p>
      <v-btn color="grey-darken-4" to="/bids">공고 검색으로</v-btn>
    </div>

    <template v-else-if="ready">
      <v-row>
        <v-col v-for="item in items" :key="item.watchId" cols="12">
          <WatchCard :item="item" :now="now" />
        </v-col>
      </v-row>
      <div class="d-flex justify-center">
        <ListPagination
          v-if="showPagination"
          :page="page"
          :size="size"
          :total-count="totalCount"
          @update:page="goPage"
        />
      </div>
    </template>
  </v-container>
</template>
