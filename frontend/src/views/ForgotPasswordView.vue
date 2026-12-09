<script setup>
import { ref } from 'vue'

import { requestPasswordReset } from '@/api/auth'
import AuthMochi from '@/components/auth/AuthMochi.vue'
import { validateEmail } from '@/utils/emailRule'
import { serverMessageOr } from '@/utils/serverMessage'

// 비밀번호 찾기 화면 (FR-USER-08.7). 로그인 여부와 상관없이 열린다 (USER-08 정한 것 16번).
// 검사 문구는 로그인 화면과 같은 글자를 쓰고, 이 화면에서 새로 쓴 문구는 하십시오체다 (2026-12-08).
const EMAIL_EMPTY = '이메일을 입력해 주십시오'
const EMAIL_INVALID = '이메일 형식이 올바르지 않습니다'
const EMAIL_NOT_REGISTERED = '가입되지 않은 이메일입니다'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

// 서버 message를 폼 오류 줄에 그대로 보이는 실패 (정한 것 22번)
const SERVER_MESSAGE_CODES = ['TOO_MANY_REQUESTS', 'MAIL_SEND_FAILED', 'INVALID_INPUT']

const email = ref('')
const emailError = ref('')
const formError = ref('')
const loading = ref(false)
const sentTo = ref(null)
const emailField = ref(null)

function onEmailInput(value) {
  email.value = value
  emailError.value = ''
}

async function onSubmit() {
  if (loading.value) return
  formError.value = ''
  emailError.value = ''

  const problem = validateEmail(email.value)
  if (problem) {
    emailError.value = problem === 'EMPTY' ? EMAIL_EMPTY : EMAIL_INVALID
    emailField.value?.focus()
    return
  }

  const trimmed = email.value.trim()
  loading.value = true
  try {
    await requestPasswordReset(trimmed)
    sentTo.value = trimmed
  } catch (error) {
    showFailure(error)
  } finally {
    loading.value = false
  }
}

function showFailure(error) {
  if (error?.code === 'EMAIL_NOT_REGISTERED') {
    emailError.value = EMAIL_NOT_REGISTERED
    emailField.value?.focus()
  } else if (SERVER_MESSAGE_CODES.includes(error?.code)) {
    formError.value = serverMessageOr(error, TRY_LATER)
  } else {
    formError.value = TRY_LATER
  }
}
</script>

<template>
  <div class="ui-auth ui-auth--glow">
    <v-card max-width="500" variant="flat" class="ui-auth__card">
      <h1 class="ui-auth__title mb-2">비밀번호 찾기</h1>

      <div v-if="sentTo !== null" data-testid="forgot-sent">
        <p role="status" class="text-body-1 font-weight-bold mb-2">
          메일을 보냈습니다. 받은 메일의 안내를 확인해 주십시오
        </p>
        <p class="forgot__email text-body-2 mb-1" data-testid="forgot-sent-email">{{ sentTo }}</p>
        <p class="text-body-2 text-medium-emphasis mb-4">재설정 링크는 30분 동안 쓸 수 있습니다</p>
        <p class="text-center mb-0">
          <router-link to="/login" class="text-body-2 font-weight-bold text-high-emphasis">
            로그인으로
          </router-link>
        </p>
      </div>

      <template v-else>
        <p class="text-body-2 text-medium-emphasis mb-4">
          가입한 이메일로 비밀번호를 다시 정하는 링크를 보내 드립니다
        </p>

        <form novalidate @submit.prevent="onSubmit">
          <div class="mb-3">
            <label for="forgot-email" class="d-block text-body-2 font-weight-bold mb-1">
              이메일
            </label>
            <v-text-field
              id="forgot-email"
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
              :aria-describedby="emailError ? 'forgot-email-error' : undefined"
              @update:model-value="onEmailInput"
            />
            <p v-if="emailError" id="forgot-email-error" class="text-caption text-error mt-1 mb-0">
              {{ emailError }}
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
            재설정 링크 받기
          </v-btn>
        </form>

        <p class="text-center mt-4 mb-0">
          <router-link to="/login" class="text-body-2 font-weight-bold text-high-emphasis">
            로그인으로
          </router-link>
        </p>
      </template>
    </v-card>
    <AuthMochi />
  </div>
</template>

<style scoped>
.forgot__email {
  color: var(--ink);
  overflow-wrap: anywhere;
}
</style>
