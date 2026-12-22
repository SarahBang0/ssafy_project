<script setup>
// 「네이버로 계속하기」 (FR-USER-10.17). 구글 버튼(FR-USER-10.7)과 같은 방식.
// 클라이언트 ID가 없으면 아무것도 그리지 않는다. 누르면 state를 두고 네이버 로그인 화면으로 간다.
import { onMounted, onUnmounted, ref } from 'vue'

import { goExternal } from '@/utils/browserNav'
import { naverClientId, startNaverLogin } from '@/utils/naverAuth'

const props = defineProps({
  // 로그인 뒤 돌아갈 주소 후보. 내부 경로 규칙은 naverAuth가 본다
  redirect: { type: String, default: null },
  // 「또는」 구분 줄을 위에 그린다 (구글 버튼이 없을 때만 켠다)
  divider: { type: Boolean, default: true },
  label: { type: String, default: '네이버로 계속하기' },
})

const enabled = naverClientId() !== null
const leaving = ref(false)

// 네이버에서 뒤로가기로 돌아오면 브라우저가 이전 화면을 그대로 복원(bfcache)해 leaving이 true인 채라 버튼이 안 눌린다 (BUG-1793)
function onPageShow(event) {
  if (event.persisted) leaving.value = false
}

onMounted(() => window.addEventListener('pageshow', onPageShow))
onUnmounted(() => window.removeEventListener('pageshow', onPageShow))

function onClick() {
  if (leaving.value) return
  const url = startNaverLogin({ redirect: props.redirect })
  if (url === null) return
  leaving.value = true
  goExternal(url)
}
</script>

<template>
  <div
    v-if="enabled"
    class="naver-login"
    :class="{ 'naver-login--stacked': !divider }"
    data-testid="naver-login"
  >
    <p v-if="divider" class="naver-login__or" aria-hidden="true"><span>또는</span></p>
    <button
      type="button"
      class="naver-login__btn"
      :disabled="leaving"
      :aria-busy="leaving"
      data-testid="naver-login-button"
      @click="onClick"
    >
      <svg class="naver-login__logo" viewBox="0 0 111 111" aria-hidden="true" focusable="false">
        <rect width="111" height="111" rx="9.05" ry="9.05" class="naver-login__bg" />
        <polygon
          class="naver-login__n"
          points="83.07 30.16 83.07 80.85 64.57 80.85 46.44 55.33 46.44 80.85 27.94 80.85 27.94 30.16 46.44 30.16 64.57 56.7 64.57 30.16 83.07 30.16"
        />
      </svg>
      <span class="naver-login__text">{{ label }}</span>
    </button>
  </div>
</template>

<style scoped>
/* 구글 버튼 바로 아래에 붙을 때의 간격 */
.naver-login--stacked {
  margin-top: 8px;
}

.naver-login__or {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 16px 0;
  font-size: var(--fs-meta);
  color: var(--mute);
}

.naver-login__or::before,
.naver-login__or::after {
  content: '';
  flex: 1;
  border-top: 1px solid var(--line);
}

.naver-login__btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  height: var(--ctl-h);
  padding: 0 12px;
  background: var(--naver-btn-bg);
  border: none;
  border-radius: var(--radius-sm);
  color: var(--naver-btn-text);
  font-size: var(--fs-body);
  font-weight: 500;
  cursor: pointer;
}

/* Neutral 테마(FR-USER-10.22): 마우스 올림 · 키보드 초점에 카드 들림 그림자. 초점 테두리는 키보드일 때만(G1) */
.naver-login__btn:hover:not(:disabled),
.naver-login__btn:focus-visible {
  box-shadow: var(--shadow-card-lift);
}

.naver-login__btn:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}

.naver-login__btn:disabled {
  cursor: progress;
  opacity: 0.7;
}

.naver-login__logo {
  flex: none;
  width: 18px;
  height: 18px;
}

.naver-login__bg {
  fill: var(--naver-green);
}

.naver-login__n {
  fill: var(--naver-logo-fg);
}
</style>
