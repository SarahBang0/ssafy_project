<script setup>
// 찜 하트 버튼 (모든 화면이 같이 쓴다, 디자이너 검수 12/08 · FR-MYPAGE-01.11).
// 찜하면 빨간 바탕(--like) + 흰 하트, 안 했으면 흰 바탕 + 옅은 선 + 선 하트. 모서리 4, 네모 칸 --row-heart.
// 이름은 쓰는 쪽이 aria-label로 주거나(「찜하기」 · 「찜 해제」), srText로 화면 읽기용 글자를 넣는다.
// class · aria-label · disabled · loading · @click은 v-btn에 그대로 넘어간다.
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
    <v-icon
      :icon="watched ? 'mdi-heart' : 'mdi-heart-outline'"
      class="ui-heart__icon"
      aria-hidden="true"
    />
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
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--sub);
}

.ui-heart--on.v-btn {
  border-color: var(--like);
  background: var(--like);
  color: var(--white);
}

.ui-heart__icon {
  font-size: calc(var(--row-heart) * 0.5);
}
</style>
