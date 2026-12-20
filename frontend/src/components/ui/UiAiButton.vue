<script setup>
import { Sparkle } from '@lucide/vue'

// 「✦ AI 분석」 버튼 (디자이너 검수, FR-BID-03.15). 공고 상세 · 사전규격 상세가 같이 쓴다.
// 청록 바탕 + 흰 글자, 마우스를 올리면 한 단계 진하게.
// 12/10 예진 결정 8 (FR-BID-03.19): 바탕 --accent-strong(흰 글자 4.1:1) → --accent-deep(5.9:1)으로 4.5:1을 넘기고,
// 마우스 올림은 --accent-deeper(7.7:1).
// 높이는 옆 「나라장터 원문」 버튼과 같은 --ctl-h-sm. 누르면 하는 일은 쓰는 쪽이 @click으로 정한다.
</script>

<template>
  <v-btn type="button" variant="flat" class="ui-ai-btn">
    <v-icon :icon="Sparkle" size="16" class="mr-1" aria-hidden="true" />
    AI 분석
  </v-btn>
</template>

<style scoped>
.ui-ai-btn.v-btn {
  flex: 0 0 auto;
  height: var(--ctl-h-sm);
  padding-inline: 16px;
  /* FR-BID-01.38 P1: AI 버튼은 베벨 대신 연한 청록 그림자만, 모서리 4 */
  border-radius: var(--radius-sm);
  background: var(--accent-deep);
  box-shadow: var(--shadow-ai);
  color: var(--white);
  font-size: var(--fs-small);
  font-weight: 700;
  letter-spacing: 0;
}

.ui-ai-btn.v-btn :deep(.v-btn__overlay) {
  display: none;
}

.ui-ai-btn.v-btn:hover,
.ui-ai-btn.v-btn:focus-visible {
  background: var(--accent-deeper);
}
</style>
