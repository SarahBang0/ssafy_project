<script setup>
// 토스트 한 곳 (FR-BID-01.64 4번). App.vue에 한 번만 두고, 문구는 stores/toast.js의 show(문구)가 정한다.
// 늘 DOM에 있는 role="status" 칸 안에 문구가 들어가야 읽기 프로그램이 알린다.
// 흰 바탕 · 왼쪽 청록 확인 아이콘 · 옅은 청록 테두리 · 카드 그림자, 화면 아래 가운데. 짧게 떠오르며 나타나고 흐려지며 사라진다.
import { CircleCheck } from '@lucide/vue'
import { storeToRefs } from 'pinia'

import { useToastStore } from '@/stores/toast'

const { message } = storeToRefs(useToastStore())
</script>

<template>
  <div class="ui-toast" role="status" aria-live="polite" data-testid="ui-toast">
    <Transition name="ui-toast-fade">
      <p v-if="message" class="ui-toast__box">
        <v-icon :icon="CircleCheck" size="20" class="ui-toast__icon" aria-hidden="true" />
        <span class="ui-toast__text">{{ message }}</span>
      </p>
    </Transition>
  </div>
</template>

<style scoped>
/* 칸은 챗봇 버튼(오른쪽 아래)과 겹치지 않게 화면 아래 가운데. 칸 자체는 누를 수 없다 */
.ui-toast {
  position: fixed;
  bottom: 32px;
  left: 50%;
  z-index: 1600;
  display: flex;
  justify-content: center;
  width: max-content;
  max-width: calc(100vw - 32px);
  transform: translateX(-50%);
  pointer-events: none;
}

.ui-toast__box {
  display: flex;
  align-items: center;
  gap: 8px;
  max-width: 100%;
  margin: 0;
  padding: 12px 18px;
  border: 1px solid var(--teal-100);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
  font-size: var(--fs-body);
}

.ui-toast__icon {
  flex: 0 0 auto;
  color: var(--accent-deep);
}

.ui-toast__text {
  min-width: 0;
  overflow-wrap: anywhere;
}

.ui-toast-fade-enter-active,
.ui-toast-fade-leave-active {
  transition:
    opacity 200ms ease,
    transform 200ms ease;
}

.ui-toast-fade-enter-from,
.ui-toast-fade-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

/* 360: 좌우 16px 안쪽에서 폭이 줄고, 오른쪽 아래 챗봇 버튼 위로 올려 겹치지 않는다 */
@media (max-width: 599.98px) {
  .ui-toast {
    bottom: calc(var(--chatbot-edge) + var(--chatbot-size) + 12px);
  }
}

@media (prefers-reduced-motion: reduce) {
  .ui-toast-fade-enter-active,
  .ui-toast-fade-leave-active {
    transition: none;
  }
}
</style>
