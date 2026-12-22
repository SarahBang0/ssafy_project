<script setup>
// FR-USER-05.11 마이페이지 「회원 탈퇴」 카드. 확인은 한 단계: 「탈퇴하기」 → 확인 창(안내·비밀번호 칸·취소·탈퇴).
// 탈퇴 요청(withdraw)은 이 카드가 부른다. 비밀번호는 가공하지 않고 보내고, 규칙 검사 없이 비었는지만 본다.
// 성공하면 스토어는 clear()만 한다 (logout API는 부르지 않는다: 서버가 이미 모든 세션을 지웠다).
// 창은 「탈퇴했어요」 완료 상태로 바뀌고 「홈으로」를 눌러야 홈으로 간다. 요청 중·완료 상태에서는 창이 닫히지 않는다.
// FR-USER-09.7: 창을 열 때마다 다시 가입할 수 있는 날짜를 조회해 안내 두 번째 줄에 보인다. 응답 전·실패·날짜가 아닌 값은 「30일 뒤」 문구.
// 완료 상태에는 탈퇴 응답의 날짜로 같은 문구를 보인다. 늦은 응답은 요청 번호로 거른다.
// 탈퇴 요청 직전에 진행 중인 조회를 취소한다: 늦은 조회가 401이면 인터셉터가 완료 화면에서 로그인으로 보내기 때문이다 (정한 것 17번).
// FR-USER-10.9: hasPassword가 false(구글로 가입해 비밀번호 없는 회원)면 비밀번호 칸 대신 이메일 칸을 보이고 { email }로 보낸다.
// FR-USER-07.9: 409 OWNER_HAS_MEMBERS(구성원이 있는 대표)면 폼 오류에 이유와 다음에 할 일 한 줄을 보인다 (두 모드 같음).
import { computed, nextTick, ref } from 'vue'
import { useRouter } from 'vue-router'

import { getRejoinDate, withdraw, withdrawWithEmail } from '@/api/members'
import PasswordField from '@/components/mypage/PasswordField.vue'
import { useAuthStore } from '@/stores/auth'
import { formatRejoinDate } from '@/utils/dateText'

const PASSWORD_EMPTY = '비밀번호를 입력해 주십시오'
const PASSWORD_WRONG = '현재 비밀번호가 맞지 않습니다'
const EMAIL_EMPTY = '이메일을 입력해 주십시오'
const EMAIL_MISMATCH = '가입한 이메일과 다릅니다'
const EMAIL_HINT = '확인을 위해 가입한 이메일을 입력해 주십시오'
const FORM_INVALID = '입력한 내용을 다시 확인해 주십시오'
const POSTS_NOTICE = '쓴 글과 댓글은 남고, 지울 수 없습니다'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'
const OWNER_HAS_MEMBERS = '구성원이 있는 대표는 탈퇴할 수 없습니다'
// 구성원 내보내기 · 대표 넘기기는 없다 (D-99). 구성원이 먼저 탈퇴해야 한다
const OWNER_HAS_MEMBERS_NEXT = '구성원이 모두 탈퇴한 뒤에 다시 시도해 주십시오'
const REJOIN_PREFIX = '같은 이메일 재가입: '

const props = defineProps({
  // 내 정보(GET /members/me)의 hasPassword. false일 때만 이메일로 확인한다 (불러오는 중 · 실패는 비밀번호, USER-10 프론트 정한 것 11번)
  hasPassword: { type: Boolean, default: true },
})

const auth = useAuthStore()
const router = useRouter()

const open = ref(false)
const password = ref('')
const passwordError = ref('')
const formError = ref('')
// 폼 오류 아래 둘째 줄 (다음에 할 일). 없으면 빈 글자
const formNext = ref('')
const saving = ref(false)
const done = ref(false)
const field = ref(null)
const homeButton = ref(null)
// 「yyyy년 M월 d일」 글자. 날짜를 모르면 null
const rejoinDate = ref(null)
const rejoinNotice = computed(() => `${REJOIN_PREFIX}${rejoinDate.value ?? '탈퇴하고 30일 뒤'}부터`)
// 창을 닫을 때와 탈퇴에 성공할 때 올리는 번호. 조회는 시작할 때의 번호를 기억하고,
// 응답이 왔을 때 번호가 바뀌었으면(닫은 창·다시 연 창·완료 상태) 버린다.
let rejoinRequestId = 0
// 진행 중인 조회를 취소하는 손잡이. 창을 닫을 때와 탈퇴 요청 직전에 쓴다.
// 닫은 창의 조회가 남아 있다가 탈퇴 뒤 401을 받으면 인터셉터가 로그인으로 보내기 때문이다 (#583 리뷰).
let rejoinAbort = null

function cancelRejoinDate() {
  rejoinAbort?.abort()
  rejoinAbort = null
}

function reset() {
  password.value = ''
  passwordError.value = ''
  formError.value = ''
  formNext.value = ''
}

function focusField() {
  field.value?.focus()
}

// 조회 실패는 문구를 띄우지 않는다. 401은 인터셉터가 재발급하고, 실패하면 스토어를 비우고 로그인으로 보낸다.
async function loadRejoinDate() {
  const requestId = rejoinRequestId
  rejoinAbort = new AbortController()
  rejoinDate.value = null
  try {
    const value = await getRejoinDate({ signal: rejoinAbort.signal })
    if (requestId === rejoinRequestId) rejoinDate.value = formatRejoinDate(value)
  } catch {
    // 「30일 뒤」 문구 그대로 (취소한 조회도 여기로 온다)
  }
}

function openDialog() {
  open.value = true
  loadRejoinDate()
}

// 「취소」·창 밖 클릭·Esc. 요청 중과 완료 상태는 persistent라 창 밖·Esc는 여기까지 오지 않는다.
function onToggle(value) {
  if (!value && (saving.value || done.value)) return
  open.value = value
  if (!value) {
    rejoinRequestId += 1
    cancelRejoinDate()
    reset()
  }
}

function onInput(value) {
  password.value = value
  passwordError.value = ''
}

function showFailure(error) {
  if (error?.status === 400 && error?.code === 'EMAIL_MISMATCH') {
    passwordError.value = EMAIL_MISMATCH
    password.value = ''
    focusField()
  } else if (error?.status === 400 && error?.code === 'INVALID_CURRENT_PASSWORD') {
    passwordError.value = PASSWORD_WRONG
    password.value = ''
    focusField()
  } else if (error?.status === 400 && error?.code === 'INVALID_INPUT') {
    formError.value = FORM_INVALID
  } else if (error?.status === 409 && error?.code === 'OWNER_HAS_MEMBERS') {
    formError.value = OWNER_HAS_MEMBERS
    formNext.value = OWNER_HAS_MEMBERS_NEXT
  } else {
    formError.value = TRY_LATER
  }
}

async function onSubmit() {
  if (saving.value) return
  formError.value = ''
  formNext.value = ''
  // 이메일 모드도 같은 칸 값(password ref)을 쓴다. 이메일 · 비밀번호 칸은 한 창에 하나만 있다
  const emptyMessage = props.hasPassword ? PASSWORD_EMPTY : EMAIL_EMPTY
  passwordError.value = password.value === '' ? emptyMessage : ''
  if (passwordError.value) {
    focusField()
    return
  }

  // 받은 날짜나 「30일 뒤」 문구는 그대로 두고, 탈퇴가 실패해도 이 창에서 다시 조회하지 않는다
  cancelRejoinDate()
  saving.value = true
  try {
    const rejoinableOn = props.hasPassword
      ? await withdraw(password.value)
      : await withdrawWithEmail(password.value)
    rejoinRequestId += 1
    rejoinDate.value = formatRejoinDate(rejoinableOn)
    auth.clear()
    password.value = ''
    done.value = true
    // 누른 버튼이 사라지므로 포커스를 완료 상태의 버튼으로 옮긴다
    await nextTick()
    homeButton.value?.$el?.focus()
  } catch (error) {
    // 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다. 그 경우(로그인 상태가 빔)는 문구를 띄우지 않는다.
    // 재발급은 됐는데 다시 보낸 요청이 또 401이면 로그인 상태가 그대로라 인터셉터가 보내지 않는다. 이때는 일반 실패와 같이 보인다.
    if (error?.status === 401 && !auth.isLoggedIn) return
    showFailure(error)
  } finally {
    saving.value = false
  }
}

function goHome() {
  router.replace('/')
}
</script>

<template>
  <v-card data-testid="mypage-card-withdraw" variant="flat" class="mypage-section mb-10">
    <h2 class="mypage-section__title mb-3">회원 탈퇴</h2>
    <!-- 디자인 시안 v2 E6: 흰 상자 한 줄(안내 + 탈퇴하기) -->
    <div class="withdraw-card__box ui-card">
      <p class="withdraw-card__text">탈퇴하면 이 계정으로 다시 로그인할 수 없습니다</p>
      <v-btn
        type="button"
        color="grey-darken-4"
        variant="outlined"
        class="flex-0-0"
        @click="openDialog"
      >
        탈퇴하기
      </v-btn>
    </div>

    <v-dialog
      :model-value="open"
      :persistent="saving || done"
      max-width="480"
      aria-labelledby="withdraw-title"
      @update:model-value="onToggle"
      @after-enter="focusField"
    >
      <v-card class="withdraw-dialog pa-6">
        <template v-if="!done">
          <h2 id="withdraw-title" class="text-h6 font-weight-bold mb-2">회원 탈퇴</h2>
          <form novalidate @submit.prevent="onSubmit">
            <ul class="withdraw-dialog__list text-body-2 mb-4">
              <li>이 계정으로 다시 로그인할 수 없습니다</li>
              <li>{{ rejoinNotice }}</li>
              <li>{{ POSTS_NOTICE }}</li>
            </ul>

            <PasswordField
              v-if="hasPassword"
              id="withdraw-password"
              ref="field"
              :model-value="password"
              label="비밀번호"
              placeholder="비밀번호"
              autocomplete="current-password"
              :readonly="saving"
              :error="passwordError"
              @update:model-value="onInput"
            />
            <!-- FR-USER-10.9: 비밀번호 없는 회원은 가입한 이메일로 확인한다 -->
            <div v-else class="mb-3">
              <label for="withdraw-email" class="d-block text-body-2 font-weight-bold mb-1">
                이메일
              </label>
              <v-text-field
                id="withdraw-email"
                ref="field"
                :model-value="password"
                placeholder="name@company.com"
                type="text"
                inputmode="email"
                autocomplete="email"
                variant="outlined"
                density="comfortable"
                hide-details
                :readonly="saving"
                :error="Boolean(passwordError)"
                :aria-invalid="Boolean(passwordError)"
                aria-describedby="withdraw-email-message"
                @update:model-value="onInput"
              />
              <p
                id="withdraw-email-message"
                class="text-caption mt-1 mb-0"
                :class="passwordError ? 'text-error' : 'text-medium-emphasis'"
              >
                {{ passwordError || EMAIL_HINT }}
              </p>
            </div>

            <p v-if="formError" role="alert" class="text-body-2 text-error mb-2">
              {{ formError }}
              <span v-if="formNext" class="d-block">{{ formNext }}</span>
            </p>

            <div class="d-flex justify-end ga-2">
              <v-btn
                type="button"
                color="grey-darken-4"
                variant="outlined"
                :disabled="saving"
                @click="onToggle(false)"
              >
                취소
              </v-btn>
              <v-btn
                type="submit"
                color="error"
                variant="flat"
                :loading="saving"
                :disabled="saving"
              >
                탈퇴
              </v-btn>
            </div>
          </form>
        </template>
        <template v-else>
          <p id="withdraw-title" role="status" class="text-h6 font-weight-bold mb-2">
            탈퇴했습니다
          </p>
          <p class="withdraw-dialog__done text-body-2 mb-4">{{ rejoinNotice }}</p>
          <div class="d-flex justify-end">
            <v-btn
              ref="homeButton"
              type="button"
              color="grey-darken-4"
              variant="flat"
              @click="goHome"
            >
              홈으로
            </v-btn>
          </div>
        </template>
      </v-card>
    </v-dialog>
  </v-card>
</template>

<style scoped>
/* 탈퇴 창(오버레이)은 .v-application 밖이라 낱말 단위 줄바꿈을 여기서도 둔다 (FR-WATCH-03.11) */
.withdraw-dialog {
  word-break: keep-all;
  overflow-wrap: break-word;
}

/* FR-MYPAGE-01.29: 안내는 점 목록. 전역 리셋이 여백을 0으로 지워 점 자리를 다시 둔다. 줄이 바뀌면 끝말 하나만 남지 않게 */
.withdraw-dialog__list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding-left: 18px;
  list-style: disc;
}

.withdraw-dialog__list,
.withdraw-dialog__done {
  text-wrap: pretty;
}

/* 디자인 시안 v2 E6 377:8813 (FR-USER-03.16) */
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

.withdraw-card__box {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
}

.withdraw-card__text {
  min-width: 0;
  font-size: var(--fs-small);
  color: var(--sub);
}
</style>
