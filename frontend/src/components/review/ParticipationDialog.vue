<script setup>
// FR-REVIEW-04.8 (D-106) 참가 확인 창: 이 기관의 개찰 끝난 공고 하나를 골라 「확인」을 누르면
// 서버가 조달청 개찰결과에서 우리 회사 사업자번호를 찾아 회사 참가 이력으로 저장한다.
// 확인되면(verified true) 창을 닫고 verified를 올린다. 못 찾으면 창을 두고 다른 공고를 고르게 한다.
// 서버 오류 message는 쓰지 않고 문구는 여기서 정한다.
// FR-REVIEW-04.12 「목록에 없음」(200 verified false)은 오류가 아니라 확인 결과라 안내 톤(UiInfoNote)으로 보인다.
import { computed, ref, watch } from 'vue'

import { confirmParticipation, getParticipationCandidates } from '@/api/agencies'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiInfoNote from '@/components/ui/UiInfoNote.vue'
import { useAuthStore } from '@/stores/auth'
import { formatExactTime } from '@/utils/dateText'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  agencyCode: { type: String, required: true },
})
const emit = defineEmits(['update:modelValue', 'verified'])

const auth = useAuthStore()
const items = ref(null) // null: 불러오는 중 · 실패
const loadFailed = ref(false)
const selected = ref('')
const busy = ref(false)
const result = ref(null) // { text, profileLink, reload, info }
let loadSeq = 0

async function load() {
  const seq = ++loadSeq
  items.value = null
  loadFailed.value = false
  selected.value = ''
  try {
    const body = await getParticipationCandidates(props.agencyCode)
    if (seq !== loadSeq) return
    items.value = body?.items ?? []
  } catch {
    if (seq !== loadSeq) return
    loadFailed.value = true
  }
}

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    result.value = null
    busy.value = false
    load()
  },
  { immediate: true },
)

watch(selected, () => {
  result.value = null
})

const openText = (item) => {
  const text = formatExactTime(item.openAt)
  return text ? `개찰 ${text}` : ''
}

const canConfirm = computed(() => selected.value !== '' && !busy.value)

function failureResult(error) {
  if (error?.code === 'BUSINESS_NO_REQUIRED') {
    return {
      text: '회사 프로필에 사업자번호가 없습니다. 번호를 넣은 뒤 다시 시도해 주십시오',
      profileLink: true,
    }
  }
  if (error?.code === 'G2B_UNAVAILABLE') {
    return { text: '조달청에 연결하지 못했습니다. 잠시 후 다시 시도해 주십시오' }
  }
  if (error?.code === 'INVALID_INPUT') {
    return { text: '이 공고는 고를 수 없습니다. 목록을 다시 불러와 주십시오', reload: true }
  }
  return { text: '잠시 후 다시 시도해 주십시오' }
}

async function submit() {
  if (!canConfirm.value) return
  busy.value = true
  result.value = null
  let body
  try {
    body = await confirmParticipation(props.agencyCode, selected.value)
  } catch (error) {
    busy.value = false
    // 401은 인터셉터가 재발급하고 실패하면 로그인으로 보낸다. 로그인 상태가 비었으면 문구를 띄우지 않는다.
    if (error?.status === 401 && !auth.isLoggedIn) return
    result.value = failureResult(error)
    return
  }
  busy.value = false
  if (body?.verified === true) {
    emit('update:modelValue', false)
    emit('verified')
    return
  }
  result.value = {
    info: true,
    text: '이 공고의 투찰 업체에서 우리 회사 사업자번호를 찾지 못했습니다. 다른 공고를 골라 주십시오',
  }
}
</script>

<template>
  <UiDialog
    :model-value="modelValue"
    title="참가 확인"
    :busy="busy"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <UiInfoNote class="participation-dialog__notice">
      이 기관에서 우리 회사가 투찰한 공고를 고르십시오. 조달청 개찰결과에서 우리 회사 사업자번호를
      찾습니다
    </UiInfoNote>

    <RetryNotice v-if="loadFailed" message="공고 목록을 불러오지 못했습니다" @retry="load" />
    <div v-else-if="items === null" role="status">
      <span class="d-sr-only">공고 목록을 불러오는 중입니다</span>
      <v-skeleton-loader aria-hidden="true" boilerplate type="paragraph" color="transparent" />
    </div>
    <UiEmpty v-else-if="items.length === 0" message="이 기관에서 개찰이 끝난 공고가 없습니다" />
    <div v-else class="participation-dialog__scroll" role="radiogroup" aria-label="참가한 공고">
      <label
        v-for="item in items"
        :key="item.bidNo"
        class="participation-dialog__item"
        :class="{ 'participation-dialog__item--disabled': item.verified }"
      >
        <input
          v-model="selected"
          type="radio"
          name="participation-bid"
          class="participation-dialog__radio ui-radio"
          :value="item.bidNo"
          :disabled="item.verified || busy"
        />
        <span class="participation-dialog__text">
          <span class="participation-dialog__title">{{ item.bidTitle }}</span>
          <span class="participation-dialog__meta">
            <span class="text-caption ui-sub">{{ openText(item) }}</span>
            <UiChip v-if="item.verified" tone="ok">확인됨</UiChip>
          </span>
        </span>
      </label>
    </div>

    <div v-if="result" role="alert" class="participation-dialog__result mt-3">
      <UiInfoNote v-if="result.info">{{ result.text }}</UiInfoNote>
      <p v-else class="text-body-2 ui-danger mb-0">{{ result.text }}</p>
      <router-link
        v-if="result.profileLink"
        to="/company"
        class="participation-dialog__link text-body-2"
        @click="emit('update:modelValue', false)"
      >
        회사 프로필로 가기
      </router-link>
      <UiButton v-if="result.reload" small class="mt-2" @click="load">
        목록 다시 불러오기
      </UiButton>
    </div>

    <template #actions>
      <UiButton :disabled="busy" @click="emit('update:modelValue', false)">취소</UiButton>
      <UiButton
        variant="primary"
        class="participation-dialog__submit"
        :disabled="!canConfirm"
        :loading="busy"
        @click="submit"
      >
        확인
      </UiButton>
    </template>
  </UiDialog>
</template>

<style scoped>
/* 창(오버레이)은 .v-application 밖이라 사이트 규칙(낱말 단위 줄바꿈)을 여기서도 둔다 */
.participation-dialog__title,
.participation-dialog__result {
  word-break: keep-all;
}

.participation-dialog__notice {
  margin-bottom: 12px;
  padding: 8px 12px;
  border-radius: var(--radius-sm);
  background: var(--bg2);
}

/* 공고가 20개까지 와도 창이 화면 안에 들어오게 목록만 스크롤 */
.participation-dialog__scroll {
  max-height: 50vh;
  overflow-y: auto;
}

.participation-dialog__item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 4px;
  border-bottom: 1px solid var(--border);
  cursor: pointer;
}

.participation-dialog__item--disabled {
  cursor: default;
  color: var(--sub);
}

/* 원 모양은 tokens.css .ui-radio. 제목 첫 줄(줄 높이 1.5)의 세로 가운데에 맞춘다 */
.participation-dialog__radio {
  margin-top: calc((1.5 * var(--fs-small) - 18px) / 2);
}

.participation-dialog__text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  font-size: var(--fs-small);
}

.participation-dialog__title {
  overflow-wrap: anywhere;
}

.participation-dialog__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 8px;
}

.participation-dialog__link {
  display: inline-block;
  margin-top: 4px;
  color: var(--accent-strong);
  text-decoration: underline;
}
</style>
