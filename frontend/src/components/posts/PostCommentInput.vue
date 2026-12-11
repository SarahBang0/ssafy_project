<script setup>
// FR-BOARD-04.10 댓글 입력 부품 (테두리 상자 + 아랫줄 「0 / 500」·「등록」). 「등록」은 글자가 없거나 공백뿐이면 흐리게(disabled) 보인다. 나중에 답글(04.11)·고치기(04.12)가 같이 쓴다.
// props: modelValue (글, v-model), busy (보내는 중이면 입력·「등록」 막힘), placeholder (자리표시).
// emits: update:modelValue, submit (「등록」이 눌렸을 때. 막혀 있으면 보내지 않는다).
// 글자는 코드포인트로 세고(500 초과면 「등록」 막힘·숫자 경고 색, 입력은 자르지 않음), 공백뿐이어도 막는다 (서버 기준).
// expose: focus() — 부모가 등록 뒤 비운 입력에 포커스를 둔다.
// FR-BOARD-04.11 선택 props를 더했다 (04.12 고치기도 같이 쓴다). cancelable: 「취소」 버튼을 「등록」 앞에 보인다 (보내는 중에는 막힘),
// ariaLabel: 입력의 이름 (기본 「댓글」, 답글 상자는 「답글」). emits에 cancel (「취소」가 눌렸을 때)을 더했다.
// FR-BOARD-04.12 submitText: 보내기 버튼 글자 (기본 「등록」, 고치기는 「저장」), submitBlocked: 부모가 막을 조건(처음과 같은 본문).
// emits escape: 입력에서 Esc (한글 조합 중에는 보내지 않음). focus()는 커서를 글 끝에 둔다.
import { computed, ref } from 'vue'

import { countChars, isBlankText } from '@/utils/postForm'

const COMMENT_MAX_LENGTH = 500 // 07 「댓글 쓰기」

const props = defineProps({
  modelValue: { type: String, default: '' },
  busy: { type: Boolean, default: false },
  placeholder: { type: String, default: '' },
  cancelable: { type: Boolean, default: false },
  ariaLabel: { type: String, default: '댓글' },
  submitText: { type: String, default: '등록' },
  submitBlocked: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue', 'submit', 'cancel', 'escape'])

const root = ref(null)
const length = computed(() => countChars(props.modelValue))
const overLimit = computed(() => length.value > COMMENT_MAX_LENGTH)
const blocked = computed(
  () => props.busy || props.submitBlocked || overLimit.value || isBlankText(props.modelValue),
)

function submit() {
  if (blocked.value) return
  emit('submit')
}

function focus() {
  const textarea = root.value?.querySelector('textarea')
  if (!textarea) return
  textarea.focus()
  textarea.setSelectionRange(textarea.value.length, textarea.value.length)
}

function onEscape(event) {
  if (event.isComposing || props.busy) return
  emit('escape')
}

defineExpose({ focus })
</script>

<template>
  <div ref="root" class="post-comment-input">
    <v-textarea
      :model-value="modelValue"
      :placeholder="placeholder"
      :disabled="busy"
      :aria-label="ariaLabel"
      variant="plain"
      rows="3"
      auto-grow
      no-resize
      hide-details
      class="post-comment-input__field"
      @update:model-value="emit('update:modelValue', $event ?? '')"
      @keydown.esc="onEscape"
    />
    <div class="post-comment-input__bar d-flex align-center justify-space-between ga-2">
      <span class="text-caption text-grey-darken-1" data-testid="comment-count">
        <span :class="overLimit ? 'text-error' : ''">{{ length }}</span>
        / {{ COMMENT_MAX_LENGTH }}
      </span>
      <div class="d-flex align-center ga-1">
        <v-btn
          v-if="cancelable"
          type="button"
          variant="text"
          size="small"
          :disabled="busy"
          @click="emit('cancel')"
        >
          취소
        </v-btn>
        <v-btn
          type="button"
          color="grey-darken-4"
          variant="flat"
          size="small"
          :disabled="blocked"
          @click="submit"
        >
          {{ submitText }}
        </v-btn>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* FR-BOARD-01.14 C4 (02.8 4번을 바꿈): 1px --line 테두리 · 모서리 0 · 그림자 없음, 아래 연회색 띠에 「0 / 500」과 「등록」 */
.post-comment-input {
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 0;
  background: var(--white);
}

.post-comment-input__bar {
  padding: 8px 12px;
  border-top: 1px solid var(--line);
  background: var(--bg);
}

.post-comment-input:focus-within {
  border-color: var(--ink);
}

.post-comment-input__field {
  padding: 8px 12px 4px;
}
</style>
