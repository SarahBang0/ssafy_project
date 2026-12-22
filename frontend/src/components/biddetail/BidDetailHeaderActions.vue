<script setup>
import UiHeart from '@/components/ui/UiHeart.vue'

// 공고 상세 머리의 찜 하트 + 「AI 분석」(기본 슬롯). FR-BID-01.66 5차-3: 초점 순서가 보이는 순서와 같게
// BidDetailHeader가 폭에 따라 다른 자리(600 이상은 제목 뒤, 미만은 배지 줄 안)에 그려서 따로 뺐다.
defineProps({
  watched: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
})
const emit = defineEmits(['toggle'])
</script>

<template>
  <!-- FR-BID-03.19 7번(배포 검수 45): 찜 하트는 「AI 분석」 왼쪽. FR-AI-01 「AI 분석」 자리 (UiAiButton, FR-BID-03.15) -->
  <div class="bid-detail-header__actions">
    <UiHeart
      class="bid-detail-header__watch"
      :class="{ 'bid-detail-header__watch--on': watched }"
      :watched="watched"
      :busy="busy"
      :sr-text="watched ? '찜함' : '찜하기'"
      @click="emit('toggle')"
    />
    <slot />
  </div>
</template>

<style scoped>
.bid-detail-header__actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 하트 칸: AI 분석 버튼과 같은 높이의 정사각형 (색은 UiHeart) */
.bid-detail-header__watch.v-btn {
  width: var(--ctl-h-sm);
  height: var(--ctl-h-sm);
}
</style>
