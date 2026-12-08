<script setup>
// FR-AI-01 모든 화면 오른쪽 아래의 챗봇 버튼과 창. 로그아웃하면 대화를 비운다.
import { watch } from 'vue'

import chaltteokChat from '@/assets/chaltteok/chat-128.png'
import ChatPanel from '@/components/chat/ChatPanel.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'

const chat = useChatStore()
const auth = useAuthStore()

watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (!loggedIn) chat.end()
  },
)
</script>

<template>
  <div class="chat-widget">
    <ChatPanel v-if="chat.open" />
    <button
      type="button"
      class="chat-widget__button"
      aria-label="AI에게 묻기"
      :aria-expanded="chat.open"
      @click="chat.open ? chat.close() : chat.show()"
    >
      <img :src="chaltteokChat" alt="" class="chat-widget__face" />
    </button>
  </div>
</template>

<style scoped>
.chat-widget {
  position: fixed;
  right: var(--chatbot-edge);
  bottom: var(--chatbot-edge);
  z-index: 1500;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
  pointer-events: none;
}

.chat-widget > * {
  pointer-events: auto;
}

.chat-widget__button {
  /* 디자인 시안 v2 챗봇 버튼 383:3955 (FR-MYPAGE-01.9): 흰 원 + 그림자, 안에 찰떡 */
  display: inline-flex;
  width: var(--chatbot-size);
  height: var(--chatbot-size);
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--white);
  box-shadow: var(--shadow-float);
}

.chat-widget__face {
  width: var(--chatbot-face);
  height: var(--chatbot-face);
  border-radius: 50%;
  object-fit: cover;
}
</style>
