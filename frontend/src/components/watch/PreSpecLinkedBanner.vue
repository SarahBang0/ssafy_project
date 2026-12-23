<script setup>
// FR-DATA-10 찜 목록 맨 위 「본공고가 올라왔습니다」 줄 (와이어프레임 C2).
// items: 찜 목록 한 쪽. 서버의 맨 앞 조건(DATA 정한 것 6번)과 같은 카드만 알린다:
// 사전규격에서 넘어옴 · 보드 「공고」 칸 · 포기·취소 아님 · 공고 마감이 있고 지나지 않음 (07 WatchItem 「맨 앞」, FR-DATA-10.5).
// 서버가 이 카드들을 1쪽 맨 앞에 두므로 첫 카드가 링크다. fromPreSpec이 true가 아니면 아무것도 없다.
// FR-MYPAGE-01.35: 2건 이상이면 오른쪽 끝 「펼치기」로 넘어온 공고를 모두 한 줄씩 보인다. 처음에는 접혀 있다.
import { computed, ref, useId } from 'vue'
import { ChevronDown, ChevronUp } from '@lucide/vue'

import DdayChip from '@/components/DdayChip.vue'
import UiChip from '@/components/ui/UiChip.vue'
import { formatDeadline } from '@/utils/dateText'

const props = defineProps({
  items: { type: Array, required: true },
  // 현재 시각 (D-day · 마감 글자)
  now: { type: Date, default: () => new Date() },
})

const open = ref(false)
const listId = useId()

const moved = computed(() =>
  props.items.filter(
    (item) =>
      item.fromPreSpec === true &&
      item.stage === 'NOTICE' &&
      !item.gaveUpAt &&
      !item.canceled &&
      !item.closed &&
      Boolean(item.closeAt) &&
      item.bid,
  ),
)
const first = computed(() => moved.value[0])

const metaLine = (item) =>
  [item.bid.demandAgencyName, formatDeadline(item.closeAt, props.now)].filter(Boolean).join(' · ')
</script>

<template>
  <div v-if="first" class="linked-banner">
    <UiChip tone="ink">NEW</UiChip>
    <!-- 첫 줄 「본공고가 올라왔습니다」, 다음 줄에 나머지 (디자이너 검수 FR-MYPAGE-01.12) -->
    <p class="linked-banner__text" role="status">
      <strong class="linked-banner__lead">본공고가 올라왔습니다</strong>
      <router-link :to="`/bids/${first.bid.bidNoticeNo}`" class="ui-link">
        「{{ first.bid.title }}」
      </router-link>
      <template v-if="moved.length > 1">외 {{ moved.length - 1 }}건</template>
      공고를 사전규격에서 입찰 공고로 옮겼습니다
    </p>
    <template v-if="moved.length > 1">
      <button
        type="button"
        class="linked-banner__toggle"
        :aria-expanded="open ? 'true' : 'false'"
        :aria-controls="listId"
        data-testid="linked-toggle"
        @click="open = !open"
      >
        <span class="linked-banner__toggle-text">{{ open ? '접기' : '펼치기' }}</span>
        <v-icon :icon="open ? ChevronUp : ChevronDown" size="20" aria-hidden="true" />
      </button>
      <ul v-show="open" :id="listId" class="linked-banner__list" data-testid="linked-list">
        <li v-for="item in moved" :key="item.watchId">
          <router-link :to="`/bids/${item.bid.bidNoticeNo}`" class="linked-banner__item">
            <span class="linked-banner__dday"
              ><DdayChip :close-at="item.closeAt" :now="now"
            /></span>
            <span class="linked-banner__body">
              <span class="linked-banner__name">{{ item.bid.title }}</span>
              <span class="linked-banner__meta ui-num">{{ metaLine(item) }}</span>
            </span>
            <span class="linked-banner__more" aria-hidden="true">상세 보기 ›</span>
          </router-link>
        </li>
      </ul>
    </template>
  </div>
</template>

<style scoped>
/* NEW 칩은 글이 몇 줄이든 상자의 세로 가운데 (FR-MYPAGE-01.30) */
.linked-banner {
  display: flex;
  /* 펼친 목록은 다음 줄 전체 폭 (FR-MYPAGE-01.35) */
  flex-wrap: wrap;
  align-items: center;
  gap: 0 10px;
  margin-bottom: 16px;
  padding: 12px 16px;
  border-radius: var(--radius-md);
  background: var(--warn-bg);
  font-size: var(--fs-small);
}

.linked-banner__lead {
  display: block;
}

.linked-banner__text {
  flex: 1 1 0;
  min-width: 0;
  overflow-wrap: anywhere;
}

.linked-banner__toggle {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  gap: 4px;
  min-width: 40px;
  height: 40px;
  padding: 0 8px;
  border-radius: var(--radius-sm);
  color: var(--ink);
  font-weight: 500;
}

.linked-banner__toggle:focus-visible,
.linked-banner__item:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: -2px;
}

.linked-banner__list {
  flex: 1 0 100%;
  min-width: 0;
  margin: 12px 0 0;
  padding: 0;
  list-style: none;
}

.linked-banner__list > li {
  border-top: 1px solid color-mix(in srgb, var(--ink) 8%, transparent);
}

.linked-banner__item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 0;
  border-radius: var(--radius-sm);
  color: var(--ink);
  text-decoration: none;
}

.linked-banner__list > li:last-child > .linked-banner__item {
  padding-bottom: 4px;
}

/* 칩 글자 수(D-5 · D-14 · D-day)와 상관없이 제목 시작 자리가 같다 */
.linked-banner__dday {
  flex: none;
  width: 56px;
}

.linked-banner__body {
  flex: 1 1 0;
  min-width: 0;
}

.linked-banner__name,
.linked-banner__meta {
  display: block;
}

.linked-banner__name {
  overflow: hidden;
  font-size: var(--fs-body);
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.linked-banner__meta {
  color: var(--sub);
  font-size: var(--fs-meta);
}

.linked-banner__more {
  flex: none;
  color: var(--accent-deep);
  font-weight: 700;
}

.linked-banner__item:hover .linked-banner__more,
.linked-banner__item:focus-visible .linked-banner__more {
  text-decoration: underline;
}

@media (max-width: 599.98px) {
  /* 화살표만 보이고 「펼치기 · 접기」는 읽기 프로그램에만 남긴다 */
  .linked-banner__toggle-text {
    position: absolute;
    overflow: hidden;
    width: 1px;
    height: 1px;
    clip-path: inset(50%);
    white-space: nowrap;
  }

  .linked-banner__item {
    align-items: flex-start;
  }

  .linked-banner__name {
    overflow-wrap: anywhere;
    white-space: normal;
  }

  .linked-banner__more {
    display: none;
  }
}
</style>
