<script setup>
// FR-DATA-10 찜 목록 맨 위 「본공고가 올라왔습니다」 줄 (와이어프레임 C2).
// items: 찜 목록 한 쪽. 서버의 맨 앞 조건(DATA 정한 것 6번)과 같은 카드만 알린다:
// 사전규격에서 넘어옴 · 보드 「공고」 칸 · 포기·취소 아님 · 공고 마감이 있고 지나지 않음 (07 WatchItem 「맨 앞」, FR-DATA-10.5).
// 서버가 이 카드들을 1쪽 맨 앞에 두므로 첫 카드가 링크다. fromPreSpec이 true가 아니면 아무것도 없다.
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'

const props = defineProps({
  items: { type: Array, required: true },
})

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
</script>

<template>
  <div v-if="first" class="linked-banner" role="status">
    <UiChip tone="ink">NEW</UiChip>
    <!-- 첫 줄 「본공고가 올라왔습니다」, 다음 줄에 나머지 (디자이너 검수 FR-MYPAGE-01.12) -->
    <p class="linked-banner__text">
      <strong class="linked-banner__lead">본공고가 올라왔습니다</strong>
      <router-link :to="`/bids/${first.bid.bidNoticeNo}`" class="ui-link">
        「{{ first.bid.title }}」
      </router-link>
      <template v-if="moved.length > 1">외 {{ moved.length - 1 }}건</template>
      공고를 사전규격에서 입찰 공고로 옮겼습니다
    </p>
  </div>
</template>

<style scoped>
/* NEW 칩은 글이 몇 줄이든 상자의 세로 가운데 (FR-MYPAGE-01.30) */
.linked-banner {
  display: flex;
  align-items: center;
  gap: 10px;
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
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
