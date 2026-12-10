<script setup>
import { computed } from 'vue'

import { formatDday } from '@/utils/dateText'

// FR-BID-01.13 로그인 메인 할 일 카드.
// FR-BID-01.18 (디자이너 검수 2차, 시안 377:11012): 검색창 폭 한 줄에 4칸. 숫자 + 오른쪽 위 청록 아이콘.
// FR-BID-01.21 (C1): 4칸 기본 모양이 같다(첫 칸만 청록이던 규칙을 뺐다). 마우스 올림 · 초점은 테두리 없이 연한 청록 바탕.
//   커뮤니티는 숫자 자리에 둥근 말풍선 아이콘, 오른쪽 위에 작은 화살표다.
// 숫자는 정확히 셀 수 있는 것만 보드(GET /api/plans, 포기한 카드는 서버가 뺌)로 센다:
//   마감 임박 = 마감 전 · 취소 아님이고 D-3 이내(D-day 포함), 준비 중 = 「준비」 칸, 체크리스트 = 완료/전체 합.
// 보드를 부르는 중 · 실패면 숫자 대신 화살표다. 보드는 HomeMain이 한 번 불러 넘긴다 (2구역 「찜 진행 중」과 같은 응답).
// FR-BID-01.24: 넷째 칸은 「새 댓글 n」(안 읽은 COMMENT_NEW 수, 종 배지와 같은 응답)이고 알림함으로 간다. 0도 숫자로 보인다.
//   수를 모르면(받기 전 · 실패 · 칸 없음) 예전 커뮤니티 바로가기(말풍선 아이콘 · 게시판)로 둔다.
const props = defineProps({
  // 보드 카드 목록. null이면 부르는 중이거나 실패
  board: { type: Array, default: null },
  // 안 읽은 「새 댓글」 수 (FR-BID-01.22). null이면 모름
  commentCount: { type: Number, default: null },
  now: { type: Date, default: () => new Date() },
})

const CLOSING_DAYS = 3

function isClosingSoon(card) {
  if (card.closed || card.canceled) return false
  const dday = formatDday(card.closeAt, props.now)
  if (!dday || dday === '마감') return false
  return dday === 'D-day' || Number(dday.slice(2)) <= CLOSING_DAYS
}

const counts = computed(() => {
  if (!props.board) return null
  const done = props.board.reduce((sum, card) => sum + (card.checklistDone ?? 0), 0)
  const total = props.board.reduce((sum, card) => sum + (card.checklistTotal ?? 0), 0)
  return {
    closing: String(props.board.filter(isClosingSoon).length),
    prep: String(props.board.filter((card) => card.stage === 'PREP').length),
    checklist: `${done}/${total}`,
  }
})

const cards = computed(() => [
  {
    key: 'closing',
    title: '마감 임박',
    to: '/plans',
    icon: 'mdi-clock-outline',
    value: counts.value?.closing,
  },
  {
    key: 'prep',
    title: '준비 중',
    to: '/plans',
    icon: 'mdi-file-document-outline',
    value: counts.value?.prep,
  },
  {
    key: 'checklist',
    title: '체크리스트',
    to: '/plans',
    icon: 'mdi-checkbox-marked-outline',
    value: counts.value?.checklist,
  },
  Number.isFinite(props.commentCount)
    ? {
        key: 'comments',
        title: '새 댓글',
        to: '/me/notifications',
        icon: 'mdi-chat-outline',
        value: String(props.commentCount),
      }
    : {
        key: 'community',
        title: '커뮤니티',
        to: '/posts',
        icon: 'mdi-arrow-top-right',
        chatIcon: 'mdi-chat-outline',
        value: null,
      },
])
</script>

<template>
  <section class="home-tasks" aria-labelledby="home-tasks-title">
    <!-- FR-BID-01.15 (디자인 시안 v2 F2): 시안에 제목 글자가 없어 읽기 프로그램에만 둔다 -->
    <h2 id="home-tasks-title" class="home-tasks__title d-sr-only">무엇을 하시겠습니까?</h2>
    <ul class="home-tasks__list">
      <li v-for="card in cards" :key="card.key">
        <router-link :to="card.to" class="home-tasks__card" :data-testid="`home-task-${card.key}`">
          <span v-if="card.value != null" class="home-tasks__num ui-num">{{ card.value }}</span>
          <v-icon
            v-else-if="card.chatIcon"
            :icon="card.chatIcon"
            size="32"
            class="home-tasks__chat"
            aria-hidden="true"
          />
          <v-icon
            v-else
            icon="mdi-arrow-right"
            size="28"
            class="home-tasks__go"
            aria-hidden="true"
          />
          <span class="home-tasks__name">{{ card.title }}</span>
          <v-icon :icon="card.icon" size="22" class="home-tasks__icon" aria-hidden="true" />
        </router-link>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.home-tasks__list {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  max-width: 624px;
  margin: 0;
  padding: 0;
  list-style: none;
  container-type: inline-size;
}

/* 시안 F2 「내 할 일 요약 · 안 A」: 흰 카드 · 옅은 테두리. 숫자(크게) 아래 이름, 오른쪽 위 청록 아이콘 */
.home-tasks__card {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  gap: 4px;
  height: 100%;
  min-height: 118px;
  padding: 18px 20px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
  text-decoration: none;
  transition:
    background-color 150ms ease,
    border-color 150ms ease;
}

/* 마우스 올림 · 초점: 테두리 없이 연한 청록 바탕 (테두리 색을 바탕과 같게 해 굵기는 그대로) */
.home-tasks__card:hover,
.home-tasks__card:focus-visible {
  border-color: var(--teal-50);
  background: var(--teal-50);
}

/* 키보드 초점은 바탕에 더해 청록 외곽선으로 보이게 한다 (마우스 올림은 바탕만) */
.home-tasks__card:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.home-tasks__num {
  font-size: var(--fs-band-title);
  font-weight: 700;
  line-height: 1.3;
  font-variant-numeric: tabular-nums;
}

.home-tasks__go {
  color: var(--ink);
}

.home-tasks__chat {
  color: var(--accent);
}

.home-tasks__name {
  color: var(--ink-soft);
  font-size: 16px;
  font-weight: 600;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-tasks__icon {
  position: absolute;
  top: 16px;
  right: 16px;
  color: var(--accent);
}

/* 4열인데 목록이 좁으면(960~1440px, 칸 폭 93~126px) 숫자가 아이콘과 겹치고 「체크리스트」가 끊긴다 (BUG-1223).
   목록 폭으로 재서 글자 · 여백을 줄이고 아이콘을 모서리로 붙인다 (아이콘 크기는 size 속성이 인라인이라 그대로). 1920(목록 556px)과 2열인 360은 그대로 둔다 */
@media (min-width: 600px) {
  @container (max-width: 549.98px) {
    .home-tasks__card {
      padding: 14px 12px;
    }

    .home-tasks__num {
      font-size: 24px;
    }

    .home-tasks__name {
      font-size: 14px;
    }

    .home-tasks__icon {
      top: 10px;
      right: 10px;
    }
  }
}

/* 360은 2열 2줄. 좁으니 안쪽 여백을 줄인다 */
@media (max-width: 599.98px) {
  .home-tasks__list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .home-tasks__card {
    min-height: 92px;
    padding: 14px;
  }

  .home-tasks__icon {
    top: 12px;
    right: 12px;
  }
}
</style>
