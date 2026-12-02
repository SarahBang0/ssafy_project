<script setup>
// FR-USER-04.9 키워드 칩 입력 칸 하나 (라벨 → 칩 줄 → 입력 칸 → 거절 문구).
// Enter로 칩을 더한다. 판정은 judgeKeyword(04.7)만 쓰고, 새 목록은 update:modelValue로 올린다.
import { computed, ref } from 'vue'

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
})

const emit = defineEmits(['update:modelValue'])

const draft = ref('')
const error = ref('')
const errorId = computed(() => `${props.inputId}-error`)

function onInput(value) {
  draft.value = value
  error.value = ''
}

function remove(keyword) {
  error.value = ''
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

  const result = judgeKeyword(draft.value, props.modelValue, props.otherList, props.kind)
  if (result.action === 'add') {
    emit('update:modelValue', [...props.modelValue, result.value])
    draft.value = ''
    error.value = ''
  } else if (result.action === 'reject') {
    error.value = result.message
  } else {
    error.value = ''
  }
}
</script>

<template>
  <div>
    <label :for="inputId" class="d-block text-body-2 font-weight-medium mb-2">{{ label }}</label>
    <div v-if="modelValue.length > 0" class="d-flex flex-wrap ga-2 mb-2">
      <v-chip
        v-for="keyword in modelValue"
        :key="keyword"
        class="keyword-field__chip"
        closable
        :close-label="`${keyword} 삭제`"
        @click:close="remove(keyword)"
      >
        <span class="text-break">{{ keyword }}</span>
      </v-chip>
    </div>
    <v-text-field
      :id="inputId"
      :model-value="draft"
      type="text"
      placeholder="키워드 입력 후 Enter"
      variant="outlined"
      density="comfortable"
      hide-details
      autocomplete="off"
      :error="Boolean(error)"
      :aria-invalid="Boolean(error)"
      :aria-describedby="error ? errorId : undefined"
      @update:model-value="onInput"
      @keydown="onKeydown"
    />
    <p v-if="error" :id="errorId" class="text-caption text-error mt-1 mb-0">{{ error }}</p>
  </div>
</template>

<style scoped>
/* 긴 키워드는 칩 안에서 줄바꿈해 360px에서도 가로로 넘치지 않는다 */
.keyword-field__chip {
  max-width: 100%;
  height: auto;
  min-height: 32px;
}
.keyword-field__chip :deep(.v-chip__content) {
  white-space: normal;
  min-width: 0;
}
</style>
