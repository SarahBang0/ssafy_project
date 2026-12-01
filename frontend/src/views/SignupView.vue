<script setup>
import { computed, reactive, ref } from 'vue'

import { checkEmail } from '@/api/auth'
import {
  EMAIL_MESSAGE,
  PASSWORD_MESSAGE,
  validateSignupCompanyName,
  validateSignupEmail,
  validateSignupName,
  validateSignupPassword,
  validateSignupPasswordConfirm,
} from '@/utils/signupRules'

// 가입 화면 (FR-USER-01.6: 칸 5개·사전 검사, 01.7: 이메일 중복 확인. 가입 요청·라우트는 뒤 세부)
// 비밀번호 규칙 안내는 오류 문구와 같은 문장이다 (정한 것 23번)
const PASSWORD_HINT = PASSWORD_MESSAGE
const EMAIL_AVAILABLE = '사용할 수 있는 이메일이에요'
const EMAIL_TAKEN = '이미 가입된 이메일이에요'
const TRY_LATER = '잠시 후 다시 시도해 주세요'

// 화면 순서. 첫 오류 칸 포커스도 이 순서다
const FIELD_KEYS = ['email', 'password', 'passwordConfirm', 'name', 'companyName']

const values = reactive({ email: '', password: '', passwordConfirm: '', name: '', companyName: '' })
const errors = reactive({ email: '', password: '', passwordConfirm: '', name: '', companyName: '' })
// 중복 확인 결과는 앞뒤 공백을 뺀 이메일 값에 묶인다 (정한 것 16번)
const emailCheck = reactive({ status: 'unchecked', email: '' })
const checking = ref(false)
const inputs = {
  email: ref(null),
  password: ref(null),
  passwordConfirm: ref(null),
  name: ref(null),
  companyName: ref(null),
}

const checks = {
  email: () => validateSignupEmail(values.email),
  password: () => validateSignupPassword(values.password),
  passwordConfirm: () => validateSignupPasswordConfirm(values.password, values.passwordConfirm),
  name: () => validateSignupName(values.name),
  companyName: () => validateSignupCompanyName(values.companyName),
}

// 이메일 칸 아래 문구는 하나다. 오류(형식·다시 시도·사용 불가)가 결과(사용 가능)보다 먼저 (정한 것 19번)
const emailMessage = computed(() => {
  // invalid: 칸 값이 문제일 때만 true. 「다시 시도」는 문구만 오류 색이고 칸은 잘못된 값이 아니다 (aria-invalid false)
  if (errors.email)
    return { text: errors.email, isError: true, invalid: errors.email !== TRY_LATER }
  if (emailCheck.status === 'taken') return { text: EMAIL_TAKEN, isError: true, invalid: true }
  if (emailCheck.status === 'available') {
    return { text: EMAIL_AVAILABLE, isError: false, invalid: false }
  }
  return null
})

function resetEmailCheck() {
  emailCheck.status = 'unchecked'
  emailCheck.email = ''
}

function onInput(key, value) {
  values[key] = value
  errors[key] = ''
  if (key === 'email' && value.trim() !== emailCheck.email) resetEmailCheck()
  // 비밀번호를 고치면 확인 칸 오류도 지운다
  if (key === 'password') errors.passwordConfirm = ''
}

function onPasswordConfirmBlur() {
  errors.passwordConfirm = checks.passwordConfirm() ?? ''
}

async function onCheckEmail() {
  if (checking.value) return
  errors.email = ''
  resetEmailCheck()
  const problem = checks.email()
  if (problem) {
    errors.email = problem
    inputs.email.value?.focus()
    return
  }

  const requested = values.email.trim()
  checking.value = true
  let outcome
  try {
    const result = await checkEmail(requested)
    outcome = result.available ? 'available' : 'taken'
  } catch (error) {
    outcome = error?.status === 400 ? 'invalid' : 'failed'
  } finally {
    checking.value = false
  }

  // 늦게 온 응답은 요청한 값이 지금 값과 다르면 반영하지 않고 막힘만 푼다
  if (values.email.trim() !== requested) return
  if (outcome === 'invalid') errors.email = EMAIL_MESSAGE
  else if (outcome === 'failed') errors.email = TRY_LATER
  else {
    emailCheck.status = outcome
    emailCheck.email = requested
  }
}

function onSubmit() {
  if (checking.value) return
  for (const key of FIELD_KEYS) errors[key] = checks[key]() ?? ''
  const firstInvalid = FIELD_KEYS.find((key) => errors[key])
  if (firstInvalid) inputs[firstInvalid].value?.focus()
}
</script>

<template>
  <v-container class="py-8 py-md-16">
    <v-card max-width="420" class="mx-auto pa-6" variant="outlined">
      <form novalidate @submit.prevent="onSubmit">
        <div class="mb-3">
          <label for="signup-email" class="d-block text-body-2 font-weight-bold mb-1">이메일</label>
          <div class="d-flex flex-wrap align-start ga-2">
            <div style="flex: 1 1 12rem; min-width: 12rem">
              <v-text-field
                id="signup-email"
                :ref="inputs.email"
                :model-value="values.email"
                placeholder="name@company.com"
                type="text"
                inputmode="email"
                variant="outlined"
                density="comfortable"
                hide-details
                :error="Boolean(emailMessage?.invalid)"
                :aria-invalid="Boolean(emailMessage?.invalid)"
                :aria-describedby="emailMessage ? 'signup-email-message' : undefined"
                @update:model-value="onInput('email', $event)"
              />
            </div>
            <v-btn
              type="button"
              variant="outlined"
              rounded="pill"
              color="grey-darken-4"
              height="48"
              class="flex-shrink-0 text-no-wrap"
              :loading="checking"
              :disabled="checking"
              @click="onCheckEmail"
            >
              중복 확인
            </v-btn>
          </div>
          <div aria-live="polite">
            <p
              v-if="emailMessage"
              id="signup-email-message"
              class="text-caption mt-1 mb-0"
              :class="emailMessage.isError ? 'text-error' : 'text-success'"
            >
              {{ emailMessage.text }}
            </p>
          </div>
        </div>

        <div class="mb-3">
          <label for="signup-password" class="d-block text-body-2 font-weight-bold mb-1">
            비밀번호
          </label>
          <v-text-field
            id="signup-password"
            :ref="inputs.password"
            :model-value="values.password"
            placeholder="비밀번호"
            type="password"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(errors.password)"
            :aria-invalid="Boolean(errors.password)"
            aria-describedby="signup-password-help"
            @update:model-value="onInput('password', $event)"
          />
          <p
            id="signup-password-help"
            class="text-caption mt-1 mb-0"
            :class="errors.password ? 'text-error' : 'text-medium-emphasis'"
          >
            {{ errors.password || PASSWORD_HINT }}
          </p>
        </div>

        <div class="mb-3">
          <label for="signup-password-confirm" class="d-block text-body-2 font-weight-bold mb-1">
            비밀번호 확인
          </label>
          <v-text-field
            id="signup-password-confirm"
            :ref="inputs.passwordConfirm"
            :model-value="values.passwordConfirm"
            placeholder="비밀번호 다시 입력"
            type="password"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(errors.passwordConfirm)"
            :aria-invalid="Boolean(errors.passwordConfirm)"
            :aria-describedby="errors.passwordConfirm ? 'signup-password-confirm-error' : undefined"
            @update:model-value="onInput('passwordConfirm', $event)"
            @blur="onPasswordConfirmBlur"
          />
          <p
            v-if="errors.passwordConfirm"
            id="signup-password-confirm-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ errors.passwordConfirm }}
          </p>
        </div>

        <div class="mb-3">
          <label for="signup-name" class="d-block text-body-2 font-weight-bold mb-1">이름</label>
          <v-text-field
            id="signup-name"
            :ref="inputs.name"
            :model-value="values.name"
            placeholder="예: 홍길동"
            type="text"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(errors.name)"
            :aria-invalid="Boolean(errors.name)"
            :aria-describedby="errors.name ? 'signup-name-error' : undefined"
            @update:model-value="onInput('name', $event)"
          />
          <p v-if="errors.name" id="signup-name-error" class="text-caption text-error mt-1 mb-0">
            {{ errors.name }}
          </p>
        </div>

        <div class="mb-4">
          <label for="signup-company-name" class="d-block text-body-2 font-weight-bold mb-1">
            회사명
          </label>
          <v-text-field
            id="signup-company-name"
            :ref="inputs.companyName"
            :model-value="values.companyName"
            placeholder="예: ○○소프트"
            type="text"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(errors.companyName)"
            :aria-invalid="Boolean(errors.companyName)"
            :aria-describedby="errors.companyName ? 'signup-company-name-error' : undefined"
            @update:model-value="onInput('companyName', $event)"
          />
          <p
            v-if="errors.companyName"
            id="signup-company-name-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ errors.companyName }}
          </p>
        </div>

        <v-btn
          type="submit"
          block
          rounded="pill"
          size="large"
          color="grey-darken-4"
          :disabled="checking"
        >
          가입하기
        </v-btn>
      </form>
    </v-card>
  </v-container>
</template>
