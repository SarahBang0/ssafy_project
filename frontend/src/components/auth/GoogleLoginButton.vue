<script setup>
// 「Google로 계속하기」 (FR-USER-10.7, USER.md FR-USER-10 프론트 정한 것 1 · 2 · 4번).
// 클라이언트 ID가 없으면 아무것도 그리지 않는다. 누르면 state · nonce를 두고 구글 로그인 화면으로 간다.
// 모양은 구글 브랜드 안내의 밝은 버튼: 흰 바탕 · 회색 테두리 · 네 색 G 로고 + 글자.
import { onMounted, onUnmounted, ref } from 'vue'

import { goExternal } from '@/utils/browserNav'
import { googleClientId, startGoogleLogin } from '@/utils/googleAuth'

const props = defineProps({
  // 로그인 뒤 돌아갈 주소 후보. 내부 경로 규칙은 googleAuth가 본다
  redirect: { type: String, default: null },
  // 「또는」 구분 줄을 위에 그린다
  divider: { type: Boolean, default: true },
  label: { type: String, default: 'Google로 계속하기' },
})

const enabled = googleClientId() !== null
const leaving = ref(false)

// 구글에서 뒤로가기로 돌아오면 브라우저가 이전 화면을 그대로 복원(bfcache)해 leaving이 true인 채라 버튼이 안 눌린다 (BUG-1740)
function onPageShow(event) {
  if (event.persisted) leaving.value = false
}

onMounted(() => window.addEventListener('pageshow', onPageShow))
onUnmounted(() => window.removeEventListener('pageshow', onPageShow))

function onClick() {
  if (leaving.value) return
  const url = startGoogleLogin({ redirect: props.redirect })
  if (url === null) return
  leaving.value = true
  goExternal(url)
}
</script>

<template>
  <div v-if="enabled" class="google-login" data-testid="google-login">
    <p v-if="divider" class="google-login__or" aria-hidden="true"><span>또는</span></p>
    <button
      type="button"
      class="google-login__btn"
      :disabled="leaving"
      :aria-busy="leaving"
      data-testid="google-login-button"
      @click="onClick"
    >
      <svg class="google-login__logo" viewBox="0 0 48 48" aria-hidden="true" focusable="false">
        <path
          class="google-login__red"
          d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
        />
        <path
          class="google-login__blue"
          d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
        />
        <path
          class="google-login__yellow"
          d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
        />
        <path
          class="google-login__green"
          d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
        />
      </svg>
      <span class="google-login__text">{{ label }}</span>
    </button>
  </div>
</template>

<style scoped>
.google-login__or {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 16px 0;
  font-size: var(--fs-meta);
  color: var(--mute);
}

.google-login__or::before,
.google-login__or::after {
  content: '';
  flex: 1;
  border-top: 1px solid var(--line);
}

.google-login__btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  height: var(--ctl-h);
  padding: 0 12px;
  background: var(--google-btn-bg);
  border: none;
  border-radius: var(--radius-sm);
  color: var(--google-btn-text);
  font-size: var(--fs-body);
  font-weight: 500;
  cursor: pointer;
}

/* Neutral 테마(FR-USER-10.22): 마우스 올림 · 키보드 초점에 카드 들림 그림자. 초점 테두리는 키보드일 때만(G1) */
.google-login__btn:hover:not(:disabled),
.google-login__btn:focus-visible {
  box-shadow: var(--shadow-card-lift);
}

.google-login__btn:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}

.google-login__btn:disabled {
  cursor: progress;
  opacity: 0.7;
}

.google-login__logo {
  flex: none;
  width: 18px;
  height: 18px;
}

.google-login__red {
  fill: var(--google-red);
}

.google-login__blue {
  fill: var(--google-blue);
}

.google-login__yellow {
  fill: var(--google-yellow);
}

.google-login__green {
  fill: var(--google-green);
}
</style>
