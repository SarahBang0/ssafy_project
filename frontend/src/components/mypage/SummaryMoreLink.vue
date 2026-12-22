<script setup>
// FR-MYPAGE-01.21 Z4-4: 입찰 현황 두 상자(곧 나올 사전규격 · 마감이 가까운 맞춤 공고)의 「… 보기 →」 링크 한 부품.
// FR-BID-01.64 6번: 안은 UiMoreLink(다른 「… →」 링크와 같은 밑줄 · 호버 움직임)다. 글자에는 「→」를 쓰지 않는다(UiMoreLink가 붙인다).
// 상자(.summary-box)는 세로 flex라 줄 수와 상관없이 상자 맨 아래 · 오른쪽 끝에 선다.
import UiMoreLink from '@/components/ui/UiMoreLink.vue'

defineProps({
  to: { type: [String, Object], required: true },
})
</script>

<template>
  <UiMoreLink :to="to" class="summary-more-link">
    <slot />
  </UiMoreLink>
</template>

<style scoped>
.summary-more-link {
  align-self: flex-end;
  margin-top: auto;
  padding-top: 8px;
  font-size: var(--fs-small);
}
</style>
