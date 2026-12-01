<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import SearchBox from '@/components/SearchBox.vue'
import { useAuthStore } from '@/stores/auth'
import { formatCollectedAt } from '@/utils/dateText'

// FR-BID-01.9 홈 첫 영역: 알약(기준 시각·오늘 건수) · 제목 · 설명 · 검색창 · 맞춤 공고 링크.
const props = defineProps({
  // 기준 시각(ISO 8601). null이면 알약에서 기준 부분만 뺀다.
  collectedAt: { type: String, default: null },
  // 오늘 올라온 공고 건수. 없으면(불러오기 전·실패) 알약이 없다.
  todayCount: { type: Number, default: null },
})

const router = useRouter()
const auth = useAuthStore()

const pillText = computed(() => {
  if (props.todayCount === null || props.todayCount === undefined) return null
  const parts = [formatCollectedAt(props.collectedAt), `오늘 올라온 공고 ${props.todayCount}건`]
  return parts.filter(Boolean).join(' · ')
})

// 비면 /bids, 아니면 /bids?keyword=<검색어> (BID.md FR-BID-01 정한 것 25번)
function onSearch(text) {
  router.push(text ? { path: '/bids', query: { keyword: text } } : { path: '/bids' })
}
</script>

<template>
  <section class="bg-grey-lighten-4 py-10 py-md-16">
    <v-container class="text-center">
      <v-chip v-if="pillText" class="bg-white mb-4" variant="outlined" size="small">
        {{ pillText }}
      </v-chip>

      <h1 class="text-h4 text-md-h3 font-weight-bold mb-3">오늘 올라온 공공입찰 공고를 한눈에</h1>

      <p class="text-body-1 text-medium-emphasis mb-8">
        나라장터 공고를 모아 보여 드려요.<template v-if="!auth.isLoggedIn">
          로그인하면 우리 회사 조건에 맞는 공고만 골라 드려요.</template
        >
      </p>

      <v-row justify="center" class="mb-4">
        <v-col cols="12" md="8" lg="7">
          <SearchBox @search="onSearch" />
        </v-col>
      </v-row>

      <v-btn to="/recommended" variant="outlined" rounded="pill" class="bg-white">
        {{ auth.isLoggedIn ? '맞춤 공고 보기 →' : '로그인하고 맞춤 공고 보기 →' }}
      </v-btn>
    </v-container>
  </section>
</template>
