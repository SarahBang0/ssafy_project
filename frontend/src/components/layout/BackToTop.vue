<script setup>
// FR-BID-01.32 3(배포 검수 13): 모든 화면의 「맨 위로」 버튼.
// 화면 높이의 절반보다 더 내리면 챗봇 왼쪽(같은 아래 줄)에 나타나고, 누르면 맨 위로 부드럽게 간다(동작 줄이기면 바로).
// 챗봇 창이 열려 있으면 창과 겹치지 않게 감춘다. 960 미만 오른쪽 메뉴가 열려 있어도 감춘다 (FR-MYPAGE-01.32).
import { onBeforeUnmount, onMounted, ref } from 'vue'

import { useChatStore } from '@/stores/chat'
import { useMobileMenuStore } from '@/stores/mobileMenu'
import { ArrowUp } from '@lucide/vue'

const chat = useChatStore()
const mobileMenu = useMobileMenuStore()
const visible = ref(false)

function update() {
  visible.value = window.scrollY > window.innerHeight / 2
}

function toTop() {
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches === true
  window.scrollTo({ top: 0, behavior: reduce ? 'auto' : 'smooth' })
}

onMounted(() => {
  update()
  window.addEventListener('scroll', update, { passive: true })
  window.addEventListener('resize', update, { passive: true })
})
onBeforeUnmount(() => {
  window.removeEventListener('scroll', update)
  window.removeEventListener('resize', update)
})
</script>

<template>
  <Transition name="back-to-top">
    <button
      v-if="visible && !chat.open && !mobileMenu.open"
      type="button"
      class="back-to-top"
      aria-label="맨 위로"
      data-testid="back-to-top"
      @click="toTop"
    >
      <v-icon :icon="ArrowUp" size="20" aria-hidden="true" />
    </button>
  </Transition>
</template>

<style scoped>
/* 챗봇(--chatbot-size)과 같은 아래 줄 가운데, 그 왼쪽 12px. 크기는 챗봇보다 작게(44) */
.back-to-top {
  position: fixed;
  right: calc(var(--chatbot-edge) + var(--chatbot-size) + 12px);
  bottom: calc(var(--chatbot-edge) + (var(--chatbot-size) - var(--back-to-top)) / 2);
  z-index: 1000;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: var(--back-to-top);
  height: var(--back-to-top);
  padding: 0;
  border: 1px solid var(--card-border);
  border-radius: 50%;
  background: var(--white);
  color: var(--accent-deep);
  box-shadow: var(--shadow-card);
  cursor: pointer;
}

.back-to-top:hover {
  background: var(--teal-50);
}

.back-to-top:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.back-to-top-enter-active,
.back-to-top-leave-active {
  transition:
    opacity 200ms ease,
    transform 200ms ease;
}

.back-to-top-enter-from,
.back-to-top-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

@media (prefers-reduced-motion: reduce) {
  .back-to-top-enter-active,
  .back-to-top-leave-active {
    transition: none;
  }
}
</style>
