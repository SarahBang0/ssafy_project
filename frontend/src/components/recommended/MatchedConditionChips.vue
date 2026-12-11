<script setup>
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'

// FR-MATCH-02.5 맞춤 카드(공고 줄 · 사전규격 카드)의 「맞은 조건」 칩 묶음.
// conditions는 utils/matchedConditions의 결과다. 0개면 아무것도 그리지 않는다.
// 앞 3개만 칩으로 보이고, 나머지는 「외 n」 칩 하나다 (누르지 못한다. title은 숨은 이름, 읽기 프로그램에는 「외 n개: …」).
// FR-BID-01.38 P6: 키워드 · 분류 · 「외 n」 모두 연한 회색 바탕 · 진한 회색 글자 · 테두리 없음. 키워드 · 분류 칩 앞에 보이는 「#」(읽기 프로그램에는 이름만), 「외 n」에는 「#」 없음.
// 분류 칩 앞에는 숨은 글자 「분류 」가 있고 보이는 글자 · title은 이름만이다. 칩마다 최대 폭 + 한 줄 말줄임.
const SHOWN = 3

const props = defineProps({
  conditions: { type: Array, default: () => [] },
})

const shown = computed(() => props.conditions.slice(0, SHOWN))
const hidden = computed(() => props.conditions.slice(SHOWN))
const hiddenTitle = computed(() => hidden.value.map((c) => c.text).join(', '))
const hiddenRead = computed(
  () =>
    `외 ${hidden.value.length}개: ` +
    hidden.value.map((c) => (c.kind === 'category' ? `분류 ${c.text}` : c.text)).join(', '),
)
</script>

<template>
  <div v-if="conditions.length" class="matched-chips" role="list" aria-label="맞은 조건">
    <UiChip
      v-for="(c, i) in shown"
      :key="`${i}-${c.kind}-${c.text}`"
      tone="soft"
      class="matched-chips__chip"
      role="listitem"
      :title="c.text"
      :data-kind="c.kind"
    >
      <span aria-hidden="true">#</span>
      <span v-if="c.kind === 'category'" class="d-sr-only">분류 </span>
      <span class="matched-chips__text">{{ c.text }}</span>
    </UiChip>
    <UiChip
      v-if="hidden.length"
      tone="soft"
      class="matched-chips__chip matched-chips__more"
      role="listitem"
      :title="hiddenTitle"
    >
      <span aria-hidden="true">외 {{ hidden.length }}</span>
      <span class="d-sr-only">{{ hiddenRead }}</span>
    </UiChip>
  </div>
</template>

<style scoped>
.matched-chips {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  max-width: 100%;
  min-width: 0;
}

/* 줄 높이 100px(--bid-row-min)에서 정보 줄보다 높아지지 않게 칩을 낮춘다 */
.matched-chips .matched-chips__chip {
  color: var(--ink-soft);
  /* P6: 「#」과 이름을 붙여 「#AI」로 보인다 (UiChip 기본 gap 4px를 끈다) */
  gap: 0;
  max-width: 100%;
  padding-block: 0;
  line-height: 1.4;
}

.matched-chips__text {
  max-width: var(--match-chip-max);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
