<script setup>
// FR-USER-04.9·04.11 키워드 칩 입력 칸 하나 (라벨 → 입력 칸 → 칩 줄 → 거절 문구).
// FR-BID-01.64 7번: Enter로 더한 칩이 입력 칸 아래에 생긴다. FR-MYPAGE-01.36: 거절 문구는 칩 줄 아래다.
// Enter로 칩을 더한다. 판정은 judgeKeyword(04.7)만 쓰고, 새 목록은 update:modelValue로 올린다.
// 04.11: 저장 때 폼이 입력 글자(draft)를 읽고, 남은 글자 문구(showError)·포커스(focus)를 부른다. 저장 중에는 readonly.
import { computed, ref, watch } from 'vue'

import { judgeKeyword } from '@/utils/conditionForm'

const props = defineProps({
  // 보이는 라벨 (예: 「관심 키워드」)
  label: { type: String, required: true },
  // 'include' | 'exclude'
  kind: {
    type: String,
    required: true,
    validator: (value) => ['include', 'exclude'].includes(value),
  },
  // 이 칸의 키워드 목록
  modelValue: { type: Array, default: () => [] },
  // 다른 칸의 키워드 목록 (겹침 검사용)
  otherList: { type: Array, default: () => [] },
  // 입력 칸 id (라벨 for와 연결, 문구 id의 바탕)
  inputId: { type: String, required: true },
  // 저장 요청 중: 입력 칸 읽기 전용, 칩 × 막힘
  readonly: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue'])

const draft = ref('')
const error = ref('')
// 지금 문구가 다른 칸과의 겹침 때문인지 (다른 칸 칩이 지워져 겹침이 풀리면 지운다)
const overlapping = ref(false)
const inputRef = ref(null)
const errorId = computed(() => `${props.inputId}-error`)

function setError(message, overlap = false) {
  error.value = message
  overlapping.value = overlap
}

function onInput(value) {
  draft.value = value
  setError('')
}

function remove(keyword) {
  if (props.readonly) return
  setError('')
  emit(
    'update:modelValue',
    props.modelValue.filter((item) => item !== keyword),
  )
}

// Enter는 칩 판정만 하고 폼 제출(저장)로 이어지지 않게 늘 기본 동작을 막는다 (USER.md 정한 것 41번).
// 한글 조합 중 Enter는 글자를 확정하는 키라 칩으로 보지 않는다 (정한 것 34번).
function onKeydown(event) {
  if (event.key !== 'Enter') return
  event.preventDefault()
  if (event.isComposing || event.keyCode === 229) return
  // 저장 중(읽기 전용)에는 칩을 더하거나 문구를 바꾸지 않는다
  if (props.readonly) return

  const result = judgeKeyword(draft.value, props.modelValue, props.otherList, props.kind)
  if (result.action === 'add') {
    emit('update:modelValue', [...props.modelValue, result.value])
    draft.value = ''
    setError('')
  } else if (result.action === 'reject') {
    // 다른 칸 목록을 빼고 다시 판정해도 같은 문구가 아니면 겹침 때문에 거절된 것이다
    const withoutOther = judgeKeyword(draft.value, props.modelValue, [], props.kind)
    setError(
      result.message,
      withoutOther.action !== 'reject' || withoutOther.message !== result.message,
    )
  } else {
    setError('')
  }
}

// 다른 칸의 칩이 지워져 겹침이 풀리면 이 칸의 겹침 문구를 지운다. 다른 문구(중복·길이·개수·남은 글자)는 건드리지 않는다.
watch(
  () => props.otherList,
  () => {
    if (!overlapping.value) return
    const result = judgeKeyword(draft.value, props.modelValue, props.otherList, props.kind)
    if (result.action !== 'reject' || result.message !== error.value) setError('')
  },
)

// 저장 때 폼이 부른다: 입력 글자 읽기 · 남은 글자 문구 보이기 · 포커스
function showError(message) {
  setError(message)
}

function focus() {
  inputRef.value?.focus()
}

defineExpose({ draft, showError, focus })
</script>

<template>
  <div>
    <label :for="inputId" class="ui-field-label">{{ label }}</label>
    <v-text-field
      :id="inputId"
      ref="inputRef"
      :model-value="draft"
      type="text"
      class="ui-field"
      placeholder="키워드 입력 후 Enter"
      variant="outlined"
      density="comfortable"
      hide-details
      autocomplete="off"
      :readonly="readonly"
      :error="Boolean(error)"
      :aria-invalid="Boolean(error)"
      :aria-describedby="error ? errorId : undefined"
      @update:model-value="onInput"
      @keydown="onKeydown"
    />
    <div v-if="modelValue.length > 0" class="d-flex flex-wrap ga-2 mt-2">
      <v-chip
        v-for="keyword in modelValue"
        :key="keyword"
        class="keyword-field__chip"
        :class="`keyword-field__chip--${kind}`"
        variant="flat"
        closable
        :disabled="readonly"
        :close-label="`${keyword} 삭제`"
        @click:close="remove(keyword)"
      >
        <span class="text-break">{{ keyword }}</span>
      </v-chip>
    </div>
    <p
      v-if="error"
      :id="errorId"
      class="text-caption text-error mb-0"
      :class="modelValue.length > 0 ? 'mt-2' : 'mt-1'"
    >
      {{ error }}
    </p>
  </div>
</template>

<style scoped>
/* 긴 키워드는 칩 안에서 줄바꿈해 360px에서도 가로로 넘치지 않는다.
   FR-MATCH-02.6 M4(1.5차): 모서리 4, 관심 키워드는 연한 청록, 제외 키워드는 연한 회색 */
.keyword-field__chip {
  max-width: 100%;
  height: auto;
  min-height: 32px;
  border-radius: var(--radius-sm);
}
.keyword-field__chip--include {
  background: var(--teal-50);
  color: var(--accent-deep);
}
.keyword-field__chip--exclude {
  background: var(--bg);
  color: var(--sub);
}
.keyword-field__chip :deep(.v-chip__content) {
  white-space: normal;
  min-width: 0;
}
</style>
