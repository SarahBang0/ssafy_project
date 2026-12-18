<script setup>
// 찜 하트 버튼 (모든 화면이 같이 쓴다, 디자이너 검수 12/08 · FR-MYPAGE-01.11 → FR-WATCH-01.8).
// 상자 없이 하트만 보인다. 찜 안 함 = 선 하트(Lucide Heart, 본문 글자색), 찜 함 = 같은 Heart에 fill=currentColor를 준 채운 하트(청록 --accent-strong). 크기는 둘 다 20.
// 찜 함은 채운 모양을 그대로 둔다: 아이콘 선 모양 규칙(FR-MYPAGE-01.26 · 01.28)의 예외다 (12/17 예진 결정).
// v-icon은 컴포넌트 아이콘에 속성을 넘기지 못하므로, 채운 하트는 fill만 더하는 작은 함수형 래퍼로 둔다.
// 누르는 칸은 --row-heart 네모(보이지 않음). 마우스를 올리면 하트 뒤에 옅은 청록 동그라미.
// 이름은 쓰는 쪽이 aria-label로 주거나(「찜하기」 · 「찜 해제」), srText로 화면 읽기용 글자를 넣는다.
// class · aria-label · disabled · loading · @click은 v-btn에 그대로 넘어간다.
import { Heart } from '@lucide/vue'
import { h } from 'vue'

const HeartFilled = (_, { attrs }) => h(Heart, { ...attrs, fill: 'currentColor' })

defineProps({
  watched: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
  srText: { type: String, default: null },
})
</script>

<template>
  <v-btn
    type="button"
    variant="flat"
    :ripple="false"
    class="ui-heart"
    :class="{ 'ui-heart--on': watched }"
    :aria-busy="busy ? 'true' : undefined"
  >
    <v-icon :icon="watched ? HeartFilled : Heart" size="20" aria-hidden="true" />
    <span v-if="srText" class="d-sr-only">{{ srText }}</span>
  </v-btn>
</template>

<style scoped>
.ui-heart.v-btn {
  flex: 0 0 auto;
  width: var(--row-heart);
  min-width: 0;
  height: var(--row-heart);
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: transparent;
  color: var(--ink);
}

/* 켜짐(찜 함)만 청록 채움, 꺼짐은 본문 글자색 선 하트 (FR-MYPAGE-01.26) */
.ui-heart--on.v-btn {
  color: var(--accent-strong);
}

/* Vuetify 버튼의 회색 덮개 대신 옅은 청록 동그라미 */
.ui-heart.v-btn :deep(.v-btn__overlay) {
  display: none;
}

.ui-heart.v-btn:hover,
.ui-heart.v-btn:focus-visible {
  background: var(--accent-soft);
}
</style>
