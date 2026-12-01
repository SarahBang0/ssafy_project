<script setup>
import { reactive, ref } from 'vue'

import {
  PASSWORD_MESSAGE,
  validateSignupCompanyName,
  validateSignupEmail,
  validateSignupName,
  validateSignupPassword,
  validateSignupPasswordConfirm,
} from '@/utils/signupRules'

// 가입 화면 (FR-USER-01.6: 칸 5개·사전 검사. 중복 확인·가입 요청·라우트는 뒤 세부)
// 비밀번호 규칙 안내는 오류 문구와 같은 문장이다 (정한 것 23번)
const PASSWORD_HINT = PASSWORD_MESSAGE

// 화면 순서. 첫 오류 칸 포커스도 이 순서다
const FIELD_KEYS = ['email', 'password', 'passwordConfirm', 'name', 'companyName']

const values = reactive({ email: '', password: '', passwordConfirm: '', name: '', companyName: '' })
const errors = reactive({ email: '', password: '', passwordConfirm: '', name: '', companyName: '' })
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

function onInput(key, value) {
  values[key] = value
  errors[key] = ''
  // 비밀번호를 고치면 확인 칸 오류도 지운다
  if (key === 'password') errors.passwordConfirm = ''
}

function onPasswordConfirmBlur() {
  errors.passwordConfirm = checks.passwordConfirm() ?? ''
}

function onSubmit() {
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
            :error="Boolean(errors.email)"
            :aria-invalid="Boolean(errors.email)"
            :aria-describedby="errors.email ? 'signup-email-error' : undefined"
            @update:model-value="onInput('email', $event)"
          />
          <p v-if="errors.email" id="signup-email-error" class="text-caption text-error mt-1 mb-0">
            {{ errors.email }}
          </p>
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

        <v-btn type="submit" block rounded="pill" size="large" color="grey-darken-4">
          가입하기
        </v-btn>
      </form>
    </v-card>
  </v-container>
</template>
