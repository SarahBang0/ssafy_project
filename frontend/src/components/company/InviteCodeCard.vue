<script setup>
// FR-USER-07.10 「초대 코드」 카드. FR-USER-07.23에서 회사 프로필 위에서 「회사 구성원」 화면 맨 위로 옮겼다. 기업 대표(OWNER + 회원 종류 COMPANY)에게만 그리고 부른다.
// 구성원 · 개인 회원 · 회원 종류를 받기 전(null)에는 카드가 없고 API도 부르지 않는다. 회원 종류를 늦게 받으면 그때 부른다.
// 「재발급」은 확인 창을 거친다. 성공하면 새 코드로 바꾸고 창을 닫는다. 실패하면 창 안에 안내하고 옛 코드를 그대로 둔다.
// FR-USER-07.25: 코드 옆 「복사」는 navigator.clipboard.writeText로 지금 코드(재발급 뒤면 새 코드)를 복사하고 안내를 잠깐 보인다.
// 앱에 공용 스낵바가 없어 재발급 안내와 같은 한 줄로 보인다. 실패하거나 clipboard가 없으면 직접 선택하라고 안내한다(코드 글자는 한 번에 선택된다).
// 403(서버가 대표가 아니라고 봄)이면 카드를 숨긴다. 401로 로그인 상태가 비면(인터셉터가 로그인으로 보냄) 문구를 띄우지 않는다.
import { computed, onBeforeUnmount, ref, watch } from 'vue'

import { getInviteCode, reissueInviteCode } from '@/api/companies'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { useAuthStore } from '@/stores/auth'

const REISSUE_FAILED = '재발급하지 못했습니다. 잠시 후 다시 시도해 주십시오'
const COPIED = '초대 코드를 복사했습니다'
const COPY_FAILED = '복사하지 못했습니다. 코드를 직접 선택해 주십시오'
// 「복사했습니다」를 보이는 시간 (실패 안내는 다음 복사까지 남긴다)
const COPIED_MS = 3000

const auth = useAuthStore()
const isCompanyOwner = computed(
  () => auth.member?.role === 'OWNER' && auth.memberType === 'COMPANY',
)

// 'idle' | 'loading' | 'ready' | 'error' | 'hidden'(403)
const phase = ref('idle')
const code = ref('')
const retrying = ref(false)
const confirmOpen = ref(false)
const reissuing = ref(false)
const reissueError = ref('')
const reissued = ref(false)
let seq = 0

async function load() {
  const mine = ++seq
  if (phase.value !== 'ready') phase.value = 'loading'
  try {
    const result = await getInviteCode()
    if (mine !== seq) return
    code.value = result?.inviteCode ?? ''
    phase.value = 'ready'
  } catch (error) {
    if (mine !== seq) return
    if (error?.status === 403) phase.value = 'hidden'
    else phase.value = error?.status === 401 && !auth.isLoggedIn ? 'loading' : 'error'
  } finally {
    if (mine === seq) retrying.value = false
  }
}

function retry() {
  retrying.value = true
  load()
}

watch(
  isCompanyOwner,
  (yes) => {
    if (yes && phase.value === 'idle') load()
  },
  { immediate: true },
)

function openConfirm() {
  reissueError.value = ''
  confirmOpen.value = true
}

// 'idle' | 'copied' | 'failed'
const copyState = ref('idle')
let copiedTimer = null

async function copy() {
  clearTimeout(copiedTimer)
  copyState.value = 'idle'
  try {
    if (!navigator.clipboard?.writeText) throw new Error('clipboard 없음')
    await navigator.clipboard.writeText(code.value)
    copyState.value = 'copied'
    copiedTimer = setTimeout(() => (copyState.value = 'idle'), COPIED_MS)
  } catch {
    copyState.value = 'failed'
  }
}

onBeforeUnmount(() => clearTimeout(copiedTimer))

async function reissue() {
  if (reissuing.value) return
  reissuing.value = true
  reissueError.value = ''
  try {
    const result = await reissueInviteCode()
    code.value = result?.inviteCode ?? code.value
    reissued.value = true
    confirmOpen.value = false
  } catch (error) {
    if (error?.status === 401 && !auth.isLoggedIn) return
    reissueError.value = REISSUE_FAILED
  } finally {
    reissuing.value = false
  }
}
</script>

<template>
  <section
    v-if="isCompanyOwner && phase !== 'hidden' && phase !== 'idle'"
    class="invite-card ui-card mb-6"
    aria-labelledby="invite-card-title"
    data-testid="invite-code-card"
  >
    <h2 id="invite-card-title" class="invite-card__title">초대 코드</h2>
    <p class="invite-card__desc">구성원이 가입할 때 이 코드를 입력하면 우리 회사에 합류합니다</p>
    <div v-if="phase === 'loading'" role="status" class="mt-3">
      <span class="d-sr-only">초대 코드를 불러오는 중입니다</span>
      <v-skeleton-loader boilerplate type="text" aria-hidden="true" />
    </div>
    <RetryNotice
      v-else-if="phase === 'error'"
      class="mt-3"
      message="초대 코드를 불러오지 못했습니다"
      :retrying="retrying"
      @retry="retry"
    />
    <div v-else class="invite-card__row mt-3">
      <span class="invite-card__code ui-num" data-testid="invite-code">{{ code }}</span>
      <UiButton variant="line" small aria-label="초대 코드 복사" @click="copy">복사</UiButton>
      <UiButton variant="line" small @click="openConfirm">재발급</UiButton>
    </div>
    <p v-if="copyState === 'copied'" role="status" class="invite-card__done mt-2 mb-0">
      {{ COPIED }}
    </p>
    <p v-else-if="copyState === 'failed'" role="alert" class="invite-card__copy-failed mt-2 mb-0">
      {{ COPY_FAILED }}
    </p>
    <p v-if="reissued && phase === 'ready'" role="status" class="invite-card__done mt-2 mb-0">
      새 코드로 바꿨습니다. 이전 코드는 더 쓸 수 없습니다
    </p>
    <ConfirmDialog
      v-model="confirmOpen"
      title="초대 코드 재발급"
      message="새 코드로 바꾸면 지금 코드로는 더 가입할 수 없습니다. 재발급하시겠습니까?"
      confirm-text="재발급"
      cancel-text="닫기"
      :busy="reissuing"
      :error="reissueError"
      @confirm="reissue"
    />
  </section>
</template>

<style scoped>
.invite-card {
  padding: 20px 24px;
}

.invite-card__title {
  font-size: var(--fs-body);
  font-weight: 700;
  color: var(--ink);
}

.invite-card__desc,
.invite-card__done,
.invite-card__copy-failed {
  font-size: var(--fs-small);
  color: var(--sub);
}

.invite-card__copy-failed {
  color: var(--danger);
}

.invite-card__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
}

.invite-card__code {
  user-select: all;
  font-size: var(--fs-page-title);
  font-weight: 700;
  letter-spacing: 0.12em;
  color: var(--ink);
}
</style>
