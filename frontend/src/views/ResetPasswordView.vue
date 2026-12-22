<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { confirmPasswordReset } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { serverMessageOr } from '@/utils/serverMessage'
import {
  PASSWORD_MESSAGE,
  passwordErrorOnBlur,
  passwordErrorOnInput,
  validateSignupPassword,
  validateSignupPasswordConfirm,
} from '@/utils/signupRules'

// 새 비밀번호 화면 (FR-USER-08.8). 메일 링크 /reset-password?token=… 로 들어온다. 로그인 여부와 상관없이 열린다 (정한 것 16번).
// 검사 문구·규칙 안내는 가입과 같은 글자를 쓰고, 이 화면에서 새로 쓴 문구는 하십시오체다 (2026-12-08).
const PASSWORD_HINT = PASSWORD_MESSAGE
const TRY_LATER = '잠시 후 다시 시도해 주십시오'
const SUCCESS_PATH = '/login?reset=1'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 토큰은 열릴 때 한 번만 읽어 화면 안에 두고, 주소에서는 token만 바로 지운다 (정한 것 10·18번).
// 비어 있지 않은 글자 하나일 때만 토큰으로 본다 (없음 · "" · 여러 개는 없는 것).
const rawToken = route.query.token
const token = typeof rawToken === 'string' && rawToken !== '' ? rawToken : null
if ('token' in route.query) {
  const rest = { ...route.query }
  delete rest.token
  router.replace({ query: rest, hash: route.hash })
}

const linkInvalid = ref(token === null)
const password = ref('')
const passwordConfirm = ref('')
const passwordError = ref('')
const confirmError = ref('')
const formError = ref('')
const loading = ref(false)
const passwordField = ref(null)
const confirmField = ref(null)

function onPasswordInput(value) {
  password.value = value
  passwordError.value = passwordErrorOnInput(value, passwordError.value)
  // 새 비밀번호를 고치면 확인 칸 오류도 지운다 (가입과 같다)
  confirmError.value = ''
}

function onPasswordBlur() {
  passwordError.value = passwordErrorOnBlur(password.value, passwordError.value)
}

function onConfirmInput(value) {
  passwordConfirm.value = value
  confirmError.value = ''
}

function onConfirmBlur() {
  confirmError.value = validateSignupPasswordConfirm(password.value, passwordConfirm.value) ?? ''
}

async function onSubmit() {
  if (loading.value) return
  formError.value = ''
  passwordError.value = validateSignupPassword(password.value) ?? ''
  confirmError.value = validateSignupPasswordConfirm(password.value, passwordConfirm.value) ?? ''
  if (passwordError.value) return passwordField.value?.focus()
  if (confirmError.value) return confirmField.value?.focus()

  loading.value = true
  try {
    await confirmPasswordReset({ token, newPassword: password.value })
    auth.clear()
    await router.replace(SUCCESS_PATH)
  } catch (error) {
    showFailure(error)
  } finally {
    loading.value = false
  }
}

function showFailure(error) {
  if (error?.code === 'INVALID_RESET_TOKEN') {
    linkInvalid.value = true
  } else if (error?.code === 'INVALID_INPUT') {
    passwordError.value = serverMessageOr(error, TRY_LATER)
    passwordField.value?.focus()
  } else {
    formError.value = TRY_LATER
  }
}
</script>

<template>
  <div class="ui-auth">
    <v-card max-width="500" variant="flat" class="ui-auth__card ui-auth__card--mint">
      <h1 class="ui-auth__title mb-4">새 비밀번호 정하기</h1>

      <div v-if="linkInvalid" data-testid="reset-invalid">
        <p role="alert" class="text-body-1 mb-4">링크가 만료되었거나 이미 사용됐습니다</p>
        <v-btn to="/forgot-password" block variant="outlined" class="ui-auth__submit reset__retry">
          비밀번호 찾기 다시 하기
        </v-btn>
      </div>

      <form v-else novalidate @submit.prevent="onSubmit">
        <div class="mb-3">
          <label for="reset-password" class="d-block text-body-2 font-weight-bold mb-1">
            새 비밀번호
          </label>
          <v-text-field
            id="reset-password"
            ref="passwordField"
            :model-value="password"
            placeholder="비밀번호"
            type="password"
            autocomplete="new-password"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(passwordError)"
            :aria-invalid="Boolean(passwordError)"
            aria-describedby="reset-password-help"
            @update:model-value="onPasswordInput"
            @blur="onPasswordBlur"
          />
          <p
            id="reset-password-help"
            class="text-caption mt-1 mb-0"
            :class="passwordError ? 'text-error' : 'text-medium-emphasis'"
          >
            {{ passwordError || PASSWORD_HINT }}
          </p>
        </div>

        <div class="mb-3">
          <label for="reset-password-confirm" class="d-block text-body-2 font-weight-bold mb-1">
            새 비밀번호 확인
          </label>
          <v-text-field
            id="reset-password-confirm"
            ref="confirmField"
            :model-value="passwordConfirm"
            placeholder="비밀번호"
            type="password"
            autocomplete="new-password"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(confirmError)"
            :aria-invalid="Boolean(confirmError)"
            :aria-describedby="confirmError ? 'reset-password-confirm-error' : undefined"
            @update:model-value="onConfirmInput"
            @blur="onConfirmBlur"
          />
          <p
            v-if="confirmError"
            id="reset-password-confirm-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ confirmError }}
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
          비밀번호 바꾸기
        </v-btn>
      </form>
    </v-card>
  </div>
</template>

<style scoped>
.reset__retry {
  color: var(--ink);
  border-color: var(--border);
}
</style>
