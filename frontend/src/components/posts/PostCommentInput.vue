<script setup>
// FR-BOARD-04.10 댓글 입력 부품 (테두리 상자 + 아랫줄 「0 / 500」·「등록」). 나중에 답글(04.11)·고치기(04.12)가 같이 쓴다.
// props: modelValue (글, v-model), busy (보내는 중이면 입력·「등록」 막힘), placeholder (자리표시).
// emits: update:modelValue, submit (「등록」이 눌렸을 때. 막혀 있으면 보내지 않는다).
// 글자는 코드포인트로 세고(500 초과면 「등록」 막힘·숫자 경고 색, 입력은 자르지 않음), 공백뿐이어도 막는다 (서버 기준).
// expose: focus() — 부모가 등록 뒤 비운 입력에 포커스를 둔다.
import { computed, ref } from 'vue'

import { countChars, isBlankText } from '@/utils/postForm'

const COMMENT_MAX_LENGTH = 500 // 07 「댓글 쓰기」

const props = defineProps({
  modelValue: { type: String, default: '' },
  busy: { type: Boolean, default: false },
  placeholder: { type: String, default: '' },
})
const emit = defineEmits(['update:modelValue', 'submit'])

const root = ref(null)
const length = computed(() => countChars(props.modelValue))
const overLimit = computed(() => length.value > COMMENT_MAX_LENGTH)
const blocked = computed(() => props.busy || overLimit.value || isBlankText(props.modelValue))

function submit() {
  if (blocked.value) return
  emit('submit')
}

function focus() {
  root.value?.querySelector('textarea')?.focus()
}

defineExpose({ focus })
</script>

<template>
  <div ref="root" class="post-comment-input">
    <v-textarea
      :model-value="modelValue"
      :placeholder="placeholder"
      :disabled="busy"
      aria-label="댓글"
      variant="plain"
      rows="3"
      auto-grow
      no-resize
      hide-details
      class="post-comment-input__field"
      @update:model-value="emit('update:modelValue', $event ?? '')"
    />
    <div class="d-flex align-center justify-space-between ga-2 px-3 pb-2">
      <span class="text-caption text-grey-darken-1" data-testid="comment-count">
        <span :class="overLimit ? 'text-error' : ''">{{ length }}</span>
        / {{ COMMENT_MAX_LENGTH }}
      </span>
      <v-btn
        type="button"
        color="grey-darken-4"
        variant="flat"
        size="small"
        :disabled="blocked"
        @click="submit"
      >
        등록
      </v-btn>
    </div>
  </div>
</template>

<style scoped>
.post-comment-input {
  min-width: 0;
  border: 1px solid #bdbdbd;
  border-radius: 4px;
}

.post-comment-input:focus-within {
  border-color: #212121;
}

.post-comment-input__field {
  padding: 4px 12px 0;
}
</style>
