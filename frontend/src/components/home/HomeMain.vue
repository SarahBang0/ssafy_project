<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import HomeAiBox from '@/components/home/HomeAiBox.vue'
import HomeTaskCards from '@/components/home/HomeTaskCards.vue'
import SearchBox from '@/components/SearchBox.vue'
import PageBody from '@/components/ui/PageBody.vue'
import { useAuthStore } from '@/stores/auth'

// FR-BID-01.12 로그인 메인(F2) 첫 화면: 인사 · 제목 · 공고명 검색.
// PC는 왼쪽(인사·검색·할 일)과 오른쪽(AI 상자) 두 칸, 360px은 위아래로 쌓는다.
// 숫자 API가 없어 피그마 제목의 「오늘 맞춤 공고 n건」은 숫자 없는 문장으로 둔다 (BID.md 프론트 정한 것 3번).
const router = useRouter()
const auth = useAuthStore()

const greeting = computed(() => {
  const member = auth.member ?? {}
  const name = member.name ? `${member.name} 님` : ''
  return [name, member.companyName].filter(Boolean).join(', ')
})

// 비면 /bids, 아니면 /bids?keyword=<검색어> (SearchBox가 앞뒤 공백을 지워 준다)
function onSearch(text) {
  router.push(text ? { path: '/bids', query: { keyword: text } } : { path: '/bids' })
}
</script>

<template>
  <PageBody>
    <section class="home-main" aria-labelledby="home-main-title" data-testid="home-main">
      <div class="home-main__left">
        <p v-if="greeting" class="home-main__greeting" data-testid="home-main-greeting">
          {{ greeting }}
        </p>
        <h1 id="home-main-title" class="home-main__title">
          오늘도 우리 회사에 맞는 공고를 찾아 드리겠습니다
        </h1>
        <SearchBox class="home-main__search" placeholder="공고명으로 검색" @search="onSearch" />
        <HomeTaskCards />
      </div>
      <div class="home-main__right">
        <HomeAiBox />
      </div>
    </section>
  </PageBody>
</template>

<style scoped>
.home-main {
  display: grid;
  gap: 32px;
  min-width: 0;
}

.home-main__left,
.home-main__right {
  min-width: 0;
}

.home-main__greeting {
  margin: 0 0 8px;
  color: var(--sub);
  font-size: 14px;
  overflow-wrap: anywhere;
}

.home-main__title {
  margin: 0 0 20px;
  color: var(--ink);
  font-size: 28px;
  font-weight: 700;
  line-height: 1.35;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-main__search {
  margin-bottom: 28px;
}

@media (min-width: 960px) {
  .home-main {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    align-items: start;
  }
}

@media (max-width: 599.98px) {
  .home-main__title {
    font-size: 22px;
  }
}
</style>
