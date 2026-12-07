<script setup>
// FR-AI-01 모든 화면 오른쪽 아래의 챗봇 버튼과 창. 로그아웃하면 대화를 비운다.
import { watch } from 'vue'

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
      <v-icon icon="mdi-robot-happy-outline" size="26" aria-hidden="true" />
    </button>
  </div>
</template>

<style scoped>
.chat-widget {
  position: fixed;
  right: 16px;
  bottom: 16px;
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
  display: inline-flex;
  width: 52px;
  height: 52px;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--ink);
  color: var(--white);
  box-shadow: 0 4px 12px rgb(0 0 0 / 20%);
}
</style>
