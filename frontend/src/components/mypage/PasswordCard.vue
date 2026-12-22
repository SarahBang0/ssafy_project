<script setup>
// FR-USER-05.10 마이페이지 「비밀번호 변경」 카드. 칸 3개 검사와 변경 요청(changePassword)은 이 카드가 갖는다.
// 성공해도 스토어 member·Access는 그대로라 화면에 올릴 이벤트가 없다. 카드 안에 성공 문구만 보인다.
// 새 비밀번호·확인 검사와 문구는 가입과 같다 (utils/signupRules). 비밀번호는 가공하지 않고 보낸다.
import { reactive, ref } from 'vue'

import { changePassword } from '@/api/members'
import PasswordField from '@/components/mypage/PasswordField.vue'
import { useAuthStore } from '@/stores/auth'
import {
  PASSWORD_MESSAGE,
  passwordErrorOnBlur,
  passwordErrorOnInput,
  validateSignupPassword,
  validateSignupPasswordConfirm,
} from '@/utils/signupRules'

const CURRENT_EMPTY = '현재 비밀번호를 입력해 주십시오'
const CURRENT_WRONG = '현재 비밀번호가 맞지 않습니다'
const SAME_AS_CURRENT = '현재 비밀번호와 다른 비밀번호를 입력해 주십시오'
const SUCCESS = '비밀번호를 바꿨습니다. 다른 기기에서는 다시 로그인해야 합니다'
const FORM_INVALID = '입력한 내용을 다시 확인해 주십시오'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

// 화면 순서. 첫 오류 칸 포커스도 이 순서다
const FIELD_KEYS = ['current', 'next', 'confirm']

const auth = useAuthStore()

const values = reactive({ current: '', next: '', confirm: '' })
const errors = reactive({ current: '', next: '', confirm: '' })
const formError = ref('')
const success = ref(false)
const saving = ref(false)
const inputs = { current: ref(null), next: ref(null), confirm: ref(null) }

const checks = {
  // 현재 비밀번호는 규칙을 보지 않는다. 비었는지만 보고 맞는지는 서버가 본다.
  current: () => (values.current === '' ? CURRENT_EMPTY : null),
  next: () =>
    validateSignupPassword(values.next) ??
    (values.next === values.current ? SAME_AS_CURRENT : null),
  confirm: () => validateSignupPasswordConfirm(values.next, values.confirm),
}

function onInput(key, value) {
  values[key] = value
  errors[key] = key === 'next' ? passwordErrorOnInput(value, errors.next) : ''
  success.value = false
  // 새 비밀번호를 고치면 확인 칸 오류도 지운다
  if (key === 'next') errors.confirm = ''
}

function onNextBlur() {
  errors.next = passwordErrorOnBlur(values.next, errors.next)
}

function onConfirmBlur() {
  errors.confirm = checks.confirm() ?? ''
}

function showFailure(error) {
  if (error?.status === 400 && error?.code === 'INVALID_CURRENT_PASSWORD') {
    errors.current = CURRENT_WRONG
    values.current = ''
    inputs.current.value?.focus()
  } else if (error?.status === 400 && error?.code === 'INVALID_INPUT') {
    formError.value = FORM_INVALID
  } else {
    formError.value = TRY_LATER
  }
}

async function onSubmit() {
  if (saving.value) return
  formError.value = ''
  success.value = false
  for (const key of FIELD_KEYS) errors[key] = checks[key]() ?? ''
  const firstInvalid = FIELD_KEYS.find((key) => errors[key])
  if (firstInvalid) {
    inputs[firstInvalid].value?.focus()
    return
  }

  saving.value = true
  try {
    await changePassword({ currentPassword: values.current, newPassword: values.next })
    for (const key of FIELD_KEYS) values[key] = ''
    success.value = true
  } catch (error) {
    // 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다. 그 경우(로그인 상태가 빔)는 문구를 띄우지 않는다.
    // 재발급은 됐는데 다시 보낸 요청이 또 401이면 로그인 상태가 그대로라 인터셉터가 보내지 않는다. 이때는 일반 실패와 같이 보인다.
    if (error?.status === 401 && !auth.isLoggedIn) return
    showFailure(error)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <v-card data-testid="mypage-card-password" variant="flat" class="mypage-section mb-10">
    <h2 class="mypage-section__title mb-3">비밀번호 변경</h2>
    <form novalidate class="password-card__form" @submit.prevent="onSubmit">
      <PasswordField
        id="password-current"
        :ref="inputs.current"
        :model-value="values.current"
        label="현재 비밀번호"
        placeholder="현재 비밀번호"
        autocomplete="current-password"
        row
        :readonly="saving"
        :error="errors.current"
        @update:model-value="onInput('current', $event)"
      />
      <PasswordField
        id="password-new"
        :ref="inputs.next"
        :model-value="values.next"
        label="새 비밀번호"
        placeholder="새 비밀번호"
        autocomplete="new-password"
        row
        :readonly="saving"
        :error="errors.next"
        :hint="PASSWORD_MESSAGE"
        @update:model-value="onInput('next', $event)"
        @blur="onNextBlur"
      />
      <PasswordField
        id="password-confirm"
        :ref="inputs.confirm"
        :model-value="values.confirm"
        label="새 비밀번호 확인"
        placeholder="새 비밀번호 다시 입력"
        autocomplete="new-password"
        row
        :readonly="saving"
        :error="errors.confirm"
        @update:model-value="onInput('confirm', $event)"
        @blur="onConfirmBlur"
      />

      <p v-if="formError" role="alert" class="text-body-2 text-error mt-3 mb-0">{{ formError }}</p>
      <p v-if="success" role="status" class="text-body-2 text-success mt-3 mb-0">{{ SUCCESS }}</p>

      <div class="d-flex justify-end mt-4">
        <v-btn
          type="submit"
          color="grey-darken-4"
          variant="flat"
          :loading="saving"
          :disabled="saving"
        >
          변경
        </v-btn>
      </div>
    </form>
  </v-card>
</template>

<style scoped>
/* 디자인 시안 v2 E6 377:8813 (FR-USER-03.16): 카드 테두리 없이 제목 + 굵은 윗선 아래 칸 */
.mypage-section {
  padding: 0;
  overflow: visible;
  background: transparent !important;
}

.mypage-section__title {
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
}

/* FR-USER-05.12 (디자이너 검수 2차): 내 정보와 같은 표 — 굵은 윗선 아래 「이름 칸 | 입력 칸」 줄 */
.password-card__form {
  border-top: 1px solid var(--line);
}
</style>
