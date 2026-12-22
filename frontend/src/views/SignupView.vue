<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { checkEmail, signup } from '@/api/auth'
import AuthMochi from '@/components/auth/AuthMochi.vue'
import GoogleLoginButton from '@/components/auth/GoogleLoginButton.vue'
import NaverLoginButton from '@/components/auth/NaverLoginButton.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { useAuthStore } from '@/stores/auth'
import { googleClientId } from '@/utils/googleAuth'
import {
  COMPANY_NAME_MESSAGE,
  COMPANY_OR_CODE_MESSAGE,
  EMAIL_MESSAGE,
  INVITE_CODE_INVALID_MESSAGE,
  NAME_MESSAGE,
  PASSWORD_MESSAGE,
  PERSONAL_INVITE_MESSAGE,
  passwordErrorOnBlur,
  passwordErrorOnInput,
  SERVER_COMPANY_OR_CODE_MESSAGE,
  SERVER_EMAIL_MESSAGE,
  SERVER_PASSWORD_MESSAGE,
  SERVER_PERSONAL_INVITE_MESSAGE,
  TRADE_NAME_HELP,
  TRADE_NAME_MESSAGE,
  validateSignupCompanyName,
  validateSignupEmail,
  validateSignupInviteCode,
  validateSignupName,
  validateSignupPassword,
  validateSignupPasswordConfirm,
  validateSignupTradeName,
} from '@/utils/signupRules'

// 가입 화면 (FR-USER-01.6: 칸 5개·사전 검사, 01.7: 이메일 중복 확인, 01.8: 가입 제출, 01.9: 라우트·제목·로그인 링크,
// 07.12: 기업 대표 · 초대 코드 두 갈래, 07.13: 개인 갈래)
// 비밀번호 규칙 안내는 오류 문구와 같은 문장이다 (정한 것 23번)
const PASSWORD_HINT = PASSWORD_MESSAGE
const EMAIL_AVAILABLE = '사용할 수 있는 이메일입니다'
const EMAIL_TAKEN = '이미 가입된 이메일입니다'
const EMAIL_UNCHECKED = '이메일 중복 확인을 해 주십시오'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'
const FORM_INVALID = '입력한 내용을 다시 확인해 주십시오'
// 가입 뒤에는 회사 프로필로 보낸다. from=signup이면 저장한 뒤 내 조건으로 간다 (USER-01 정한 것 14번, USER-03 프론트 정한 것 33번)
const SUCCESS_PATH = '/company?from=signup'
// FR-USER-07.12: 초대 코드로 구성원이 되면 수정 폼 대신 보기 화면으로 보낸다 (대표만 저장할 수 있다)
const INVITE_SUCCESS_PATH = '/company'
const MODE_TABS = [
  { key: 'personal', label: '개인' },
  { key: 'owner', label: '기업 대표' },
  { key: 'invite', label: '초대 코드' },
]
const SUBTITLE = {
  personal: '회사 없이 개인 회원으로 가입합니다',
  owner: '새 회사를 등록하고 대표로 가입합니다',
  invite: '초대 코드로 회사에 구성원으로 가입합니다',
}

// 서버 400 message가 01.1 문구와 글자까지 같으면 그 칸 문구로 본다 (정한 것 18번).
// FR-MYPAGE-01.17: 이메일 · 비밀번호는 화면 글(하십시오체)과 서버 원문이 달라 서버 원문으로 비교하고, 칸에는 화면 글을 보인다
const SERVER_FIELD_BY_MESSAGE = {
  [SERVER_EMAIL_MESSAGE]: 'email',
  [SERVER_PASSWORD_MESSAGE]: 'password',
  [NAME_MESSAGE]: 'name',
  [COMPANY_NAME_MESSAGE]: 'companyName',
}
const FIELD_MESSAGE = {
  password: PASSWORD_MESSAGE,
  name: NAME_MESSAGE,
  companyName: COMPANY_NAME_MESSAGE,
}
// FR-USER-07.13: 개인 갈래에는 회사명 칸이 없어, 서버 회사명 길이 400은 상호 칸 문구가 된다
const SERVER_TRADE_NAME_FIELD = 'tradeName'

// 화면 순서. 첫 오류 칸 포커스도 이 순서다
const FIELD_KEYS = ['email', 'password', 'passwordConfirm', 'name']

const values = reactive({
  email: '',
  password: '',
  passwordConfirm: '',
  name: '',
  companyName: '',
  inviteCode: '',
  tradeName: '',
})
// 지금 고른 갈래. 칸마다 값은 각자 남는다
const mode = ref('owner')
// 마지막 칸은 갈래마다 다르다: 개인은 상호, 기업 대표는 회사명, 초대 코드는 초대 코드
const LAST_KEY = { personal: 'tradeName', owner: 'companyName', invite: 'inviteCode' }
const lastKey = computed(() => LAST_KEY[mode.value])
// 이메일 칸 오류는 문구 글자가 아니라 종류로 가른다: format(형식·서버 400) · unchecked(확인 안 함) · retry(다시 시도)
const emailError = ref(null)
const errors = reactive({
  password: '',
  passwordConfirm: '',
  name: '',
  companyName: '',
  inviteCode: '',
  tradeName: '',
})
const formError = ref('')
// 중복 확인 결과는 앞뒤 공백을 뺀 이메일 값에 묶인다 (정한 것 16번)
const emailCheck = reactive({ status: 'unchecked', email: '' })
const checking = ref(false)
const submitting = ref(false)
const route = useRoute()
// FR-USER-10.17: 구글 버튼이 있으면 네이버 버튼은 그 아래에 붙고, 없으면 네이버 버튼이 「또는」 줄을 그린다
const googleEnabled = googleClientId() !== null
const router = useRouter()
const auth = useAuthStore()
const inputs = {
  email: ref(null),
  password: ref(null),
  passwordConfirm: ref(null),
  name: ref(null),
  companyName: ref(null),
  inviteCode: ref(null),
  tradeName: ref(null),
}

// redirect는 문자열 하나일 때만 쓴다 (빈 값·배열은 없는 것으로 본다). 내부 경로인지는 로그인 화면이 본다 (정한 것 22번)
const redirect = computed(() => {
  const value = route.query.redirect
  return typeof value === 'string' && value !== '' ? value : null
})

const loginTo = computed(() =>
  redirect.value === null ? '/login' : { path: '/login', query: { redirect: redirect.value } },
)

const checks = {
  email: () => validateSignupEmail(values.email),
  password: () => validateSignupPassword(values.password),
  passwordConfirm: () => validateSignupPasswordConfirm(values.password, values.passwordConfirm),
  name: () => validateSignupName(values.name),
  companyName: () => validateSignupCompanyName(values.companyName),
  inviteCode: () => validateSignupInviteCode(values.inviteCode),
  tradeName: () => validateSignupTradeName(values.tradeName),
}

// 보내는 중에는 갈래를 못 바꾼다. 바꾸면 마지막 칸들의 오류와 폼 오류를 지운다
function onModeChange(key) {
  if (submitting.value) return
  mode.value = key
  errors.companyName = ''
  errors.inviteCode = ''
  errors.tradeName = ''
  formError.value = ''
}

// 이메일 칸 아래 문구는 하나다. 오류(형식·다시 시도·사용 불가)가 결과(사용 가능)보다 먼저 (정한 것 19번)
const emailMessage = computed(() => {
  // invalid: 칸 값이 문제일 때만 true. 「다시 시도」는 문구만 오류 색이고 칸은 잘못된 값이 아니다 (aria-invalid false)
  if (emailError.value) {
    const { kind, text } = emailError.value
    return { text, isError: true, invalid: kind !== 'retry' }
  }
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
  if (key === 'email') emailError.value = null
  else errors[key] = key === 'password' ? passwordErrorOnInput(value, errors.password) : ''
  if (key === 'email' && value.trim() !== emailCheck.email) resetEmailCheck()
  // 비밀번호를 고치면 확인 칸 오류도 지운다
  if (key === 'password') errors.passwordConfirm = ''
}

function onPasswordBlur() {
  errors.password = passwordErrorOnBlur(values.password, errors.password)
}

function onPasswordConfirmBlur() {
  errors.passwordConfirm = checks.passwordConfirm() ?? ''
}

async function onCheckEmail() {
  if (checking.value || submitting.value) return
  emailError.value = null
  resetEmailCheck()
  const problem = checks.email()
  if (problem) {
    emailError.value = { kind: 'format', text: problem }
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
  if (outcome === 'invalid') emailError.value = { kind: 'format', text: EMAIL_MESSAGE }
  else if (outcome === 'failed') emailError.value = { kind: 'retry', text: TRY_LATER }
  else {
    emailCheck.status = outcome
    emailCheck.email = requested
  }
}

// 서버 실패를 화면에 옮긴다 (정한 것 18번). 알 수 없는 실패는 폼 오류 「다시 시도」
function showFieldError(field, text) {
  errors[field] = text
  inputs[field].value?.focus()
}

function showFailure(error) {
  const invalidInput = error?.status === 400 && error?.code === 'INVALID_INPUT'
  const field = invalidInput ? SERVER_FIELD_BY_MESSAGE[error.message] : undefined
  if (field === 'email') {
    emailError.value = { kind: 'format', text: EMAIL_MESSAGE }
    inputs.email.value?.focus()
  } else if (field === 'companyName' && mode.value === 'personal') {
    showFieldError(SERVER_TRADE_NAME_FIELD, TRADE_NAME_MESSAGE)
  } else if (field === 'companyName' && mode.value === 'invite') {
    // FR-USER-07.27 초대 코드 갈래에는 회사명 칸이 없어 공통 오류 자리에 보인다
    formError.value = FORM_INVALID
  } else if (field) {
    showFieldError(field, FIELD_MESSAGE[field])
  } else if (
    mode.value === 'invite' &&
    error?.status === 400 &&
    error?.code === 'INVITE_CODE_INVALID'
  ) {
    showFieldError('inviteCode', INVITE_CODE_INVALID_MESSAGE)
  } else if (
    mode.value !== 'personal' &&
    invalidInput &&
    error.message === SERVER_COMPANY_OR_CODE_MESSAGE
  ) {
    showFieldError(lastKey.value, COMPANY_OR_CODE_MESSAGE)
  } else if (
    mode.value === 'invite' &&
    invalidInput &&
    error.message === SERVER_PERSONAL_INVITE_MESSAGE
  ) {
    showFieldError('inviteCode', PERSONAL_INVITE_MESSAGE)
  } else if (error?.status === 409 && error?.code === 'EMAIL_ALREADY_EXISTS') {
    emailCheck.status = 'taken'
    emailCheck.email = values.email.trim()
    inputs.email.value?.focus()
  } else if (error?.status === 400 || error?.status === 409) {
    formError.value = FORM_INVALID
  } else {
    formError.value = TRY_LATER
  }
}

// 갈래마다 본문이 다르다. 개인은 상호가 있을 때만 companyName을 보내고 inviteCode는 보내지 않는다
function buildBody(base) {
  if (mode.value === 'invite') {
    return { ...base, memberType: 'COMPANY', inviteCode: values.inviteCode.trim() }
  }
  if (mode.value === 'personal') {
    const tradeName = values.tradeName.trim()
    return tradeName === ''
      ? { ...base, memberType: 'PERSONAL' }
      : { ...base, memberType: 'PERSONAL', companyName: tradeName }
  }
  return { ...base, companyName: values.companyName.trim() }
}

async function onSubmit() {
  if (checking.value || submitting.value) return
  formError.value = ''
  emailError.value = null
  for (const key of Object.keys(errors)) errors[key] = ''

  // 이메일은 형식 → 중복 확인 상태 순서로 하나만 본다 (정한 것 15·19번)
  const emailProblem = checks.email()
  if (emailProblem) emailError.value = { kind: 'format', text: emailProblem }
  else if (emailCheck.status === 'unchecked') {
    emailError.value = { kind: 'unchecked', text: EMAIL_UNCHECKED }
  }
  const fieldKeys = [...FIELD_KEYS, lastKey.value]
  for (const key of fieldKeys.slice(1)) errors[key] = checks[key]() ?? ''
  const firstInvalid = fieldKeys.find((key) =>
    key === 'email' ? emailMessage.value?.invalid : errors[key],
  )
  if (firstInvalid) {
    inputs[firstInvalid].value?.focus()
    return
  }

  submitting.value = true
  try {
    const base = { email: values.email.trim(), password: values.password, name: values.name.trim() }
    const joinByCode = mode.value === 'invite'
    const result = await signup(buildBody(base))
    auth.setLogin(result)
    // 성공하면 이동할 때까지 막힘을 풀지 않는다
    await router.replace(joinByCode ? INVITE_SUCCESS_PATH : SUCCESS_PATH)
  } catch (error) {
    submitting.value = false
    showFailure(error)
  }
}
</script>

<template>
  <div class="ui-auth ui-auth--glow">
    <v-card max-width="500" variant="flat" class="ui-auth__card">
      <h1 class="ui-auth__title mb-2">회원가입</h1>
      <p class="text-body-2 text-medium-emphasis mb-4">{{ SUBTITLE[mode] }}</p>

      <form novalidate @submit.prevent="onSubmit">
        <UiTabs
          class="mb-4"
          label="가입 방법"
          :tabs="MODE_TABS"
          :model-value="mode"
          @update:model-value="onModeChange"
        />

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
                :readonly="submitting"
                :error="Boolean(emailMessage?.invalid)"
                :aria-invalid="Boolean(emailMessage?.invalid)"
                :aria-describedby="emailMessage ? 'signup-email-message' : undefined"
                @update:model-value="onInput('email', $event)"
              />
            </div>
            <v-btn
              type="button"
              variant="outlined"
              color="grey-darken-4"
              height="48"
              class="flex-shrink-0 text-no-wrap"
              :loading="checking"
              :disabled="checking || submitting"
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
            :readonly="submitting"
            :error="Boolean(errors.password)"
            :aria-invalid="Boolean(errors.password)"
            aria-describedby="signup-password-help"
            @update:model-value="onInput('password', $event)"
            @blur="onPasswordBlur"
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
            :readonly="submitting"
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
            :readonly="submitting"
            :error="Boolean(errors.name)"
            :aria-invalid="Boolean(errors.name)"
            :aria-describedby="errors.name ? 'signup-name-error' : undefined"
            @update:model-value="onInput('name', $event)"
          />
          <p v-if="errors.name" id="signup-name-error" class="text-caption text-error mt-1 mb-0">
            {{ errors.name }}
          </p>
        </div>

        <div v-if="mode === 'personal'" class="mb-4">
          <label for="signup-trade-name" class="d-block text-body-2 font-weight-bold mb-1">
            상호 (선택)
          </label>
          <v-text-field
            id="signup-trade-name"
            :ref="inputs.tradeName"
            :model-value="values.tradeName"
            placeholder="예: ○○디자인"
            type="text"
            variant="outlined"
            density="comfortable"
            hide-details
            :readonly="submitting"
            :error="Boolean(errors.tradeName)"
            :aria-invalid="Boolean(errors.tradeName)"
            aria-describedby="signup-trade-name-help"
            @update:model-value="onInput('tradeName', $event)"
          />
          <p
            id="signup-trade-name-help"
            class="text-caption mt-1 mb-0"
            :class="errors.tradeName ? 'text-error' : 'text-medium-emphasis'"
          >
            {{ errors.tradeName || TRADE_NAME_HELP }}
          </p>
        </div>

        <div v-else-if="mode === 'owner'" class="mb-4">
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
            :readonly="submitting"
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

        <div v-else class="mb-4">
          <label for="signup-invite-code" class="d-block text-body-2 font-weight-bold mb-1">
            초대 코드
          </label>
          <v-text-field
            id="signup-invite-code"
            :ref="inputs.inviteCode"
            :model-value="values.inviteCode"
            placeholder="대표에게 받은 8자리 코드"
            type="text"
            autocomplete="off"
            autocapitalize="characters"
            spellcheck="false"
            variant="outlined"
            density="comfortable"
            hide-details
            :readonly="submitting"
            :error="Boolean(errors.inviteCode)"
            :aria-invalid="Boolean(errors.inviteCode)"
            :aria-describedby="errors.inviteCode ? 'signup-invite-code-error' : undefined"
            @update:model-value="onInput('inviteCode', $event)"
          />
          <p
            v-if="errors.inviteCode"
            id="signup-invite-code-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ errors.inviteCode }}
          </p>
        </div>

        <p v-if="formError" role="alert" class="text-body-2 text-error mb-2">{{ formError }}</p>

        <v-btn
          type="submit"
          block
          class="ui-auth__submit"
          color="grey-darken-4"
          :loading="submitting"
          :disabled="checking || submitting"
        >
          가입하기
        </v-btn>
      </form>

      <!-- FR-USER-10.7: 구글로 가입. 처음 온 사람은 돌아오는 화면에서 이름 · 회사명을 받는다 -->
      <GoogleLoginButton :redirect="redirect" />
      <!-- FR-USER-10.17: 네이버 버튼. 구글 버튼이 없을 때만 「또는」 줄을 그린다 -->
      <NaverLoginButton :redirect="redirect" :divider="!googleEnabled" />

      <p class="text-body-2 text-medium-emphasis text-center mt-4 mb-0">
        이미 계정이 있으십니까?
        <router-link :to="loginTo" class="font-weight-bold text-high-emphasis">로그인</router-link>
      </p>
    </v-card>
    <AuthMochi />
  </div>
</template>
