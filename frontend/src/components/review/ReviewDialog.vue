<script setup>
// FR-REVIEW-02 리뷰 쓰기·고치기 창 (와이어프레임 D6, A안: 로그인한 회원 누구나).
// props: agencyCode, agencyName, review(고칠 리뷰, 없으면 새로 쓰기). 저장에 성공하면 saved를 올리고 닫힌다.
// FR-REVIEW-04.10 (D-106): 창이 열리면 회사 프로필의 사업자번호를 보고 안내 문구를 고른다 (쓰기 · 고치기 같다).
//   불러오는 중 · 실패면 안내를 보이지 않는다. 쓰기는 막지 않는다.
// 새로 쓰다 409 REVIEW_ALREADY_EXISTS면 「기존 리뷰 고치기」로 바꿀 수 있고, 지금 쓴 내용 그대로 PUT한다.
import { computed, ref, useId, watch } from 'vue'

import { getProfile } from '@/api/companies'
import { createReview, updateReview } from '@/api/reviews'
import StarInput from '@/components/review/StarInput.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiInfoNote from '@/components/ui/UiInfoNote.vue'
import { countChars } from '@/utils/postForm'
import { RATING_FIELDS, REVIEW_MAX_LENGTH } from '@/utils/reviewText'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  agencyCode: { type: String, required: true },
  agencyName: { type: String, required: true },
  review: { type: Object, default: null },
})
const emit = defineEmits(['update:modelValue', 'saved'])

const ratings = ref({})
const content = ref('')
const busy = ref(false)
const error = ref('')
const existingId = ref(null) // 409로 알게 된 기존 리뷰 번호
const targetId = ref(null) // PUT할 리뷰 번호 (없으면 새로 쓰기)
const hasBusinessNo = ref(null) // true · false · null(불러오는 중 · 실패)
let profileSeq = 0

async function loadProfile() {
  const seq = ++profileSeq
  hasBusinessNo.value = null
  try {
    const profile = await getProfile()
    if (seq !== profileSeq) return
    const no = profile?.businessNo
    hasBusinessNo.value = typeof no === 'string' && no.trim() !== ''
  } catch {
    if (seq === profileSeq) hasBusinessNo.value = null
  }
}

function reset() {
  ratings.value = Object.fromEntries(
    RATING_FIELDS.map((field) => [field.key, props.review?.[field.key] ?? 0]),
  )
  content.value = props.review?.content ?? ''
  targetId.value = props.review?.reviewId ?? null
  existingId.value = null
  error.value = ''
  busy.value = false
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      reset()
      loadProfile()
    }
  },
  { immediate: true },
)

const length = computed(() => countChars(content.value.trim()))
// FR-BID-02.32 2번: 1,000자를 넘으면 칸 아래 오류 문구를 보이고 aria-describedby로 이어 읽기 프로그램에 이유를 알린다
const tooLong = computed(() => length.value > REVIEW_MAX_LENGTH)
const tooLongId = `review-too-long-${useId()}`
const complete = computed(
  () =>
    RATING_FIELDS.every((field) => ratings.value[field.key] >= 1) &&
    length.value >= 1 &&
    length.value <= REVIEW_MAX_LENGTH,
)

async function submit() {
  if (busy.value || !complete.value) return
  busy.value = true
  error.value = ''
  const body = { ...ratings.value, content: content.value }
  try {
    if (targetId.value === null) await createReview(props.agencyCode, body)
    else await updateReview(targetId.value, body)
  } catch (failure) {
    busy.value = false
    if (failure?.code === 'REVIEW_ALREADY_EXISTS') {
      existingId.value = failure.details?.reviewId ?? null
      error.value = '이 기관에는 이미 리뷰를 쓰셨습니다'
    } else if (failure?.code === 'REVIEW_NOT_FOUND') {
      // 고치던 리뷰가 지워졌다: 쓴 별점·글은 두고 새로 쓰기로 바꾼다. 다시 누르면 새 리뷰로 등록된다 (BUG-919)
      targetId.value = null
      error.value = '이미 지워진 리뷰입니다'
      emit('saved') // 목록을 새로 받는다
    } else {
      error.value = '리뷰를 저장하지 못했습니다. 잠시 후 다시 시도하십시오'
    }
    return
  }
  busy.value = false
  emit('update:modelValue', false)
  emit('saved')
}

function switchToEdit() {
  targetId.value = existingId.value
  existingId.value = null
  error.value = '저장하면 기존 리뷰가 지금 내용으로 바뀝니다'
}
</script>

<template>
  <UiDialog
    :model-value="modelValue"
    :title="targetId === null ? '리뷰 쓰기' : '리뷰 고치기'"
    :busy="busy"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <!-- 2차는 로그인 회원 누구나 쓴다. 「참가한 공고 고르기」 대신 안내만 둔다 (12/08 예진).
         FR-REVIEW-04.10 (D-106): 점수에는 입찰 참가가 확인된 리뷰만 들어간다는 안내 (사업자번호 유무로 문구가 갈린다) -->
    <UiInfoNote
      v-if="hasBusinessNo !== null"
      class="review-dialog__notice"
      data-testid="review-notice"
    >
      <template v-if="hasBusinessNo">
        쓴 뒤 「참가 확인」으로 이 기관 공고에 투찰한 것이 확인되면 점수에 반영됩니다
      </template>
      <template v-else>
        사업자번호가 없으면 이 리뷰는 점수에 반영되지 않습니다. 회사 프로필에 번호를 넣고 쓴 뒤
        「참가 확인」을 해 주십시오
      </template>
    </UiInfoNote>
    <p class="text-caption ui-sub mb-3">{{ agencyName }}</p>
    <StarInput
      v-for="field in RATING_FIELDS"
      :key="field.key"
      v-model="ratings[field.key]"
      :label="field.label"
      :disabled="busy"
    />
    <textarea
      v-model="content"
      class="review-dialog__text mt-2"
      :class="{ 'review-dialog__text--invalid': tooLong }"
      :aria-invalid="tooLong ? 'true' : undefined"
      :aria-describedby="tooLong ? tooLongId : undefined"
      rows="4"
      aria-label="리뷰 내용"
      placeholder="이 기관과 일해 본 경험을 남겨 주십시오"
      :disabled="busy"
    />
    <div class="d-flex justify-space-between ga-2 text-caption ui-sub mt-1">
      <span>리뷰에는 우리 회사 이름이 함께 보입니다</span>
      <span class="text-no-wrap" :class="{ 'ui-danger': tooLong }">
        {{ length.toLocaleString('ko-KR') }} / {{ REVIEW_MAX_LENGTH.toLocaleString('ko-KR') }}
      </span>
    </div>
    <p v-if="tooLong" :id="tooLongId" class="text-caption ui-danger mt-1 mb-0">
      리뷰는 1~1,000자로 입력해 주세요
    </p>
    <div v-if="error" role="alert" class="mt-3">
      <p class="text-body-2 ui-danger">{{ error }}</p>
      <UiButton v-if="existingId !== null" small class="mt-2" @click="switchToEdit">
        기존 리뷰 고치기
      </UiButton>
    </div>
    <template #actions>
      <UiButton :disabled="busy" @click="emit('update:modelValue', false)">취소</UiButton>
      <UiButton
        variant="primary"
        class="review-dialog__submit"
        :disabled="busy || !complete"
        :loading="busy"
        @click="submit"
      >
        {{ targetId === null ? '등록' : '저장' }}
      </UiButton>
    </template>
  </UiDialog>
</template>

<style scoped>
.review-dialog__notice {
  margin-bottom: 8px;
  padding: 8px 12px;
  border-radius: var(--radius-sm);
  background: var(--bg2);
}

/* FR-BID-02.31 1번: G2 입력 칸과 같은 모양. 바탕 --field-bg · 테두리 없음(투명 1px로 자리만) · 모서리 6, 초점이면 청록 1px,
   1,000자를 넘으면 빨간 1px(초점이어도 빨강). 마우스 올림 때 테두리 없음 */
.review-dialog__text {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: var(--field-bg);
  color: var(--ink);
  font-size: var(--fs-body);
  resize: vertical;
}

.review-dialog__text:focus {
  /* FR-BID-02.30: 맨 textarea라 브라우저 파란 초점 테두리가 보였다. 다른 입력 칸처럼 초점이면 청록 1px 테두리 */
  outline: none;
  border-color: var(--accent-strong);
}

.review-dialog__text--invalid,
.review-dialog__text--invalid:focus {
  border-color: var(--danger);
}

.review-dialog__text::placeholder {
  color: var(--placeholder);
}
</style>
