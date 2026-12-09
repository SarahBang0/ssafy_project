<script setup>
import { computed, onMounted, ref } from 'vue'

import { getBoard } from '@/api/plans'
import { getRecommendedBids } from '@/api/recommended'

// FR-BID-01.13 로그인 메인 「무엇을 하시겠습니까?」 할 일 카드 4개.
// 숫자는 카드마다 따로 한 번 부른다(캐시 없음). 부르는 동안·실패하면 그 카드는 기본 설명이고 다른 곳은 그대로다.
// 「새 맞춤 공고 수」·「새 댓글 수」는 API가 없어 넣지 않는다 (BID.md 프론트 정한 것 3번).
const recommendedCount = ref(null)
const board = ref(null)

async function loadRecommended() {
  try {
    const page = await getRecommendedBids({ size: 1 })
    recommendedCount.value = Number.isFinite(page?.totalCount) ? page.totalCount : null
  } catch {
    recommendedCount.value = null
  }
}

async function loadBoard() {
  try {
    const result = await getBoard()
    board.value = Array.isArray(result?.items) ? result.items : null
  } catch {
    board.value = null
  }
}

onMounted(() => {
  loadRecommended()
  loadBoard()
})

const boardText = computed(() => {
  if (!board.value) return '찜한 공고의 준비 단계'
  const done = board.value.reduce((sum, card) => sum + (card.checklistDone ?? 0), 0)
  const total = board.value.reduce((sum, card) => sum + (card.checklistTotal ?? 0), 0)
  const progress = `진행 중 ${board.value.length}건`
  return total > 0 ? `${progress} · 체크리스트 ${done}/${total}` : progress
})

const cards = computed(() => [
  {
    key: 'recommended',
    title: '맞춤 공고 보기',
    to: '/recommended',
    text:
      recommendedCount.value === null
        ? '우리 회사 조건에 맞는 공고'
        : `맞춤 공고 ${recommendedCount.value}건`,
  },
  { key: 'plans', title: '입찰 진행 보드', to: '/plans', text: boardText.value },
  { key: 'community', title: '커뮤니티 · 기관 리뷰', to: '/posts', text: '게시판 · 기관 리뷰' },
  { key: 'company', title: '우리 회사', to: '/company', text: '회사 프로필 · 맞춤 조건' },
])
</script>

<template>
  <section class="home-tasks" aria-labelledby="home-tasks-title">
    <!-- FR-BID-01.15 (디자인 시안 v2 F2): 시안에 제목 글자가 없어 읽기 프로그램에만 둔다 -->
    <h2 id="home-tasks-title" class="home-tasks__title d-sr-only">무엇을 하시겠습니까?</h2>
    <ul class="home-tasks__list">
      <li v-for="card in cards" :key="card.key">
        <router-link :to="card.to" class="home-tasks__card" :data-testid="`home-task-${card.key}`">
          <span class="home-tasks__text">
            <span class="home-tasks__name">{{ card.title }}</span>
            <span class="home-tasks__desc">{{ card.text }}</span>
          </span>
          <v-icon icon="mdi-chevron-right" size="20" aria-hidden="true" />
        </router-link>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.home-tasks__list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  max-width: 624px;
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 시안 F2 「내 할 일 요약 · 안 A」: 흰 카드 · 옅은 테두리, 첫 카드는 청록 테두리 · 옅은 청록 바탕 */
.home-tasks__card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  height: 100%;
  min-height: 72px;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
  text-decoration: none;
}

.home-tasks__list li:first-child .home-tasks__card {
  border-color: var(--accent);
  background: var(--accent-soft);
}

.home-tasks__card:hover,
.home-tasks__card:focus-visible {
  border-color: var(--accent-strong);
}

.home-tasks__text {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.home-tasks__name {
  font-size: var(--fs-card-title);
  font-weight: 700;
  overflow-wrap: anywhere;
}

.home-tasks__desc {
  color: var(--sub);
  font-size: var(--fs-meta);
  overflow-wrap: anywhere;
}

/* 360도 2열 2줄 (디자이너 검수 FR-USER-03.17). 좁으니 안쪽 여백을 줄이고 낱말 중간에서 끊지 않는다 */
@media (max-width: 599.98px) {
  .home-tasks__list {
    gap: 8px;
  }

  .home-tasks__card {
    padding: 12px;
  }

  .home-tasks__name,
  .home-tasks__desc {
    word-break: keep-all;
  }
}
</style>
