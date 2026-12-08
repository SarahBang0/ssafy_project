<script setup>
// 글 입력 표 (FR-BOARD-01.9, 와이어프레임 23): 분류 · 제목 · 내용 + 검사 + 「취소」·「등록」(고치기는 「저장」, FR-BOARD-01.10).
// 부모와 주고받는 방식 (단순하게):
//  - props `initial`({ category, title, content }): 처음 값. 마운트 때 칸에 채우고 「바뀐 내용」을 비교하는 기준이다. 글쓰기는 빈 값이다 (고치기는 글을 받은 뒤에 이 표를 그린다).
//  - props `submitLabel`: 제출 버튼 글자 (기본 「등록」).
//  - props `submitting`: 부모가 요청을 보내는 동안 true. 제출·「취소」가 막힌다 (보내는 중에 떠나면 글이 뒤에 생긴다).
//  - props `error`: 부모가 요청이 실패하면 그 ApiError를 내려 준다 (새 시도를 시작할 때 null로 되돌린다).
//    서버 400이 맞는 칸의 문구면 그 칸 아래에, 맞는 칸이 없는 400은 폼 위에 서버 문구 그대로, 그 밖(5xx·네트워크)은 「잠시 후 다시 시도해 주세요」를 보인다.
//  - emit `submit`({ category, title, content }): 검사를 통과했을 때만. 제목은 입력 그대로다.
//  - emit `cancel`(changed): 「취소」를 눌렀다. changed는 세 칸 중 하나라도 처음 값(initial)과 다른지 (글쓰기는 빈 값과 다른 것, 공백만 쳐도 채운 것).
import { nextTick, reactive, ref, watch } from 'vue'

import { POST_CATEGORIES } from '@/utils/postCategories'
import {
  CONTENT_MAX_LENGTH,
  TRY_LATER_MESSAGE,
  countChars,
  fieldErrorFromServer,
  firstInvalidField,
  validatePost,
} from '@/utils/postForm'

const props = defineProps({
  initial: { type: Object, default: () => ({ category: null, title: '', content: '' }) },
  submitLabel: { type: String, default: '등록' },
  submitting: { type: Boolean, default: false },
  error: { type: Object, default: null },
})
const emit = defineEmits(['submit', 'cancel'])

const values = reactive({
  category: props.initial.category,
  title: props.initial.title,
  content: props.initial.content,
})
const errors = reactive({ category: '', title: '', content: '' })
const formError = ref('')
const inputs = { category: ref(null), title: ref(null), content: ref(null) }

const contentLength = () => countChars(values.content)

function focusField(field) {
  nextTick(() => inputs[field].value?.focus())
}

function onInput(field, value) {
  values[field] = value ?? (field === 'category' ? null : '')
  errors[field] = ''
}

function onSubmit() {
  const found = validatePost(values)
  for (const field of Object.keys(errors)) errors[field] = found[field] ?? ''
  formError.value = ''
  const first = firstInvalidField(found)
  if (first) {
    focusField(first)
    return
  }
  emit('submit', { category: values.category, title: values.title, content: values.content })
}

function onCancel() {
  const changed =
    values.category !== props.initial.category ||
    values.title !== props.initial.title ||
    values.content !== props.initial.content
  emit('cancel', changed)
}

watch(
  () => props.error,
  (error) => {
    if (!error) return
    const hit = fieldErrorFromServer(error)
    if (hit) {
      errors[hit.field] = hit.text
      focusField(hit.field)
    } else {
      formError.value = error.status === 400 ? error.message : TRY_LATER_MESSAGE
    }
  },
)
</script>

<template>
  <form class="post-form" novalidate @submit.prevent="onSubmit">
    <p v-if="formError" role="alert" class="text-body-2 text-error mb-3">{{ formError }}</p>

    <div class="post-form__table">
      <div class="post-form__row">
        <label for="post-category" class="post-form__name">* 분류</label>
        <div class="post-form__field">
          <v-select
            id="post-category"
            :ref="inputs.category"
            :model-value="values.category"
            :items="POST_CATEGORIES"
            item-title="label"
            item-value="value"
            placeholder="분류를 선택해 주십시오"
            persistent-placeholder
            variant="outlined"
            density="comfortable"
            hide-details
            class="post-form__category"
            :error="Boolean(errors.category)"
            :aria-invalid="Boolean(errors.category)"
            :aria-describedby="errors.category ? 'post-category-error' : undefined"
            @update:model-value="onInput('category', $event)"
          />
          <p
            v-if="errors.category"
            id="post-category-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ errors.category }}
          </p>
        </div>
      </div>

      <div class="post-form__row">
        <label for="post-title" class="post-form__name">* 제목</label>
        <div class="post-form__field">
          <v-text-field
            id="post-title"
            :ref="inputs.title"
            :model-value="values.title"
            placeholder="제목을 입력해 주십시오"
            variant="outlined"
            density="comfortable"
            hide-details
            :error="Boolean(errors.title)"
            :aria-invalid="Boolean(errors.title)"
            :aria-describedby="errors.title ? 'post-title-error' : undefined"
            @update:model-value="onInput('title', $event)"
          />
          <p v-if="errors.title" id="post-title-error" class="text-caption text-error mt-1 mb-0">
            {{ errors.title }}
          </p>
        </div>
      </div>

      <div class="post-form__row">
        <label for="post-content" class="post-form__name">* 내용</label>
        <div class="post-form__field">
          <v-textarea
            id="post-content"
            :ref="inputs.content"
            :model-value="values.content"
            placeholder="내용을 입력해 주십시오"
            variant="outlined"
            rows="10"
            no-resize
            hide-details
            :error="Boolean(errors.content)"
            :aria-invalid="Boolean(errors.content)"
            :aria-describedby="errors.content ? 'post-content-error' : undefined"
            @update:model-value="onInput('content', $event)"
          />
          <p
            v-if="errors.content"
            id="post-content-error"
            class="text-caption text-error mt-1 mb-0"
          >
            {{ errors.content }}
          </p>
          <div class="d-flex justify-space-between ga-2 text-caption text-grey-darken-1 mt-1">
            <span>글에는 회사명이 함께 보입니다.</span>
            <span data-testid="post-content-count">
              <span :class="contentLength() > CONTENT_MAX_LENGTH ? 'text-error' : ''">{{
                contentLength().toLocaleString('en-US')
              }}</span>
              / {{ CONTENT_MAX_LENGTH.toLocaleString('en-US') }}
            </span>
          </div>
        </div>
      </div>
    </div>

    <div class="d-flex justify-center ga-2 mt-6">
      <v-btn
        type="button"
        variant="outlined"
        color="grey-darken-4"
        class="post-form__button"
        :disabled="submitting"
        @click="onCancel"
        >취소</v-btn
      >
      <v-btn
        type="submit"
        variant="flat"
        color="grey-darken-4"
        class="post-form__button"
        :loading="submitting"
        :disabled="submitting"
      >
        {{ submitLabel }}
      </v-btn>
    </div>
  </form>
</template>

<style scoped>
.post-form__table {
  border-top: 2px solid var(--ink);
  border-bottom: 1px solid var(--line);
}

.post-form__row {
  display: grid;
  grid-template-columns: 140px minmax(0, 1fr);
  border-bottom: 1px solid var(--line);
}

.post-form__row:last-child {
  border-bottom: 0;
}

/* 디자인 시안 v2 D3 (FR-BOARD-02.7): 이름 칸은 회색(--bg) 바탕, 버튼은 넓게 */
.post-form__name {
  padding: 20px 16px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
  background: var(--bg);
}

.post-form__button {
  min-width: 90px !important;
  height: var(--ctl-h) !important;
  font-size: var(--fs-body);
}

.post-form__field {
  min-width: 0;
  padding: 10px 16px;
}

.post-form__category {
  max-width: 240px;
}

/* 360px(xs)에서는 이름 칸이 입력 위로 쌓인다 */
@media (max-width: 599.98px) {
  .post-form__row {
    grid-template-columns: minmax(0, 1fr);
  }

  .post-form__name {
    padding: 12px 16px;
  }

  .post-form__category {
    max-width: none;
  }
}
</style>
