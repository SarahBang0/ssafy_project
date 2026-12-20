<script setup>
// FR-BID-03.22 5번(3차 검수 Z1): 「자격 검사」 제목 바로 오른쪽 물음표 아이콘. 누르면 아이콘 옆에 작은 창이 떠서
// 나라장터 제한 조건 기준 시각 · 지역 · 면허 판정 안내(전에는 표 아래 따로 놓인 두 줄)를 보인다.
// 다시 누르면 닫히고, 연 지 60초가 지나면 저절로 닫히고, Esc로도 닫힌다 (닫히면 초점은 아이콘으로).
import { onBeforeUnmount, ref, watch } from 'vue'
import { CircleQuestionMark } from '@lucide/vue'

defineProps({
  // 「12월 7일 10:00 기준」. 없으면 첫 줄은 없다
  collectedText: { type: String, default: '' },
})

const AUTO_CLOSE_MS = 60_000

const open = ref(false)
const button = ref(null)
let timer = null

function stopTimer() {
  if (timer !== null) {
    clearTimeout(timer)
    timer = null
  }
}

function onKeydown(event) {
  if (event.key !== 'Escape') return
  open.value = false
  button.value?.focus()
}

watch(open, (isOpen) => {
  stopTimer()
  if (isOpen) {
    timer = setTimeout(() => {
      timer = null
      open.value = false
    }, AUTO_CLOSE_MS)
    document.addEventListener('keydown', onKeydown)
  } else {
    document.removeEventListener('keydown', onKeydown)
  }
})

onBeforeUnmount(() => {
  stopTimer()
  document.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <span class="qualification-help">
    <button
      ref="button"
      type="button"
      class="qualification-help__button"
      aria-label="자격 검사 안내"
      aria-controls="qualification-help-pop"
      :aria-expanded="open ? 'true' : 'false'"
      data-testid="qualification-help-button"
      @click="open = !open"
    >
      <v-icon :icon="CircleQuestionMark" size="20" aria-hidden="true" />
    </button>
    <div
      v-if="open"
      id="qualification-help-pop"
      class="qualification-help__pop"
      role="note"
      data-testid="qualification-help-pop"
    >
      <p v-if="collectedText" data-testid="qualification-collected">
        나라장터 제한 조건 · {{ collectedText }}
      </p>
      <p>지역 · 면허는 나라장터 조건으로 판정합니다</p>
    </div>
  </span>
</template>

<style scoped>
.qualification-help {
  position: relative;
  display: inline-flex;
}

.qualification-help__button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  color: var(--sub);
}

.qualification-help__button:hover,
.qualification-help__button[aria-expanded='true'] {
  background: var(--teal-50);
  color: var(--accent-deep);
}

/* 흰 바탕 · 떠 있는 그림자 · 모서리 6 · 최대 폭 320. 아이콘 아래 왼쪽에 맞춘다 */
.qualification-help__pop {
  position: absolute;
  top: calc(100% + 6px);
  left: -8px;
  z-index: 10;
  width: max-content;
  max-width: 320px;
  padding: 12px 14px;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
  color: var(--sub);
  font-size: var(--fs-meta);
  font-weight: 400;
  line-height: 1.6;
}

.qualification-help__pop p {
  margin: 0;
}

/* 360: 아이콘 기준이면 화면 밖으로 나가므로 제목 줄(UiSectionHead) 왼쪽 끝에 맞춘다 */
@media (max-width: 599.98px) {
  .qualification-help {
    position: static;
  }

  .qualification-help__pop {
    left: 0;
    width: auto;
    max-width: min(320px, 100%);
  }
}
</style>
