<script setup>
// FR-MYPAGE-01.21 Z4-4: 입찰 현황 두 상자(곧 나올 사전규격 · 마감이 가까운 맞춤 공고)의 「… 보기 ›」 링크 한 부품.
// 상자(.summary-box)는 세로 flex라 줄 수와 상관없이 상자 맨 아래 · 오른쪽 끝에 선다.
defineProps({
  to: { type: [String, Object], required: true },
})
</script>

<template>
  <v-btn variant="text" size="small" class="summary-more-link font-weight-bold" :to="to">
    <slot />
  </v-btn>
</template>

<style scoped>
.summary-more-link {
  align-self: flex-end;
  margin-top: auto;
}
</style>
