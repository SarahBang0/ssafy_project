<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { login } from '@/api/auth'
import AuthMochi from '@/components/auth/AuthMochi.vue'
import GoogleLoginButton from '@/components/auth/GoogleLoginButton.vue'
import NaverLoginButton from '@/components/auth/NaverLoginButton.vue'
import { useAuthStore } from '@/stores/auth'
import { validateEmail } from '@/utils/emailRule'
import { googleClientId } from '@/utils/googleAuth'
import { internalPath } from '@/utils/redirectPath'

// 로그인 화면 (FR-USER-02.9)
// 로그인 뒤 첫 화면은 로그인 메인 / (D-93, FR-BID-01.12)
const DEFAULT_PATH = '/'
const EMAIL_EMPTY = '이메일을 입력해 주십시오'
const EMAIL_INVALID = '이메일 형식이 올바르지 않습니다'
const PASSWORD_EMPTY = '비밀번호를 입력해 주십시오'
const CREDENTIALS_FAILED = '이메일 또는 비밀번호가 맞지 않습니다'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

const route = useRoute()
// FR-USER-10.17: 구글 버튼이 있으면 네이버 버튼은 그 아래에 붙고, 없으면 네이버 버튼이 「또는」 줄을 그린다
const googleEnabled = googleClientId() !== null
const router = useRouter()
const auth = useAuthStore()

// 재발급 실패로 온 경우의 안내는 열릴 때 한 번만 읽고, 스토어 값은 되돌려 둔다
const sessionExpired = ref(auth.sessionExpired)
auth.sessionExpired = false

// 비밀번호를 바꾸고 온 경우 (/login?reset=1, FR-USER-08.8 정한 것 17번). 열릴 때 한 번 읽어 두고 주소에서는 reset만 지운다.
const resetDone = ref(route.query.reset === '1')
// 구글 로그인에서 돌아온 경우 (/login?google=canceled|failed, FR-USER-10.8). 같은 방식으로 한 번 읽고 주소에서 지운다.
const GOOGLE_NOTICES = {
  canceled: '구글 로그인을 취소했습니다',
  failed: '구글 로그인에 실패했습니다. 다시 시도해 주십시오',
}
const googleKind = route.query.google
const googleNotice = ref(Object.hasOwn(GOOGLE_NOTICES, googleKind) ? googleKind : null)
// 네이버 로그인에서 돌아온 경우 (/login?naver=canceled|failed, FR-USER-10.20). 구글과 같은 방식이고, 둘 다 오면 둘 다 보인다.
const NAVER_NOTICES = {
  canceled: '네이버 로그인을 취소했습니다',
  failed: '네이버 로그인에 실패했습니다. 다시 시도해 주십시오',
}
const naverKind = route.query.naver
const naverNotice = ref(Object.hasOwn(NAVER_NOTICES, naverKind) ? naverKind : null)
if (resetDone.value || googleKind !== undefined || naverKind !== undefined) {
  const rest = { ...route.query }
  delete rest.reset
  delete rest.google
  delete rest.naver
  router.replace({ query: rest, hash: route.hash })
}

const email = ref('')
const password = ref('')
const emailError = ref('')
const passwordError = ref('')
const formError = ref('')
const loading = ref(false)
const emailField = ref(null)
const passwordField = ref(null)

// redirect는 문자열 하나일 때만 쓴다 (배열 등은 없는 것으로 본다)
const redirect = computed(() => {
  const value = route.query.redirect
  return typeof value === 'string' && value !== '' ? value : null
})

// 「/」로 시작하고 「//」로 시작하지 않는 내부 경로만 따른다 (정한 것 13번, 구글 로그인과 같은 규칙 utils/redirectPath)
const successPath = computed(() => internalPath(redirect.value) ?? DEFAULT_PATH)

const signupTo = computed(() =>
  redirect.value === null ? '/signup' : { path: '/signup', query: { redirect: redirect.value } },
)

function onEmailInput(value) {
  email.value = value
  emailError.value = ''
}

function onPasswordInput(value) {
  password.value = value
  passwordError.value = ''
}

async function onSubmit() {
  if (loading.value) return
  formError.value = ''
  emailError.value = ''
  passwordError.value = ''

  const emailProblem = validateEmail(email.value)
  if (emailProblem) emailError.value = emailProblem === 'EMPTY' ? EMAIL_EMPTY : EMAIL_INVALID
  if (password.value === '') passwordError.value = PASSWORD_EMPTY
  if (emailError.value) return emailField.value?.focus()
  if (passwordError.value) return passwordField.value?.focus()

  loading.value = true
  try {
    const result = await login({ email: email.value.trim(), password: password.value })
    auth.setLogin(result)
    await router.replace(successPath.value)
  } catch (error) {
    showFailure(error)
  } finally {
    loading.value = false
  }
}

function showFailure(error) {
  if (error?.status === 401) {
    formError.value = CREDENTIALS_FAILED
    password.value = ''
  } else if (error?.status === 400) {
    emailError.value = EMAIL_INVALID
    emailField.value?.focus()
  } else {
    formError.value = TRY_LATER
  }
}
</script>

<template>
  <div class="ui-auth ui-auth--glow">
    <v-card max-width="500" variant="flat" class="ui-auth__card">
      <p v-if="sessionExpired" role="status" class="text-body-2 text-error mb-4">
        다시 로그인해 주십시오
      </p>
      <p v-if="resetDone" role="status" class="text-body-2 mb-4" data-testid="login-reset-done">
        비밀번호를 바꿨습니다. 새 비밀번호로 로그인해 주십시오
      </p>
      <p
        v-if="googleNotice"
        role="status"
        class="text-body-2 mb-4"
        :class="{ 'text-error': googleNotice === 'failed' }"
        data-testid="login-google-notice"
      >
        {{ GOOGLE_NOTICES[googleNotice] }}
      </p>
      <p
        v-if="naverNotice"
        role="status"
        class="text-body-2 mb-4"
        :class="{ 'text-error': naverNotice === 'failed' }"
        data-testid="login-naver-notice"
      >
        {{ NAVER_NOTICES[naverNotice] }}
      </p>
      <h1 class="ui-auth__title mb-2">로그인</h1>
      <p class="text-body-2 text-medium-emphasis mb-4">로그인하면 보던 화면으로 돌아갑니다</p>

      <form novalidate @submit.prevent="onSubmit">
        <div class="mb-3">
          <label for="login-email" class="d-block text-body-2 font-weight-bold mb-1">이메일</label>
          <v-text-field
            id="login-email"
            ref="emailField"
            :model-value="email"
            placeholder="name@company.com"
            type="text"
            inputmode="email"
            autocomplete="email"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(emailError)"
            :aria-invalid="Boolean(emailError)"
            :aria-describedby="emailError ? 'login-email-error' : undefined"
            @update:model-value="onEmailInput"
          />
          <p v-if="emailError" id="login-email-error" class="text-caption text-error mt-1 mb-0">
            {{ emailError }}
          </p>
        </div>

        <div class="mb-3">
          <label for="login-password" class="d-block text-body-2 font-weight-bold mb-1">
            비밀번호
          </label>
          <v-text-field
            id="login-password"
            ref="passwordField"
            :model-value="password"
            placeholder="비밀번호"
            type="password"
            autocomplete="current-password"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(passwordError)"
            :aria-invalid="Boolean(passwordError)"
            :aria-describedby="passwordError ? 'login-password-error' : undefined"
            @update:model-value="onPasswordInput"
          />
          <p
            v-if="passwordError"
            id="login-password-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ passwordError }}
          </p>
          <!-- 비밀번호 찾기 링크: 비밀번호 칸 아래 오른쪽, redirect는 넘기지 않는다 (FR-USER-08.7, 정한 것 23·25번) -->
          <p class="text-right mt-2 mb-0">
            <router-link
              to="/forgot-password"
              class="text-body-2 font-weight-bold text-high-emphasis"
              data-testid="login-forgot"
              >비밀번호를 잊으셨습니까?</router-link
            >
          </p>
        </div>

        <p v-if="formError" role="alert" class="text-body-2 text-error mb-2">{{ formError }}</p>

        <v-btn
          type="submit"
          block
          class="ui-auth__submit"
          color="grey-darken-4"
          :loading="loading"
          :disabled="loading"
        >
          로그인
        </v-btn>
      </form>

      <!-- FR-USER-10.7: 클라이언트 ID가 없으면 그리지 않는다 -->
      <GoogleLoginButton :redirect="redirect" />
      <!-- FR-USER-10.17: 네이버 버튼. 구글 버튼이 없을 때만 「또는」 줄을 그린다 -->
      <NaverLoginButton :redirect="redirect" :divider="!googleEnabled" />

      <p class="text-body-2 text-medium-emphasis text-center mt-4 mb-0">
        <!-- 시안 v2 377:6555: 가입은 새 회사를 등록하는 대표만 (직원 초대 줄은 서버가 없어 뺌. Google 로그인은 위 FR-USER-10.7) -->
        회사 대표이십니까?
        <router-link :to="signupTo" class="font-weight-bold text-high-emphasis ml-1"
          >회사 등록하고 가입하기</router-link
        >
      </p>
    </v-card>
    <AuthMochi />
  </div>
</template>
