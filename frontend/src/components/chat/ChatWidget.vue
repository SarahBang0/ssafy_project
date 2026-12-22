<script setup>
// FR-AI-01 모든 화면 오른쪽 아래의 챗봇 버튼과 창. 로그아웃하면 대화를 비운다.
// FR-AI-01.17: 창을 닫아 둔 사이 답이 오면 버튼에 청록 점, 버튼 위에 「답변이 도착했습니다」를 4초 띄운다. 창을 열면 둘 다 없앤다.
import { computed, onBeforeUnmount, ref, watch } from 'vue'

// 버튼 안 찰떡 그림: 투명 배경 찰떡 public/hero/hero-mochi-alpha.png. ChatPanel 제목 앞 그림도 같은 파일이다 (FR-BID-01.20 A7).
const chaltteokChat = '/hero/hero-mochi-alpha.png'
import ChatPanel from '@/components/chat/ChatPanel.vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { useMobileMenuStore } from '@/stores/mobileMenu'

const chat = useChatStore()
const auth = useAuthStore()
const mobileMenu = useMobileMenuStore()

const TOAST_MS = 4000
const toast = ref(false)
let timer = null
function hideToast() {
  clearTimeout(timer)
  toast.value = false
}
watch(
  () => chat.arrived,
  () => {
    if (chat.open) return
    clearTimeout(timer)
    toast.value = true
    timer = setTimeout(() => (toast.value = false), TOAST_MS)
  },
)
watch(
  () => chat.open,
  (open) => {
    if (open) hideToast()
  },
)
// 「대화 종료」 · 로그아웃으로 점이 지워지면 떠 있던 알림도 없앤다 (누르면 빈 창이 열리므로)
watch(
  () => chat.unread,
  (unread) => {
    if (!unread) hideToast()
  },
)
onBeforeUnmount(() => clearTimeout(timer))
// FR-BID-01.20 A7: 이름은 「입찰떡 AI에게 물어보기」. 새 답 표시는 그대로 뒤에 붙는다 (FR-AI-01.17)
const buttonLabel = computed(() =>
  chat.unread ? '입찰떡 AI에게 물어보기, 새 답변 있음' : '입찰떡 AI에게 물어보기',
)

watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (!loggedIn) chat.end()
  },
)
</script>

<template>
  <!-- FR-MYPAGE-01.32: 960 미만 오른쪽 메뉴가 열려 있는 동안 숨긴다. v-show라 대화 창 · 대화는 남는다 -->
  <div v-show="!mobileMenu.open" class="chat-widget">
    <ChatPanel v-if="chat.open" />
    <!-- FR-AI-01.17: 읽기 프로그램이 알림을 읽도록 칸은 늘 두고 글자만 넣고 뺀다 -->
    <div class="chat-widget__status" role="status" data-testid="chat-arrived-status">
      <button v-if="toast" type="button" class="chat-widget__toast" @click="chat.show()">
        답변이 도착했습니다
      </button>
    </div>
    <button
      type="button"
      class="chat-widget__button"
      :aria-label="buttonLabel"
      :aria-expanded="chat.open"
      @click="chat.open ? chat.close() : chat.show()"
    >
      <img :src="chaltteokChat" alt="" class="chat-widget__face" />
      <span v-if="chat.unread" class="chat-widget__dot" aria-hidden="true"></span>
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
  /* FR-BID-01.20 A7 → FR-MYPAGE-01.19: 60px 옅은 청록 원(테두리 없음) + 베벨 그림자, 안에 찰떡 36px.
     마우스를 올리면 한 단계 진해지며 2px 떠오르고, 누르면 1px 내려가며 안쪽 그늘로 들어가 보인다. 키보드 초점에는 링 */
  position: relative;
  display: inline-flex;
  width: var(--chatbot-size);
  height: var(--chatbot-size);
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  border: 0;
  background: var(--fab-bg);
  box-shadow: var(--fab-shadow);
  transition:
    transform 160ms var(--ease-menu),
    background-color 160ms var(--ease-menu),
    box-shadow 160ms var(--ease-menu);
}

.chat-widget__button:hover {
  background: var(--fab-bg-hover);
  transform: translateY(-2px);
}

.chat-widget__button:active {
  box-shadow: var(--fab-shadow-press);
  transform: translateY(1px);
}

.chat-widget__button:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

@media (prefers-reduced-motion: reduce) {
  .chat-widget__button {
    transition: none;
  }

  /* FR-MYPAGE-01.19: 동작 줄이기면 떠오르기 · 들어가기 없이 바탕 · 그늘만 바뀐다 */
  .chat-widget__button:hover,
  .chat-widget__button:active {
    transform: none;
  }
}

/* FR-AI-01.17: 새 답 점 (청록, 흰 테두리로 버튼과 떼어 보인다) */
.chat-widget__dot {
  position: absolute;
  top: 2px;
  right: 2px;
  width: 14px;
  height: 14px;
  border: 2px solid var(--white);
  border-radius: 50%;
  background: var(--accent);
}

/* 알림은 버튼 바로 위 오른쪽 끝에 맞춘다. 칸이 비면 자리를 차지하지 않는다 */
.chat-widget__status {
  position: absolute;
  right: 0;
  bottom: calc(var(--chatbot-size) + 10px);
}

.chat-widget__toast {
  padding: 8px 14px;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 700;
  white-space: nowrap;
}

/* 투명 배경 찰떡이라 원으로 자르지 않고 상자 안에 통째로 넣는다 */
.chat-widget__face {
  width: var(--chatbot-face);
  height: var(--chatbot-face);
  object-fit: contain;
}

/* FR-MYPAGE-01.33: 버튼에 올리면 찰떡이 한 번 띠용 (mochi-boing은 styles/tokens.css) */
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .chat-widget__button:hover .chat-widget__face {
    animation: mochi-boing 600ms ease-out;
    transform-origin: 50% 90%;
  }
}
</style>
