<script setup>
// 소셜 로그인에서 돌아오는 공용 화면 (FR-USER-10.19, 10.8 · 10.16의 구글 화면에서 뗐다). provider 설정값(provider prop)을 받아 그린다.
// 열리면 주소의 code · state · error를 읽고 주소에서 지운 뒤, 저장해 둔 state와 비교해 맞을 때만 서버에 code를 한 번 보낸다.
// 서버 응답 다섯 가지: LOGGED_IN(로그인) · SIGNUP_REQUIRED(이름 · 회사명 받아 가입) · PASSWORD_REQUIRED(비밀번호로 잇기) · WITHDRAWN(다시 가입 날짜)
// · OTHER_PROVIDER(다른 방법으로 가입한 계정, FR-USER-10.16).
// 확인표(ticket)는 이 화면의 메모리에만 둔다. 새로고침하면 저장 값이 없어 그 서비스 로그인부터 다시 한다.
//
// provider 설정값 (구글은 components/auth/googleCallbackProvider.js)
// - key: 로그인 화면으로 보낼 쿼리 이름(/login?<key>=canceled|failed)이자 요소 id · testid 접두사
// - name: 문구의 서비스 이름
// - codePrefix: 오류 코드 앞머리. <P>_AUTH_FAILED · <P>_ACCOUNT_CONFLICT · <P>_UNAVAILABLE · INVALID_<P>_TICKET 문구를 여기서 만든다
// - codeMessages: 그 provider만의 오류 코드 문구
// - callbackPath: 돌아오는 주소 · takeAuth(): 저장 값을 한 번 꺼낸다 (없거나 깨졌으면 null)
// - login(code, saved): 로그인 요청 (요청 키가 provider마다 다르다) · signup(body) · link(body)
// - retryButton: 오류 화면의 다시 시도 버튼 { component, label } (component는 redirect · label · divider를 받는다)
// - otherProviders: OTHER_PROVIDER의 provider 값별 안내 { title, body, button? }. 없는 값이면 일반 문구
import { nextTick, onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import { formatRejoinDate } from '@/utils/dateText'
import { firstValue } from '@/utils/searchQuery'
import {
  COMPANY_NAME_MESSAGE,
  NAME_MESSAGE,
  validateSignupCompanyName,
  validateSignupName,
} from '@/utils/signupRules'

const props = defineProps({
  provider: { type: Object, required: true },
})
// 설정값은 화면이 열린 동안 바뀌지 않는다
const p = props.provider

const DEFAULT_PATH = '/'
// 가입 뒤는 회원가입과 같다 (USER-01 정한 것 14번)
const SIGNUP_SUCCESS_PATH = '/company?from=signup'
const LOGIN_FAILED = `${p.name} 로그인에 실패했습니다. 다시 시도해 주십시오`
const TICKET_EXPIRED = `시간이 지났습니다. ${p.name} 로그인을 다시 해 주십시오`
const TRY_LATER = '잠시 후 다시 시도해 주십시오'
const FORM_INVALID = '입력한 내용을 다시 확인해 주십시오'
const PASSWORD_EMPTY = '비밀번호를 입력해 주십시오'
const PASSWORD_WRONG = '비밀번호가 맞지 않습니다'
const REJOIN_AFTER_30_DAYS = '탈퇴하고 30일 뒤부터 같은 이메일로 다시 가입할 수 있습니다'
// 다른 방법으로 가입한 계정 안내 (FR-USER-10.16). provider 값이 설정값 otherProviders에 없으면 일반 문구
const OTHER_PROVIDER_DEFAULT = {
  title: '다른 방법으로 가입한 계정입니다',
  body: '처음 가입한 방법으로 로그인해 주십시오',
}
// 서버 code별 화면 문구 (정한 것 8번). 서버 message(「~요」)는 화면에 쓰지 않는다
const TICKET_CODE = `INVALID_${p.codePrefix}_TICKET`
const CONFLICT_CODE = `${p.codePrefix}_ACCOUNT_CONFLICT`
const CODE_MESSAGES = {
  [`${p.codePrefix}_AUTH_FAILED`]: LOGIN_FAILED,
  ...p.codeMessages,
  [CONFLICT_CODE]: `이미 다른 ${p.name} 계정이 연결된 회원입니다`,
  [`${p.codePrefix}_UNAVAILABLE`]: `${p.name}에 연결하지 못했습니다. 잠시 후 다시 시도해 주십시오`,
  [TICKET_CODE]: TICKET_EXPIRED,
}
// 요소 id · testid는 key를 앞에 붙인다 (예: google-signup-name)
const id = (name) => `${p.key}-${name}`
// 가입 400의 서버 message가 회원가입 칸 문구와 같으면 그 칸에 보인다 (USER-01 정한 것 18번과 같다)
const FIELD_BY_MESSAGE = { [NAME_MESSAGE]: 'name', [COMPANY_NAME_MESSAGE]: 'companyName' }
const FIELD_MESSAGE = { name: NAME_MESSAGE, companyName: COMPANY_NAME_MESSAGE }

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 'loading' | 'signup' | 'link' | 'withdrawn' | 'other-provider' | 'error'
const phase = ref('loading')
const errorMessage = ref('')
const email = ref('')
const rejoinNotice = ref(REJOIN_AFTER_30_DAYS)
const otherProvider = ref(OTHER_PROVIDER_DEFAULT)
const loginTarget = ref('/login')
const formError = ref('')
const submitting = ref(false)
const values = reactive({ name: '', companyName: '' })
const errors = reactive({ name: '', companyName: '' })
const password = ref('')
const passwordError = ref('')
const heading = ref(null)
const inputs = { name: ref(null), companyName: ref(null), password: ref(null) }

// 메모리에만 두는 값 (반응형일 필요 없음)
let ticket = null
let redirectAfter = null
let alive = true
onBeforeUnmount(() => {
  alive = false
})

async function showPhase(next) {
  phase.value = next
  await nextTick()
  heading.value?.focus()
}

function showError(message) {
  errorMessage.value = message
  showPhase('error')
}

function goLogin(kind) {
  const query = { [p.key]: kind }
  if (redirectAfter !== null) query.redirect = redirectAfter
  return router.replace({ path: '/login', query })
}

async function finishLogin(result) {
  auth.setLogin({ accessToken: result.accessToken, member: result.member })
  if (alive) await router.replace(redirectAfter ?? DEFAULT_PATH)
}

async function start() {
  const code = firstValue(route.query, 'code')
  const state = firstValue(route.query, 'state')
  const error = firstValue(route.query, 'error')
  const saved = p.takeAuth()
  redirectAfter = saved?.redirect ?? null
  // code가 주소창 · 방문 기록에 남지 않게 먼저 지운다
  await router.replace({ path: p.callbackPath })

  if (error !== undefined) return goLogin(error === 'access_denied' ? 'canceled' : 'failed')
  const valid = saved !== null && typeof code === 'string' && code !== '' && state === saved.state
  if (!valid) return goLogin('failed')

  let result
  try {
    result = await p.login(code, saved)
  } catch (failure) {
    if (!alive) return
    const message = failure?.code === 'INVALID_INPUT' ? LOGIN_FAILED : CODE_MESSAGES[failure?.code]
    return showError(message ?? TRY_LATER)
  }
  if (!alive) return

  if (result?.status === 'LOGGED_IN') return finishLogin(result)
  if (result?.status === 'SIGNUP_REQUIRED') {
    ticket = result.ticket
    email.value = result.email ?? ''
    values.name = result.name ?? ''
    return showPhase('signup')
  }
  if (result?.status === 'PASSWORD_REQUIRED') {
    ticket = result.ticket
    email.value = result.email ?? ''
    return showPhase('link')
  }
  if (result?.status === 'WITHDRAWN') {
    const date = formatRejoinDate(result.rejoinableOn)
    rejoinNotice.value =
      date === null ? REJOIN_AFTER_30_DAYS : `${date}부터 같은 이메일로 다시 가입할 수 있습니다`
    return showPhase('withdrawn')
  }
  if (result?.status === 'OTHER_PROVIDER') {
    otherProvider.value = Object.hasOwn(p.otherProviders ?? {}, result.provider)
      ? p.otherProviders[result.provider]
      : OTHER_PROVIDER_DEFAULT
    loginTarget.value =
      redirectAfter === null ? '/login' : { path: '/login', query: { redirect: redirectAfter } }
    return showPhase('other-provider')
  }
  showError(TRY_LATER)
}

function onFieldInput(key, value) {
  values[key] = value
  errors[key] = ''
}

function onPasswordInput(value) {
  password.value = value
  passwordError.value = ''
}

// 확인표 · 계정 충돌 · 이미 가입된 이메일은 이 화면에서 다시 보낼 수 없어 오류 화면으로 바꾼다
function showTicketFailure(failure) {
  if (failure?.code === TICKET_CODE || failure?.code === CONFLICT_CODE) {
    showError(CODE_MESSAGES[failure.code])
    return true
  }
  return false
}

async function onSignup() {
  if (submitting.value) return
  formError.value = ''
  errors.name = validateSignupName(values.name) ?? ''
  errors.companyName = validateSignupCompanyName(values.companyName) ?? ''
  const first = ['name', 'companyName'].find((key) => errors[key])
  if (first) return inputs[first].value?.focus()

  submitting.value = true
  try {
    const result = await p.signup({
      ticket,
      name: values.name,
      companyName: values.companyName,
    })
    auth.setLogin({ accessToken: result.accessToken, member: result.member })
    if (alive) await router.replace(SIGNUP_SUCCESS_PATH)
  } catch (failure) {
    if (!alive || showTicketFailure(failure)) return
    const field =
      failure?.status === 400 && failure?.code === 'INVALID_INPUT'
        ? FIELD_BY_MESSAGE[failure.message]
        : undefined
    if (field) {
      errors[field] = FIELD_MESSAGE[field]
      inputs[field].value?.focus()
    } else if (failure?.code === 'EMAIL_ALREADY_EXISTS') {
      showError(`이미 가입된 이메일입니다. 다시 ${p.name} 로그인을 해 주십시오`)
    } else {
      formError.value = failure?.status === 400 ? FORM_INVALID : TRY_LATER
    }
  } finally {
    submitting.value = false
  }
}

async function onLink() {
  if (submitting.value) return
  formError.value = ''
  passwordError.value = password.value === '' ? PASSWORD_EMPTY : ''
  if (passwordError.value) return inputs.password.value?.focus()

  submitting.value = true
  try {
    const result = await p.link({ ticket, password: password.value })
    password.value = ''
    await finishLogin(result)
  } catch (failure) {
    if (!alive || showTicketFailure(failure)) return
    if (failure?.status === 401) {
      passwordError.value = PASSWORD_WRONG
      password.value = ''
      inputs.password.value?.focus()
    } else if (failure?.status === 400 && failure?.code === 'INVALID_INPUT') {
      passwordError.value = PASSWORD_EMPTY
      inputs.password.value?.focus()
    } else {
      formError.value = TRY_LATER
    }
  } finally {
    submitting.value = false
  }
}

start()
</script>

<template>
  <div class="ui-auth">
    <v-card max-width="500" variant="flat" class="ui-auth__card">
      <template v-if="phase === 'loading'">
        <h1 class="ui-auth__title mb-4">{{ p.name }} 로그인</h1>
        <p role="status" class="d-flex align-center ga-2 text-body-2 mb-0">
          <v-progress-circular indeterminate size="18" width="2" aria-hidden="true" />
          {{ p.name }} 계정을 확인하는 중입니다
        </p>
      </template>

      <template v-else-if="phase === 'signup'">
        <h1 ref="heading" tabindex="-1" class="ui-auth__title mb-2">회원가입</h1>
        <p class="text-body-2 text-medium-emphasis mb-4">
          {{ p.name }} 계정으로 새 회사를 등록하고 대표로 가입합니다
        </p>
        <p class="text-body-2 mb-4" :data-testid="id('email')">
          <span class="font-weight-bold mr-2">이메일</span>{{ email }}
        </p>
        <form novalidate @submit.prevent="onSignup">
          <div class="mb-3">
            <label :for="id('signup-name')" class="d-block text-body-2 font-weight-bold mb-1">
              이름
            </label>
            <v-text-field
              :id="id('signup-name')"
              :ref="inputs.name"
              :model-value="values.name"
              autocomplete="name"
              variant="outlined"
              density="comfortable"
              hide-details
              :readonly="submitting"
              :error="Boolean(errors.name)"
              :aria-invalid="Boolean(errors.name)"
              :aria-describedby="errors.name ? id('signup-name-error') : undefined"
              @update:model-value="onFieldInput('name', $event)"
            />
            <p
              v-if="errors.name"
              :id="id('signup-name-error')"
              class="text-caption text-error mt-1 mb-0"
            >
              {{ errors.name }}
            </p>
          </div>
          <div class="mb-3">
            <label :for="id('signup-company')" class="d-block text-body-2 font-weight-bold mb-1">
              회사명
            </label>
            <v-text-field
              :id="id('signup-company')"
              :ref="inputs.companyName"
              :model-value="values.companyName"
              autocomplete="organization"
              variant="outlined"
              density="comfortable"
              hide-details
              :readonly="submitting"
              :error="Boolean(errors.companyName)"
              :aria-invalid="Boolean(errors.companyName)"
              :aria-describedby="errors.companyName ? id('signup-company-error') : undefined"
              @update:model-value="onFieldInput('companyName', $event)"
            />
            <p
              v-if="errors.companyName"
              :id="id('signup-company-error')"
              class="text-caption text-error mt-1 mb-0"
            >
              {{ errors.companyName }}
            </p>
          </div>
          <p v-if="formError" role="alert" class="text-body-2 text-error mb-2">{{ formError }}</p>
          <v-btn
            type="submit"
            block
            class="ui-auth__submit"
            color="grey-darken-4"
            :loading="submitting"
            :disabled="submitting"
          >
            가입하기
          </v-btn>
        </form>
      </template>

      <template v-else-if="phase === 'link'">
        <h1 ref="heading" tabindex="-1" class="ui-auth__title mb-2">{{ p.name }} 계정 연결</h1>
        <p class="text-body-2 mb-4">
          이미 가입한 이메일입니다. 비밀번호를 한 번 입력하면 {{ p.name }} 로그인과 연결됩니다
        </p>
        <p class="text-body-2 mb-4" :data-testid="id('email')">
          <span class="font-weight-bold mr-2">이메일</span>{{ email }}
        </p>
        <form novalidate @submit.prevent="onLink">
          <div class="mb-3">
            <label :for="id('link-password')" class="d-block text-body-2 font-weight-bold mb-1">
              비밀번호
            </label>
            <v-text-field
              :id="id('link-password')"
              :ref="inputs.password"
              :model-value="password"
              placeholder="비밀번호"
              type="password"
              autocomplete="current-password"
              variant="outlined"
              density="comfortable"
              hide-details
              :readonly="submitting"
              :error="Boolean(passwordError)"
              :aria-invalid="Boolean(passwordError)"
              :aria-describedby="passwordError ? id('link-password-error') : undefined"
              @update:model-value="onPasswordInput"
            />
            <p
              v-if="passwordError"
              :id="id('link-password-error')"
              class="text-caption text-error mt-1 mb-0"
            >
              {{ passwordError }}
            </p>
          </div>
          <p v-if="formError" role="alert" class="text-body-2 text-error mb-2">{{ formError }}</p>
          <v-btn
            type="submit"
            block
            class="ui-auth__submit"
            color="grey-darken-4"
            :loading="submitting"
            :disabled="submitting"
          >
            연결하고 로그인
          </v-btn>
        </form>
      </template>

      <template v-else-if="phase === 'withdrawn'">
        <h1 ref="heading" tabindex="-1" class="ui-auth__title mb-2">탈퇴한 계정입니다</h1>
        <p class="text-body-2 mb-6" :data-testid="id('rejoin')">{{ rejoinNotice }}</p>
        <v-btn block class="ui-auth__submit" color="grey-darken-4" variant="flat" to="/">
          홈으로
        </v-btn>
      </template>

      <template v-else-if="phase === 'other-provider'">
        <h1 ref="heading" tabindex="-1" class="ui-auth__title mb-2">{{ otherProvider.title }}</h1>
        <p class="text-body-2 mb-6">{{ otherProvider.body }}</p>
        <component
          :is="otherProvider.button.component"
          v-if="otherProvider.button"
          :redirect="redirectAfter"
          :label="otherProvider.button.label"
          :divider="false"
          class="mb-3"
        />
        <v-btn block class="ui-auth__submit" color="grey-darken-4" variant="flat" :to="loginTarget">
          로그인 화면으로
        </v-btn>
      </template>

      <template v-else>
        <h1 ref="heading" tabindex="-1" class="ui-auth__title mb-2">{{ p.name }} 로그인</h1>
        <p role="alert" class="text-body-2 text-error mb-2" :data-testid="id('error')">
          {{ errorMessage }}
        </p>
        <component
          :is="p.retryButton.component"
          :redirect="redirectAfter"
          :label="p.retryButton.label"
          :divider="false"
        />
        <p class="text-body-2 text-center mt-4 mb-0">
          <router-link to="/login" class="font-weight-bold text-high-emphasis"
            >로그인 화면으로</router-link
          >
        </p>
      </template>
    </v-card>
  </div>
</template>
